# Musically Studio release-readiness implementation plan

Date: 2026-08-24  
Scope: Android app/shared module, web client, TV, Wear, Android Auto, Meta Wearables DAT, Supabase migration, and the remaining Firebase/Data Connect paths.

## Executive decision

The repository is not release-ready. Stop feature expansion and run the workstreams in this order:

1. Restore a compiling Android baseline and establish reproducible web verification.
2. Close release-blocking security and platform gaps: Android Auto host validation, exported-intent authorization, App Check/reCAPTCHA configuration, foreground-service launch handling, and release-only DAT configuration.
3. Make Supabase the single production backend boundary and migrate the remaining Firebase/Data Connect paths into it.
4. Replace production-visible simulations and incomplete surfaces with real behavior; do not delete the features merely because they are currently stubbed.
5. Re-run release, policy, and device-matrix gates before any store submission.

This is an implementation plan, not a claim that the current architecture documents are authoritative. The existing `.lavish/backend_audit.html` describes a stale Firebase/Data Connect blueprint, while `.lavish/axi_architecture.html` describes unrelated Cloudflare payment architecture. No Terraform/IaC source was found; `functions/cloud_run_worker/Dockerfile` is the only deployment-shaped artifact discovered. The intended target, based on the migration decision, is Supabase.

## Current evidence and release impact

| ID | Severity | Verified evidence | Release impact | Required outcome |
|---|---|---|---|---|
| R-01 | P0 | `app/src/main/java/com/musically/studio/auto/LyriaCarAppService.kt:11-16` returns `HostValidator.ALLOW_ALL_HOSTS_VALIDATOR` in both debug and release branches. | Any host can bind to the Android Auto service; the release branch is explicitly still simplified. | Allow-list only approved host package/signatures in release; keep allow-all behind a debug-only build gate. |
| R-02 | P0 | `app/src/main/AndroidManifest.xml:62-85` exports `MainActivity`; `MainActivity.kt:236-249` consumes `DESTINATION` and `PROMPT` from any non-`ACTION_VIEW` intent. | An external app can send an explicit non-view intent and trigger navigation or a text command. The current action check is not an authorization boundary. | Narrow exported entry points, use signed/internal routing or a signature permission, sanitize and validate every accepted action/extra, and test malicious explicit intents. |
| R-03 | P0 | `index.ts:67-82` configures App Check with `6Ld_placeholder_recaptcha_enterprise_key`; Android uses `REPLACE_WITH_YOUR_KEY` at `app/src/main/res/values/strings.xml:8`, and skips initialization in `MyApplication.kt:51-62`. | `enforceAppCheck: true` is enabled on callable token/generation APIs, but client attestation is still placeholder-driven and can be inactive or fail at runtime. | Inject real per-environment keys through release configuration, fail CI on placeholders, and verify valid/invalid App Check behavior against deployed functions. |
| R-04 | P0 | `shared/build.gradle.kts:186-196` and `NetworkModule.kt:29-48` show the Android client already moving to Supabase, while Functions/Data Connect/Firestore/RTDB still own backend behavior. | The migration is incomplete: clients can authenticate/read/write through Supabase while privileged workflows and durable records remain Firebase-owned. This creates split-brain authorization, data ownership, and retry semantics. | Make Supabase the production source of truth: Supabase Auth, Postgres/RLS, Edge Functions, Storage, Realtime, and Queues/pgmq. Port or retire Firebase paths only after parity and reconciliation tests pass. |
| R-05 | P0 | `functions/src/worker.ts:80-96` sets `resultUrl` to `https://example.com/generated-audio.mp3` and labels the task completed; `music.ts:78-95` returns success for `tweakInstrumentation` without applying a tweak. | A user can receive a successful generation result that is not generated media, and a successful mutation that performs no work. | Use the real generation/storage pipeline or return a typed unavailable/error state; never mark simulated work completed in production. |
| R-06 | P0 | `:shared:compileDebugKotlinAndroid` fails in `MainViewModel+Auth.kt`, `ChatViewModel.kt`, `DiscoverScreen.kt`, `GenerateCoverScreen.kt`, `JamTriviaScreen.kt`, `PremiumPlansScreen.kt`, `SettingsScreen.kt`, and `SupabaseMusicRepository.kt`. | The Android debug baseline does not compile, so release artifacts cannot be trusted. | Fix compile errors, then make compile/test/lint gates mandatory in CI. |
| R-07 | P1 | `shared/src/androidMain/kotlin/com/musically/studio/ui/jetcaster/ui/podcast/PodcastDetailsViewModel.kt:44-62` returns `Unknown Podcast` and an empty episode list; `:79-83` has an intentionally empty delete action. `tv/.../ProfileScreen.kt:23-25` renders `NotAvailableFeature`. | User-facing TV/podcast/profile paths can present non-functional or empty experiences. | Keep the features in scope and implement them against Supabase repositories with explicit loading/error/empty states; use temporary unavailable states only as honest error handling, never as completion. |
| R-08 | P1 | `app/src/main/res/xml/app_metadata.xml:3-10` documents `addToQueue`, but `MaveAppFunctionService.kt` exposes no matching app function. | Assistant/App Function callers can discover a capability that cannot be routed. | Make metadata generated from the actual function surface, or implement and test `addToQueue`. |
| R-09 | P1 | `app/src/main/java/com/musically/studio/appfunctions/MaveAppFunctionService.kt:156-176` starts foreground/background services from an app-function path; `MainViewModel.kt:965-971` and `MainViewModel+Wearable.kt:177-187` also call `startForegroundService` without a visible-state contract. | Android 12+ background restrictions and Android 14+ while-in-use/type checks can throw at runtime. | Gate starts on a user-visible action or documented exemption, declare/check service types and runtime permissions, catch typed platform failures, and surface recovery UI. |
| R-10 | P1 | `app/src/main/res/values/strings.xml:4-7` and `firebase-applet-config.json` use default Firebase auth domains; `app/google-services.json:13-14` contains an additional `com.example.myapp` client alongside `com.musically.studio`. | Release identity/deep-link configuration is ambiguous and sample identity remains in production configuration. | Keep only the production package/client entries, validate signing fingerprints, and use a verified production auth domain/redirect contract. |
| R-11 | P1 | `shared/src/androidMain/kotlin/com/example/jetcaster/...` and TV/Wear manifests retain `com.example.jetcaster` sample identity; `wear/.../PodcastDetailsScreen.kt:261-277` contains preview-only no-op callbacks. | Store artifacts can expose sample package names or appear incomplete during review. | Rename production packages/resources and implement real callbacks in production paths; retain no-op callbacks only in preview/test source sets. |
| R-12 | P1 | `npm run test:web` and `npm run build` cannot start because `vitest` and `vite` are absent from the workspace; `package.json` defines `test:web` but no `test` script. | Web verification is not reproducible from the current checkout and the documented generic test command is wrong. | Install from the lockfile in CI, run `npm run test:web`, `npm run build`, typecheck/lint if configured, and document the exact commands. |
| R-13 | P2 | `app/src/main/java/com/musically/studio/MainActivity.kt:130-140` swallows the no-email-client case; `MaveAppFunctionService.kt:167-176` logs service-start failure but callers can still report success through higher-level flows. | Failures become silent or misleading and are difficult to diagnose in store builds. | Return typed failure state, show actionable UI/toast, and assert failure propagation in tests. |

