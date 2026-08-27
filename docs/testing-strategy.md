# Testing strategy

## Scope

Supabase is the backend authority for client-facing features. Tests must prove observable behavior at each platform boundary rather than implementation details.

## TDD tickets

### TEST-001 — Web behavior contract

- **Red:** add Vitest/Testing Library cases for sign-in state, generation submit, processing, completed audio, failed generation, and empty input.
- **Green:** implement the smallest UI/client changes needed for those cases.
- **Pass:** user actions produce the expected visible state and Supabase request; no success is inferred from a local placeholder.

### TEST-002 — Supabase function contract

- **Red:** test authenticated/unauthenticated requests, method validation, malformed JSON, empty fields, owned job lookup, and terminal response shapes.
- **Green:** implement the minimal Edge Function behavior.
- **Pass:** functions return stable status codes and payloads, and RLS prevents cross-user access.

### TEST-003 — Generation worker contract

- **Red:** test one job claim, provider success, provider failure, retry/lease expiry, and duplicate delivery.
- **Green:** implement one idempotent worker using server-side secrets.
- **Pass:** success creates playable storage media and a track; failures become terminal job state.

### TEST-004 — Android generation contract

- **Red:** test empty image, accepted job, processing polling, completion, failure, timeout, replacement, and ViewModel cleanup.
- **Green:** retain only the direct Supabase client flow required by the contract.
- **Pass:** a completed response updates visible track/playback state and cancellation stops polling.

### TEST-005 — Android device journey

- Launch the real app on an emulator/device.
- Exercise camera/generation entry points, deep links, authentication, and playback.
- Use UI Automator only for system UI such as permissions.
- **Pass:** actual backend responses and audio playback are observed.

### TEST-006 — TV and Wear smoke coverage

- Verify platform modules compile.
- Exercise only platform-specific entry points: playback, wearable registration/permissions, and device/session cleanup.
- Use MockDeviceKit only if the dependency is actually present and supported by the configured SDK.

### TEST-007 — Observability

- Sentry: controlled staging exception and generation failure event.
- PostHog: redacted generation-start/completed/failed events.
- **Pass:** observability failure never blocks product behavior and no prompts, image bytes, tokens, or private URLs are emitted.

## CI order

```text
web install/build/tests
→ Supabase function typecheck/tests
→ worker typecheck/tests
→ Supabase migration lint/reset
→ Android shared host tests
→ Android/TV/Wear compile
→ APK package
→ emulator smoke tests
→ staging generation request-to-playback check
```

## Commands

```bash
npm ci
npm run build
npm run test:web -- --run
npm --prefix supabase/functions/<function> run test
supabase db reset --local --no-seed --yes
supabase db lint --local --schema public --fail-on error
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :shared:testAndroidHostTest --no-daemon
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew assembleDebug --no-daemon
```

The Android host-test task must be repaired if resource linking fails before test execution. A build or typecheck pass alone is not a functional generation pass.
