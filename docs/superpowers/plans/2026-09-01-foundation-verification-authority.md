# Foundation Verification and Authority Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Establish executable language and platform verification plus a machine-checked provider authority registry before cross-platform identity migration.

**Architecture:** Separate web, Firebase Functions, and Deno type systems instead of compiling incompatible runtimes together. Make Wear and TV tests exercise production state, decouple TV from optional Meta build requirements, and encode migration safety as a validated authority registry.

**Tech Stack:** TypeScript 5.9, Node 22, Vite 8, Vitest 4, Deno 2.9.5, Go 1.25.0, Kotlin 2.x, AGP 9.3.2, Wear Compose 1.6.2, JUnit 4, Robolectric 4.16.1, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-09-01-foundation-verification-authority-design.md`

## Global Constraints

- Preserve all unrelated and pre-existing worktree changes.
- Do not introduce mocks, stubs, no-op behavior, fabricated success, or silent failure-to-empty conversion.
- Keep Meta DAT feature work out of this workstream.
- Keep optional Meta dependencies and permissions from blocking TV or Wear.
- Retain full raw compiler and type-checker diagnostics on failure.
- Do not change a deployed writer or retire a provider in this workstream.
- Treat Go 1.25.0, Deno 2.9.5, JDK 17, Android SDK 37, AGP 9.3.2, and Wear Compose 1.6.2 as pinned inputs.
- Use the official extracted Wear Compose 1.6.2 samples as the Wear UI source of truth.

## File map

| File | Responsibility |
|---|---|
| `tsconfig.web.json` | Strict web-only TypeScript program |
| `package.json` | Stable local verification commands |
| `scripts/deno-functions.mjs` | Discover and check every real Edge Function entry point |
| `scripts/deno-functions.test.mjs` | Verify discovery against the repository filesystem |
| `vite.config.ts` | Match Vite host and root alias types to the web compiler |
| `src/web/config/clientConfig.ts` | Validate browser configuration without embedded production placeholders |
| `src/web/config/clientConfig.test.ts` | Prove development and production configuration behavior |
| `index.ts` | Consume validated App Check configuration and root-relative imports |
| `wear/build.gradle` | Correct Wear test dependency scopes |
| `wear/src/test/java/com/example/jetcaster/ui/player/PlayerViewModelTest.kt` | Exercise the real player and production ViewModel |
| `wear/src/main/java/com/example/jetcaster/MaveWearApp.kt` | Separate real ViewModel wiring from testable production content |
| `wear/src/test/java/com/example/jetcaster/NavigationTest.kt` | Exercise the active production Wear content |
| `tv/build.gradle.kts` | Remove Meta credential and DAT build coupling; add test dependencies |
| `tv/src/main/AndroidManifest.xml` | Remove permissions and services unrelated to shipped TV behavior |
| `tv/src/main/java/com/example/jetcaster/tv/ui/JetcasterAppState.kt` | Existing typed TV destinations and application navigation API |
| `tv/src/main/java/com/example/jetcaster/tv/ui/NavigationState.kt` | Existing multi-stack production navigation state |
| `tv/src/main/java/com/example/jetcaster/tv/ui/Navigator.kt` | Existing production TV transition implementation |
| `tv/src/test/java/com/example/jetcaster/tv/ui/NavigatorTest.kt` | Exercise production TV navigation transitions |
| `docs/architecture/backend-authority-registry.yaml` | Audited current and target provider ownership |
| `scripts/authority-registry.mjs` | Parse and enforce authority/cutover invariants |
| `scripts/authority-registry.test.mjs` | Exercise the real registry and invalid-state rejection |
| `.github/workflows/production.yml` | Run the same verification gates in CI |

---

### Task 1: Separate TypeScript runtimes and secure web bootstrap configuration

**Files:**

- Create: `tsconfig.web.json`
- Create: `src/web/config/clientConfig.ts`
- Create: `src/web/config/clientConfig.test.ts`
- Modify: `package.json`
- Modify: `vite.config.ts`
- Modify: `vitest.config.ts`
- Modify: `index.ts`
- Modify: the web style imports reported by the scoped compiler

**Interfaces:**

- Consumes: `ImportMetaEnv`, `firebase-applet-config.json`, `import.meta.env.DEV`
- Produces: `readClientConfig(env: Record<string, unknown>, isDevelopment: boolean): ClientConfig`
- Produces commands: `npm run typecheck:web`, `npm run typecheck:functions`, `npm run typecheck`

- [ ] **Step 1: Capture the current mixed-runtime failure**

Run:

```bash
npx tsc --noEmit --pretty false
```

Expected: FAIL with web style import errors, Vite configuration typing, and unrelated Functions or Deno type universes in the same diagnostic stream.

- [ ] **Step 2: Write production-configuration behavior tests**

Add `src/web/config/clientConfig.test.ts`:

```ts
import { describe, expect, it } from "vitest";
import { readClientConfig } from "./clientConfig";