## Implementation sequence

### Phase 0 — Freeze and establish a clean verification contract

Create a release branch from the intended snapshot and record the current dirty-tree boundary. Do not mix the remediation with unrelated deletes or generated files. Add CI jobs for:

- `./gradlew :shared:compileDebugKotlinAndroid :app:assembleDebug`
- `./gradlew test lint`
- `npm ci` followed by `npm run test:web` and `npm run build`
- placeholder/secret scans that fail on `REPLACE_WITH`, `6Ld_placeholder`, `example.com/generated`, `xxx.a.run.app`, and release `0` DAT credentials
- manifest/exported-component and Firebase configuration checks

Acceptance: a fresh checkout with declared tool versions can run all commands, and every failure is attached to a file/line or a test report.

### Phase 1 — Restore the Android compile baseline

Fix the compiler errors in dependency order rather than suppressing them:

1. Align Supabase MFA API usage in `MainViewModel+Auth.kt` with the pinned library version and make it the canonical auth path.
2. Repair model/API drift in `ChatViewModel`, `SupabaseMusicRepository`, `PremiumPlansScreen`, and the settings auth accessors.
3. Restore missing state/imports in `DiscoverScreen`, `GenerateCoverScreen`, and `JamTriviaScreen`.
4. Re-run compile after each cluster; add focused unit tests for auth, chat mapping, catalog/premium state, and wearable state.

Acceptance: `:shared:compileDebugKotlinAndroid` and `:app:assembleDebug` pass with no new generated or source deletions required to hide errors.

