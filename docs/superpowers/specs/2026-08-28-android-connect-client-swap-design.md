# GO-005 Design: Android + Web Connect Client Swap

**Status:** approved for implementation
**Date:** 2026-08-28
**Ticket:** GO-005 in `docs/testing-strategy.md` (Go transition slicing, Phase 4 of `docs/go-buf-contract-migration-procedure.md`)

## Background

The Android generation flow calls Supabase edge functions directly. `MainViewModel.generateMusicFromCameraImage` invokes `generate-music` (`shared/src/androidMain/kotlin/com/musically/studio/ui/MainViewModel.kt:909`) and `pollMusicGeneration` invokes `generation-status?jobId=...` (`MainViewModel.kt:938`). The wire contract is pinned client-side by `MusicGenerationAccepted` and `MusicGenerationStatusResponse` with `requireValid()`: statuses serialize as `PROCESSING | UPLOADING | SYNTHESIZING | MASTERING | COMPLETED | FAILED`, and completion is defined by `music_generation_jobs`, never by catalog list size.

GO-001 and GO-002 produced the protobuf contract (`proto/musically/generation/v1/generation.proto`) and generated clients. `GenerationServiceClient` compiles into `shared/src/androidMain/kotlin/musically/generation/v1/` with unary `generateMusic` and `getGenerationStatus` methods. GO-003 and GO-004 implemented the Go handlers in `backend/internal/genserver`: owner-scoped reads that verify the Supabase JWT, never the service role, and an accepted-shape `GenerateMusic`. `connect-kotlin` 0.9.0 is already declared in `gradle/libs.versions.toml:92`.

GO-005 is the client swap. Per the ticket and the user decision recorded 2026-08-28, this is a single-path replacement: the generated Connect client becomes the only way the generation flow reaches a backend. There is no dual-run, no parity logging, no old-path retention in the app.

## Goal

- Swap the Android/shared generation flow onto `GenerationServiceClient.generateMusic` and `.getGenerationStatus`. Phone, TV, and Wear inherit the swap through `project(":shared")`.
- Keep `requireValid()` enforcement client-side after response mapping.
- Bring the web surface onto Connect now: `@connectrpc/connect-web` client, auth interceptor, and Go CORS, exercised by contract-parity tests.
- Leave `generate-music` and `generation-status` edge functions deployed and unreferenced until GO-006's traffic gate retires them.

## Non-goals

- Dual-run or parallel-path execution at any call site.
- Retiring or undeploying `generate-music` or `generation-status` (that is GO-006).
- Swapping `generate-full-track`, `generate-lyrics`, interaction, media, or narrative clients. No Go handlers exist for them yet; GO-003 and GO-004 cover only the two generation calls.
- Anonymous or Firebase-token authentication on the Connect surface. Supabase session tokens are the single token type on both platforms.
- Renaming `DataConnectRepository`, resolving `RtdbSessionManager`, or any ownership migration outside the generation slice.
- Deciding platform identity authority beyond the Connect surface.

## Design

### Transport

Android: `connect-kotlin` 0.9.0 plus okhttp, assembled as a `ProtocolClient` in `shared` DI (`NetworkModule`). Base URL comes from one config source per build: debug points at the local Go service (`http://10.0.2.2:<port>`), release points at the Cloud Run URL via `BuildConfig`. No hardcoded URLs at call sites.

Web: `@connectrpc/connect-web` with `@bufbuild/protobuf`, transport built from a `NEXT_PUBLIC` per-environment base URL. The transport's JSON or binary format matches the Connect server automatically.

### Auth and protocol interceptor

One interceptor abstraction per platform, registered for both unary and stream paths so follow-up slices (interaction, media) inherit it without changes:

- Token lifecycle: reads the current Supabase session token, refreshes through the session refresh flow when near or past expiry, and clears on session invalidation. A request never leaves with an expired token.
- Context propagation: caller deadlines and cancellation flow through the Connect unary and stream contexts. Android passes the ViewModel scope; web passes the caller's `AbortSignal`. Cancelling `musicGenerationJob` cancels the in-flight Connect call.
- Protocol headers: `Connect-Protocol-Version`, `Accept-Encoding`, and content type are set by the transport and interceptor; browser CORS is a server concern.
- No token: fail closed as unauthenticated.

The Go server keeps its JWT verification and owner scoping from GO-003 unchanged. It adds CORS middleware that allows the configured web origin only.

### Android call-site swap

