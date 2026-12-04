# Foundation Verification and Authority Design

Date: 2026-09-01

Status: Approved through the cross-platform completion program

Parent design: `2026-09-01-cross-platform-product-completion-design.md`

## Goal

Create an executable verification baseline and a machine-checked backend authority registry before identity or product data migrations begin. This workstream makes failures attributable to the correct runtime, gives TV and Wear real test gates, makes Go and Deno verification reproducible, and prevents an unverified provider cutover.

## Boundaries

This workstream may change build, test, continuous-integration, and developer-tooling files. It may make the smallest production corrections required for those gates to compile and exercise real behavior. It does not migrate user identity, move data, change an authoritative writer, deploy a provider, or retire an endpoint.

## Deliverables

1. Independent strict TypeScript checks for the web client and Firebase Functions.
2. A deterministic Deno function checker that checks every Supabase Edge Function entry point.
3. Local Go 1.25.0 and Deno 2.9.5 toolchains with recorded versions and executable repository commands.
4. Wear tests that compile and exercise real production behavior without a test double.
5. A non-empty TV test suite that exercises typed production navigation behavior.
6. TV build and manifest independence from Meta DAT credentials and permissions.
7. A versioned backend authority registry with a validator that blocks unproven cutover or retirement states.
8. CI gates for the same local checks.

## TypeScript project model

The root web project includes `index.ts`, `src/web`, Vite configuration, Vitest configuration, and Vitest setup. It excludes Firebase Functions, Supabase Edge Functions, generated build directories, and unrelated documentation applications. The `@` alias resolves consistently to the repository root until legacy custom-element imports are migrated.

Firebase Functions continues to use `functions/tsconfig.json`. Supabase functions use Deno and their nearest `deno.json`; they are never loaded into a Node TypeScript program.

## Platform test model

Wear tooling follows the pinned Wear Compose 1.6.2 sample sources extracted under `/tmp/wear-compose-samples/1.6.2`. Test dependencies are test-scoped. Production ViewModels are tested with the real player implementation or pure production state functions, never a recording fake.

TV receives pure typed navigation state that is used by the production app and directly tested. A test that merely asserts constants or copies production logic does not satisfy this requirement.

The TV module does not require Meta application credentials, import DAT artifacts, register Meta services, or declare camera, microphone, Bluetooth, or DAT foreground-service permissions. This is a build boundary only; it does not create a separate user or data system.

## Authority registry

`docs/architecture/backend-authority-registry.yaml` records every user-visible capability with these required fields:

- capability ID;
- current readers and writer;
- authentication issuer;
- data schema and storage;
- repository callers;
- deployed traffic evidence state;
- target concept and target provider;
- backfill, parity, rollback, and cutover states.

The initial registry may state `unverified` when deployed evidence has not been collected. It may not claim a provider is retired or a cutover is complete while traffic, parity, integrity, or rollback evidence is unverified. The validator enforces these invariants and rejects duplicate capability IDs or multiple authoritative writers.

## Definition of done

1. `npm run typecheck:web` and `npm run typecheck:functions` pass independently.
2. The Deno checker discovers every Edge Function `index.ts`, uses its nearest configuration, and all entries pass `deno check` under Deno 2.9.5.
3. `go test ./...`, `go test -race ./...`, `go vet ./...`, and Go build pass under Go 1.25.0.
4. Wear unit tests compile and pass without a test double.
5. TV unit tests execute production navigation behavior and pass.
6. TV compiles and packages with no Meta credentials and has no Meta-only manifest declarations.
7. The authority registry validator passes, every known capability is represented, and no cutover or retirement is asserted without evidence.
8. CI invokes these exact gates and preserves full failure output.