describe("readClientConfig", () => {
  it("requires an App Check site key in production", () => {
    expect(() => readClientConfig({}, false)).toThrow(
      "VITE_RECAPTCHA_ENTERPRISE_SITE_KEY is required",
    );
  });

  it("allows App Check to be absent only in local development", () => {
    expect(readClientConfig({}, true)).toEqual({ appCheckSiteKey: null });
  });

  it("returns the configured production key", () => {
    expect(
      readClientConfig({ VITE_RECAPTCHA_ENTERPRISE_SITE_KEY: "site-key" }, false),
    ).toEqual({ appCheckSiteKey: "site-key" });
  });
});
```

- [ ] **Step 3: Run the focused test and verify failure**

Run:

```bash
npm run test:web -- --run src/web/config/clientConfig.test.ts
```

Expected: FAIL because `src/web/config/clientConfig.ts` does not exist.

- [ ] **Step 4: Add the strict web project**

Create `tsconfig.web.json`:

```json
{
  "extends": "./tsconfig.json",
  "compilerOptions": {
    "allowJs": false,
    "baseUrl": ".",
    "paths": { "@/*": ["*"] },
    "strict": true,
    "noImplicitReturns": true,
    "noUncheckedIndexedAccess": true,
    "types": ["node", "vite/client", "vitest/globals"]
  },
  "include": [
    "index.ts",
    "src/web/**/*.ts",
    "src/web/**/*.tsx",
    "vite.config.ts",
    "vitest.config.ts",
    "vitest.setup.ts"
  ],
  "exclude": ["functions", "supabase", "node_modules", "dist", "build", "docs"]
}
```

Add these `package.json` scripts without removing existing commands:

```json
"typecheck:web": "tsc -p tsconfig.web.json --noEmit --pretty false",
"typecheck:functions": "tsc -p functions/tsconfig.json --noEmit --pretty false",
"typecheck": "npm run typecheck:web && npm run typecheck:functions"
```

- [ ] **Step 5: Implement validated client configuration**

Create `src/web/config/clientConfig.ts`:

```ts
export interface ClientConfig {
  readonly appCheckSiteKey: string | null;
}