### Phase 2 — Close the release security/platform gates

#### Android Auto and exported intents

- Replace the release `ALLOW_ALL_HOSTS_VALIDATOR` branch with an allow-list built from approved Android Auto host package/signature data. Keep the development validator in a debug-only implementation.
- Decide whether `MainActivity` needs to remain exported. If it does, accept only the documented launcher/deep-link actions and protect app-function/internal command routes with a signature permission or a non-exported trampoline.
- Apply the same validation in `onCreate` and `onNewIntent`; reject unknown actions, destinations, oversized prompts, and malformed URIs.
- Add instrumentation tests for external explicit intents, `ACTION_VIEW` links, replayed intents, and missing extras.

#### App Check, secrets, and token issuance

- During the migration, either configure the existing Firebase App Check path with real environment-specific keys or remove that Firebase callable path before release; never leave placeholder enforcement in a live route.
- Use Supabase Auth JWT verification plus Postgres RLS/Edge Function authorization as the target boundary; add negative tests for missing, expired, wrong-user, and forged-role tokens.
- Keep Gemini/provider secrets server-side. The web currently receives short-lived tokens through `/api/music/live-token` and `/api/music/token`; retain that design, but bind issuance to authenticated user, App Check, quota, origin/rate limits, short TTL, and one-use semantics.
- Treat Firebase config and Supabase anon/publishable keys as client configuration, not server secrets, but restrict provider keys, remove unused clients, and stop hardcoding environment-specific endpoints in shared release code.
- Add a CI scan and a deployed negative test for missing/invalid App Check.

#### Foreground services and permissions

- Centralize service launch in a lifecycle-aware coordinator.
- Require a visible user action for camera/microphone starts; use a notification or other documented exemption only when the product flow genuinely qualifies.
- Verify manifest service types and Android 14+ permission prerequisites before start; map `ForegroundServiceStartNotAllowedException` and `SecurityException` to UI state.
- Test background, locked, permission-denied, folded/glasses-disconnected, and rapid-stop/restart cases on API 34+.

Acceptance: security tests demonstrate that unauthorized Auto hosts/intents cannot invoke app behavior; App Check rejects invalid callers; service starts either succeed under a documented condition or produce an actionable error.

### Phase 3 — Complete the Supabase migration

The intended production backend is Supabase because the migration was driven by cost and platform simplification. The repository currently has a partially migrated client alongside Firebase callable Functions, Firebase Auth/Firestore/RTDB, and Firebase Data Connect. Use Supabase as the single request path per capability:

| Capability | Supabase owner | Migration action |
|---|---|---|
| Identity/session | Supabase Auth | Make Android, web, TV, Wear, and Edge Functions use the same Supabase JWT/session contract. Remove Firebase Auth reads from production paths. |
| AI and privileged provider calls | Supabase Edge Functions | Port callable Functions into authenticated Edge Functions; keep provider secrets in Supabase project secrets and expose typed user/service routes. |
| Relational catalog/history | Supabase Postgres | Port Data Connect schema/operations into SQL migrations, views/RPCs, generated types, and RLS-backed repositories. |
| User/billing | Supabase Postgres | Store billing projections in protected tables; webhook Edge Functions use service-role access and idempotency keys. |
| Ephemeral task/session state | Supabase Realtime + Postgres status tables | Publish status changes from workers and retain durable task state for recovery; do not use client-writable status as authority. |
| Durable media | Supabase Storage | Replace Firebase Storage URLs with bucket policies, signed URLs, upload finalization, and lifecycle cleanup. |
| Async generation/work | Supabase Queues/pgmq + worker | Queue generation, telemetry, and interaction jobs with visibility timeout, retry, dead-letter/archive behavior, and idempotent completion. |

Use Supabase Edge Functions for short authenticated requests and orchestration; use Queues/pgmq plus a worker for long-running generation and ingestion. Do not rely on an Edge Function background task as the durable job system for work that must survive instance shutdown. Add an architecture decision record naming the owner, auth token, consistency model, retry/idempotency key, and rollback path for every capability. Do not attempt a live dual-write without reconciliation and observability.

Acceptance: Android, web, and Edge Functions use the same Supabase identity; a generated track/podcast/payment can be traced from request to queue message to task state to durable record/media; retries are idempotent; Firebase production paths are either migrated with parity evidence or explicitly retired; local `10.0.2.2:54321` values never ship in release.

### Phase 4 — Productionize every stubbed feature