`generateMusicFromCameraImage` and `pollMusicGeneration` move from `supabaseClient.functions.invoke(...)` to the generated client. Request and response map to the existing in-memory models (`MusicGenerationAccepted`, `MusicGenerationStatusResponse`) so the UI state machine is unchanged: thinking text, 60-iteration polling with 2000 ms delay, track insertion, `playTrack`, failure message, replacement via `musicGenerationJob.cancel()`, and cancellation on ViewModel disposal. `requireValid()` runs after mapping exactly as today.

### Web surface

The web client has no `generate-music` or `generation-status` call site today. Web generation runs through Firebase Functions agents and the `/api/music` REST path. GO-005 therefore wires the web Connect client and interceptor and proves contract parity by tests; the first runtime web call lands with a follow-up slice that has a web call site (the full-track route once a `GenerateFullTrack` Go handler exists, or the first generation-status read the web UI needs). The web client carries the Supabase session token from the existing `supabase-js` client.

## Testing and verification

Red: the host test fails because ViewModel polling is not driven by `GenerationServiceClient`. All TEST-004 cases hold: empty image rejected, accepted job submitted, processing polling, completed track update, failure, timeout, replacement, and cancellation on disposal/new generation.

Green: implement the transport, interceptor, DI wiring, and call-site swap per this design; keep `requireValid()`.

Pass:

- `:shared:testAndroidHostTest` green with the Connect path driving polling.
- Parity table tests on both platforms assert the generated DTOs against the pinned wire shapes: enum casing, camelCase fields, `durationMs` as a string, and the completed track shape.
- `npm run test:functions` stays green. The worker and job lifecycle are untouched; a job created through the Go handler completes through the existing worker unchanged.
- Web build and the new web parity tests green; Go `go test ./...`, `go build`, `go vet` green.
- `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew assembleDebug lint --no-daemon` green. Host-test resource linking failures (missing SplashScreen theme attributes) are reported separately and never answered by weakening the generation contract.

Validation order follows Phase 5 of the migration procedure: `buf lint`, `buf breaking`, `buf generate` dirty-diff, Go build/vet, Android compiles and host tests, then function tests.

## Risks and mitigations

- No web call site exists today, so the web slice is client and parity infrastructure, not a user-visible swap. The spec claims only what it delivers; web runtime migration is a follow-up slice.
- Edge functions remain live until GO-006. The app no longer references them, so there is no traffic loss, and deletion stays gated on evidence.
- Base URL drift between debug and release. One config source and one transport factory for each platform.
- `connect-kotlin` unary methods take a `Headers` map. Auth goes through `ProtocolClient` interceptors, not per-call headers, so no call site can forget auth.
- CORS misconfiguration in production. The allowed origin comes from a server-side environment variable; CI validates the middleware config.
- Host tests failing on SplashScreen theme resources before code runs. Reported separately, never fixed by weakening the contract.

## Recommended implementation sequence

1. Android: add the DI `ProtocolClient` factory and wire `GenerationServiceClient`; move the two call sites; keep model mapping and `requireValid()`.
2. Host tests red to green. TEST-004 drives polling through the Connect client.
3. Web: add deps, generation client, auth interceptor, and parity tests; add Go CORS middleware.
4. Parity table tests on both platforms against the pinned wire shapes.
5. Full Phase 5 validation loop, then commit.
6. GO-006 (deploy Go service, soak traffic, retire edge functions in a dedicated commit) and GO-007 (CI contract gate) follow as separate tickets.

## Out of scope

- Retiring edge functions, full-track/lyrics/interaction/media/narrative swaps.
- Identity authority migration beyond the Connect surface.
- `DataConnectRepository` naming, `RtdbSessionManager`, and other ownership migrations.
- MockDeviceKit or device-side changes.

## References

- `docs/testing-strategy.md`: GO-001 to GO-007, TEST-004, validation commands.
- `docs/go-buf-contract-migration-procedure.md`: Phase 4 (client wiring) and Phase 5 (validation).
- `proto/musically/generation/v1/generation.proto`.
- `backend/internal/genserver`: GO-003/GO-004 handlers.
- `shared/src/androidMain/kotlin/musically/generation/v1/GenerationServiceClient.kt`.
- `shared/src/androidMain/kotlin/com/musically/studio/ui/MainViewModel.kt:900-992`: current call sites.
- `gradle/libs.versions.toml:92`: `connect-kotlin` 0.9.0.