export function readClientConfig(
  env: Record<string, unknown>,
  isDevelopment: boolean,
): ClientConfig {
  const raw = env.VITE_RECAPTCHA_ENTERPRISE_SITE_KEY;
  const appCheckSiteKey = typeof raw === "string" ? raw.trim() : "";
  if (!appCheckSiteKey && !isDevelopment) {
    throw new Error("VITE_RECAPTCHA_ENTERPRISE_SITE_KEY is required");
  }
  return { appCheckSiteKey: appCheckSiteKey || null };
}
```

Update `index.ts` to use relative imports and call `readClientConfig(import.meta.env, import.meta.env.DEV)`. Initialize App Check only when `appCheckSiteKey` is non-null. Production startup fails before Firebase feature use when the key is missing; local development logs that App Check is intentionally inactive.

- [ ] **Step 6: Correct compiler-reported web errors**

Rename every `*.styles.styles` import to the existing `*.styles` module, change `preview.allowedHosts` from `true` to an explicit string array, and make Vite and Vitest aliases both resolve `@` to the repository root:

```ts
allowedHosts: ["localhost", "127.0.0.1"],
resolve: { alias: { "@": path.resolve(__dirname, ".") } },
```

For each remaining scoped diagnostic, correct the causal expression and retain the full output. Do not weaken `strict` or add blanket casts.

- [ ] **Step 7: Run the focused and scoped gates**

Run:

```bash
npm run test:web -- --run src/web/config/clientConfig.test.ts
npm run typecheck:web
npm run typecheck:functions
npm run build
```

Expected: all commands PASS with no TypeScript errors.

- [ ] **Step 8: Commit the task**

```bash
git add package.json tsconfig.web.json vite.config.ts vitest.config.ts index.ts src/web/config src/web/components
git commit -m "build: separate TypeScript verification boundaries"
```

### Task 2: Add deterministic Deno verification and provision pinned toolchains

**Files:**

- Create: `scripts/deno-functions.mjs`
- Create: `scripts/deno-functions.test.mjs`
- Modify: `package.json`
- Modify: `.github/workflows/production.yml`

**Interfaces:**

- Produces: `discoverDenoFunctions(root: string): readonly DenoFunctionEntry[]`
- Produces command: `npm run typecheck:supabase`
- Requires: Deno 2.9.5 and Go 1.25.0

- [ ] **Step 1: Write the real-filesystem discovery test**

Create `scripts/deno-functions.test.mjs` using Node's built-in test runner. It must call `discoverDenoFunctions("supabase/functions")`, assert the returned paths are sorted, assert every returned path ends in `/index.ts`, and compare the result to a direct filesystem enumeration of every real function directory.

- [ ] **Step 2: Run the test and verify failure**

Run:

```bash
node --test scripts/deno-functions.test.mjs
```

Expected: FAIL because `scripts/deno-functions.mjs` does not exist.

- [ ] **Step 3: Implement deterministic discovery and checking**

Create `scripts/deno-functions.mjs`:

```js
import { existsSync, readdirSync } from "node:fs";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { spawnSync } from "node:child_process";

/** @typedef {{ entry: string, config: string | null }} DenoFunctionEntry */

/** @returns {readonly DenoFunctionEntry[]} */
export function discoverDenoFunctions(root) {
  return readdirSync(root, { withFileTypes: true })
    .filter((item) => item.isDirectory())
    .map((item) => join(root, item.name))
    .filter((directory) => existsSync(join(directory, "index.ts")))
    .sort()
    .map((directory) => ({
      entry: join(directory, "index.ts"),
      config: existsSync(join(directory, "deno.json"))
        ? join(directory, "deno.json")
        : null,
    }));
}

/** @param {readonly DenoFunctionEntry[]} entries */
export function checkDenoFunctions(entries) {
  const denoBinary = process.env.MUSICALLY_DENO_BIN || "deno";
  for (const { entry, config } of entries) {
    const args = ["check"];
    if (config) args.push("--config", config);
    args.push(entry);
    const result = spawnSync(denoBinary, args, { stdio: "inherit" });
    if (result.error) throw result.error;
    if (result.status !== 0) return result.status ?? 1;
  }
  return 0;
}

const invokedPath = process.argv[1] ? pathToFileURL(resolve(process.argv[1])).href : null;
if (invokedPath === import.meta.url) {
  process.exitCode = checkDenoFunctions(discoverDenoFunctions("supabase/functions"));
}
```

For each directory containing `index.ts`, the implementation selects that directory's `deno.json` when present. It streams complete compiler output and stops with the exact child exit code on the first failure.

Add scripts:

```json
"test:tooling": "node --test scripts/*.test.mjs",
"typecheck:supabase": "node scripts/deno-functions.mjs"
```

- [ ] **Step 4: Provision exact local binaries outside the repository**

Install Go 1.25.0 under `/tmp/musically-toolchains/go1.25.0` from `https://go.dev/dl/go1.25.0.linux-amd64.tar.gz` and Deno 2.9.5 under `/tmp/musically-toolchains/deno-2.9.5` from `https://github.com/denoland/deno/releases/download/v2.9.5/deno-x86_64-unknown-linux-gnu.zip`. Download the adjacent official `.sha256` or `.sha256sum` files, verify them with `sha256sum --check`, and extract only after verification.