- Replace `example.com/generated-audio.mp3` and the worker's “simulate generation completion” path with the actual AI/Storage worker backed by Supabase Queues and Postgres status; a failed provider call must produce a retryable failure, not completed state.
- Implement `tweakInstrumentation` as a real Supabase Edge Function and persist the resulting track/version, or return a typed not-yet-available error without claiming success.
- Replace `Unknown Podcast`/empty episode fallback with Supabase repository loading and explicit loading/error/empty states.
- Implement the documented `addToQueue` App Function behavior through the Supabase playback/queue repository; keep the capability discoverable only when its implementation is registered.
- Replace TV `NotAvailableFeature` routes with real Supabase-backed profile/data flows; preserve the feature and use an unavailable state only for a genuine device capability limitation.
- Rename copied `com.example.jetcaster` production packages/resources and remove extra `com.example.myapp` Firebase client configuration.
- Keep preview no-op callbacks in preview source sets only; production callbacks must have behavior or a typed unavailable result.

Acceptance: no shipped request can report success while returning fabricated media/data, all discoverable app functions map to an implementation, and a release artifact contains only production identity/configuration.

### Phase 5 — Release and policy validation

Run the full matrix after the above phases:

- Android API 34/35/37: auth, account deletion, deep links, Auto, foreground camera/microphone, playback, offline/reconnect, and App Check.
- Meta glasses: registration, permissions, device selection, session start/stop, stream state, disconnect/reconnect, and release DAT credentials.
- TV/Wear: navigation, loading/error/empty states, playback queue, profile/account actions, and package/resource identity.
- Web: production build, authenticated token issuance, App Check, camera permission denial, upload limits, route refresh/deep links, logout/account deletion, and network failure states.
- Backend: Supabase Auth/RLS, Edge Function authorization, quota race, Queues/pgmq retry/archive behavior, Postgres authorization, Storage policies, Realtime ownership, and idempotent worker completion.

Release acceptance is a green build/test/lint matrix, zero placeholder/stub scan hits in shipped source, no unresolved P0/P1 findings, and a signed artifact review against the exact project `musically-studio` configuration.

## Dependencies and ownership

- Product/security owner: decide the canonical backend and whether Auto, TV profile, podcast details, and advanced AI actions are in this release.
- Android owner: compile baseline, exported components, Auto validator, foreground services, DAT release configuration.
- Web owner: App Check, token issuance UX, reproducible npm verification, camera/upload failure states.
- Backend owner: Supabase Auth/Postgres/RLS, Edge Functions, Queues/pgmq workers, Realtime, Storage, and migration parity.
- Release/QA owner: device matrix, Play/App Store declarations, signing fingerprints, production config validation.

The highest-leverage dependency is the Supabase migration contract. Do not finish feature migrations against both Firebase and Supabase simultaneously; migrate one capability at a time with parity evidence and a retirement checklist for its Firebase path.

## Limitations and open decisions

- No deployed environment, Supabase project configuration, queue/worker limits, RLS policies, provider secrets, or production billing integrations were inspected. Deployment verification remains required.
- The Firebase API key in `app/google-services.json` and the Supabase anon/publishable key are client-visible configuration values; the audit did not find a raw Gemini secret in browser code. The risk is migration residue, permissive RLS/function boundaries, unrestricted provider credentials, and token issuance controls—not proof that those client values are server secrets.
- `npm ci` was not run because dependency installation changes the workspace and was outside the requested report-only scope. The current web result is therefore “not executable from this checkout,” not “tests failed.”
- Current working-tree changes are broad and pre-existing. Before implementation, create a known baseline commit or provide an explicit patch boundary.

## Authoritative references

- Android Auto `HostValidator`: https://developer.android.com/reference/androidx/car/app/validation/HostValidator
- Android foreground-service background restrictions: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
- Android foreground-service launch and type requirements: https://developer.android.com/develop/background-work/services/fgs/launch
- Meta Wearables DAT developer docs: https://wearables.developer.meta.com/docs/develop/
- Meta Wearables Android API reference: https://wearables.developer.meta.com/docs/reference/android/dat/0.8
- Supabase architecture: https://supabase.com/docs/guides/getting-started/architecture
- Supabase Edge Functions and authentication: https://supabase.com/docs/guides/functions and https://supabase.com/docs/guides/functions/auth
- Supabase Queues/pgmq: https://supabase.com/docs/guides/queues
- Supabase background tasks: https://supabase.com/docs/guides/functions/background-tasks