Run:

```bash
/tmp/musically-toolchains/go1.25.0/bin/go version
/tmp/musically-toolchains/deno-2.9.5/deno --version
```

Expected: exact versions 1.25.0 and 2.9.5.

- [ ] **Step 5: Run complete Deno and Go gates**

Run the Deno command with `/tmp/musically-toolchains/deno-2.9.5` first on `PATH`. Run these commands from `backend` with the pinned Go binary:

```bash
go test ./...
go test -race ./...
go build ./...
go vet ./...
```

Expected: every command PASS. Inspect complete raw diagnostics for any failure and correct the responsible source before continuing.

- [ ] **Step 6: Pin CI versions and commands**

Update `.github/workflows/production.yml` to use Go `1.25.0`, Deno `2.9.5`, `npm run typecheck`, `npm run typecheck:supabase`, `npm run test:tooling`, Go race testing, and existing Buf generation drift checks.

- [ ] **Step 7: Commit the task**

```bash
git add package.json scripts/deno-functions.mjs scripts/deno-functions.test.mjs .github/workflows/production.yml
git commit -m "build: verify Go and Deno runtimes reproducibly"
```

### Task 3: Restore Wear production-behavior tests without test doubles

**Files:**

- Modify: `wear/build.gradle`
- Modify: `wear/src/main/java/com/example/jetcaster/MaveWearApp.kt`
- Modify: `wear/src/test/java/com/example/jetcaster/NavigationTest.kt`
- Modify: `wear/src/test/java/com/example/jetcaster/ui/player/PlayerViewModelTest.kt`
- Modify: `wear/src/main/java/com/example/jetcaster/ui/player/PlayerViewModel.kt`

**Interfaces:**

- Consumes: `RealEpisodePlayer(Context)`, `PlayerViewModel(EpisodePlayer)`
- Produces: `PlayerViewModel.onNext()` and `PlayerViewModel.onPrevious()`

- [ ] **Step 1: Run the current Wear test task and retain its failures**

Run:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :wear:testDebugUnitTest --no-daemon --console=plain --stacktrace
```

Expected: FAIL with missing Robolectric/Compose test dependencies, stale ViewModel commands, and an incomplete recording player.

- [ ] **Step 2: Correct test dependency scopes**

In `wear/build.gradle`, keep `ui-test-manifest` as `debugImplementation` and add:

```groovy
testImplementation libs.junit
testImplementation libs.robolectric
testImplementation libs.androidx.test.ext.junit
testImplementation libs.androidx.compose.ui.test.junit4
testImplementation libs.kotlinx.coroutines.test
debugImplementation libs.androidx.compose.ui.test.manifest
```

- [ ] **Step 3: Replace the recording player with the real production player**

Use `ApplicationProvider.getApplicationContext()` to construct `RealEpisodePlayer`. Build real `PlayerEpisode` values from production `PodcastInfo` and `EpisodeInfo`, enqueue two items, construct `PlayerViewModel`, and assert speed, next, and previous behavior through `RealEpisodePlayer.playerState`. Do not define a class implementing `EpisodePlayer` in test code.

- [ ] **Step 4: Implement missing production transport commands**

Add to `PlayerViewModel`:

```kotlin
fun onNext() = episodePlayer.next()

fun onPrevious() = episodePlayer.previous()
```

- [ ] **Step 5: Exercise the active Wear content**

Extract `MaveWearContent(uiState: MaveWearUiState, onToggleConnection: () -> Unit)` from the active `MaveWearApp`. Keep `MaveWearApp` responsible for collecting the real `MainViewModel` flows and invoking `GeminiLiveManager`. Replace the stale route test with a Compose test that renders `MaveWearContent(MaveWearUiState(isConnected = false, transcript = ""), onToggleConnection = { toggleCount += 1 })`, asserts `Tap to Speak` and `Mic`, performs the click, and asserts one event. Add a connected-state assertion for `Listening...` and `Stop`. This tests the same production composable rendered by the real app and does not introduce a replacement service.

- [ ] **Step 6: Run Wear tests and compilation**

Run:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :wear:testDebugUnitTest :wear:compileDebugKotlin --no-daemon --console=plain --stacktrace
```

Expected: PASS with executed tests and no test compilation failure.

- [ ] **Step 7: Commit the task**

```bash
git add wear/build.gradle wear/src/main/java/com/example/jetcaster/MaveWearApp.kt wear/src/main/java/com/example/jetcaster/ui/player/PlayerViewModel.kt wear/src/test
git commit -m "test: restore Wear production behavior coverage"
```

### Task 4: Decouple TV from Meta and add production navigation tests

**Files:**

- Modify: `tv/build.gradle.kts`
- Modify: `tv/src/main/AndroidManifest.xml`
- Modify: `tv/src/main/java/com/example/jetcaster/tv/ui/JetcasterAppState.kt`
- Modify: `tv/src/main/java/com/example/jetcaster/tv/ui/NavigationState.kt`
- Modify: `tv/src/main/java/com/example/jetcaster/tv/ui/Navigator.kt`
- Create: `tv/src/test/java/com/example/jetcaster/tv/ui/NavigatorTest.kt`

**Interfaces:**

- Consumes: existing serializable `NavKey` types, `NavigationState`, and `Navigator`
- Produces: verified `Navigator.navigate(route)` and `Navigator.goBack(): Boolean`

- [ ] **Step 1: Record the current TV verification gap**

Run:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :tv:testDebugUnitTest --no-daemon --console=plain
```

Expected: task reports `NO-SOURCE`.

- [ ] **Step 2: Write typed back-stack behavior tests**

Use a Robolectric Compose test to call the real `rememberNavigationState(Discover, TOP_LEVEL_ROUTES)`, capture a real `Navigator`, navigate to `PodcastDetail("podcast-1")`, assert the active stack's last route, call `goBack()`, and assert the stack returns to `Discover`. Add a second test proving `goBack()` returns false and retains `Discover` at the root.

- [ ] **Step 3: Run the focused test and verify failure**

Run:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :tv:testDebugUnitTest --tests com.example.jetcaster.tv.ui.NavigatorTest --no-daemon --console=plain
```

Expected: FAIL because the TV module lacks its Compose/Robolectric test dependencies and `Navigator.goBack()` does not return whether it changed navigation state.

- [ ] **Step 4: Make the existing typed navigation transition observable**

Keep the existing serializable `Discover`, `Library`, `Search`, `Profile`, `Settings`, `Player`, `PodcastDetail`, and `EpisodeDetail` keys. Add nonblank `require` checks to both detail route constructors. Change `Navigator.goBack()` to return `true` when it pops or changes the top-level route and `false` when already at the start root. Keep `JetcasterAppState.backToHome()` deterministic by navigating to `Discover` only when needed.

- [ ] **Step 5: Remove Meta build coupling**

Delete the DAT credential loader, DAT manifest placeholders, and `implementation(libs.mwdat.core)` from `tv/build.gradle.kts`. Remove camera, microphone, Bluetooth, Meta service, Meta metadata, and DAT foreground-service declarations from the TV manifest. Preserve Internet and media playback declarations required by the active product.

- [ ] **Step 6: Add TV test dependencies**

Add JUnit, Robolectric, AndroidX test JUnit, Compose UI test JUnit4, and the Compose UI test manifest from the existing version catalog. Keep test libraries test-scoped and the manifest debug-scoped.

- [ ] **Step 7: Run the TV gates without Meta environment variables**

Run:

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :tv:testDebugUnitTest :tv:compileDebugKotlin :tv:assembleDebug --no-daemon --console=plain
```

Expected: PASS without `MWDAT_APPLICATION_ID`, `MWDAT_CLIENT_TOKEN`, or a Meta package token.

- [ ] **Step 8: Commit the task**

```bash
git add tv/build.gradle.kts tv/src/main/AndroidManifest.xml tv/src/main/java/com/example/jetcaster/tv/ui/JetcasterAppState.kt tv/src/main/java/com/example/jetcaster/tv/ui/NavigationState.kt tv/src/main/java/com/example/jetcaster/tv/ui/Navigator.kt tv/src/test
git commit -m "build: decouple TV from optional Meta capability"
```

### Task 5: Encode and validate backend authority

**Files:**

- Create: `docs/architecture/backend-authority-registry.yaml`
- Create: `scripts/authority-registry.mjs`
- Create: `scripts/authority-registry.test.mjs`
- Modify: `package.json`
- Modify: `.github/workflows/production.yml`

**Interfaces:**

- Produces: `parseAuthorityRegistry(source: string): AuthorityRegistry`
- Produces: `validateAuthorityRegistry(registry: AuthorityRegistry): readonly string[]`
- Produces command: `npm run verify:authority`

- [ ] **Step 1: Write authority invariant tests**

Use Node's test runner and the real registry file. Assert that its capability IDs are unique, every capability has exactly one current writer, and every caller path exists. Add direct invalid-document cases proving validation rejects multiple writers, `cutover: complete` without verified traffic/parity/integrity/rollback, and `retirement: complete` while a caller remains.

- [ ] **Step 2: Run tests and verify failure**

Run:

```bash
node --test scripts/authority-registry.test.mjs
```

Expected: FAIL because the registry and validator do not exist.

- [ ] **Step 3: Implement the registry parser and validator**

Use the installed `yaml` package. Parse a schema-versioned document and validate every field without coercion. Return all invariant violations in deterministic capability-ID order. The command-line entry prints each violation and exits nonzero; it prints the validated capability count on success.

- [ ] **Step 4: Populate current authority from repository evidence**

Create entries for authentication, profile/preferences, catalog, library, music generation, narrative generation, live interaction, jams, concerts, billing, playback synchronization, account deletion, media storage, and realtime state. Record concrete caller paths and schemas. Set traffic/parity/integrity/rollback states to `unverified` when external evidence is absent. Keep cutover and retirement states `not_started`.

- [ ] **Step 5: Enrich with deployed read-only evidence**

Use Google Cloud/Firebase and Supabase read-only deployment inventories and request metrics for project `musically-studio`. Store redacted metric query identifiers, observation windows, caller services, and request counts. Do not change deployed configuration or traffic.

- [ ] **Step 6: Add local and CI gates**

Add:

```json
"verify:authority": "node scripts/authority-registry.mjs docs/architecture/backend-authority-registry.yaml"
```

Invoke `npm run verify:authority` and `npm run test:tooling` from CI.

- [ ] **Step 7: Run all foundation gates**

Run:

```bash
npm run typecheck
npm run typecheck:supabase
npm run test:tooling
npm run verify:authority
npm run test:web -- --run
npm run test:functions -- --run
npm run build
buf lint
```

Then run the pinned Go commands and Android, TV, and Wear test and compile tasks from the LoopScript. Expected: every available foundation gate PASS with full output retained.

- [ ] **Step 8: Assemble the foundation merge-readiness pack**

Create `docs/merge-readiness/2026-09-01-foundation-verification-authority.md` containing command, exit status, timestamp, relevant commit, BriefingScript revision, LoopScript revision, contract version, tool version, and evidence file for each gate. Include external-evidence states exactly as validated; do not claim uncollected deployment metrics.

- [ ] **Step 9: Commit the task**

```bash
git add docs/architecture/backend-authority-registry.yaml docs/merge-readiness/2026-09-01-foundation-verification-authority.md scripts/authority-registry.mjs scripts/authority-registry.test.mjs package.json .github/workflows/production.yml
git commit -m "docs: enforce backend authority evidence"
```

## Plan self-review result

- Spec coverage: all eight foundation deliverables map to Tasks 1 through 5.
- Placeholder scan: every production and test step identifies concrete behavior, commands, files, and expected results.
- Type consistency: tool and authority interfaces are defined once and reused with the same names.
- Scope: no identity migration, provider cutover, deployment mutation, or Meta feature implementation occurs in this plan.
