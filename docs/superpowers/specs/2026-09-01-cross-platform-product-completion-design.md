# Musically Studio Cross-Platform Product Completion Design

Date: 2026-09-01

Status: Approved for implementation

Companion specifications:

- `2026-09-01-cross-platform-product-completion.briefing.yaml`
- `2026-09-01-cross-platform-product-completion.loop.yaml`
- Repository rules: `../../../.instructions.md`

## Objective

Make Musically Studio a complete product across Android phone, web, Android TV, and Wear OS. A person must resolve to one durable application account and see consistent profile, entitlement, library, generated media, podcast and audiobook state, collaboration state, preferences, playback progress, and playback handoff on every signed-in platform.

The implementation includes identity and account linking, MFA, billing, deletion, music generation, podcasts, audiobooks, Mave live interaction, jams, concert discovery, synchronized playback, and complete platform experiences. Meta DAT feature development is excluded. Existing DAT code may be moved behind an optional hardware boundary when its dependencies, permissions, or lifecycle prevent another platform from functioning.

## Approved product decisions

1. The product is unified. Platform modules are implementation boundaries, not separate products or accounts.
2. A generated application UUID named `account_id` is the permanent user key. Authentication-provider subjects are links to that account and are never used as the durable cross-platform key.
3. Firebase Authentication is the target authentication authority. Existing Supabase identities are linked and migrated without discarding accounts or data.
4. Go Connect on Cloud Run is the target client-facing API boundary. One protobuf and Buf contract generates Go, Kotlin, and TypeScript clients. The same services do not receive a second OpenAPI contract.
5. Backend providers are migrated per capability. Firebase, Firebase Data Connect, Supabase PostgREST, Supabase Edge Functions, and current storage paths remain intact until deployed ownership, traffic, integrity, and rollback evidence justify retirement.
6. Creation-first describes execution order only. Every currently intended product surface receives a real end-to-end implementation.
7. A reachable no-op, fake success, swallowed failure, placeholder, or silently fabricated empty result is a release failure.

## Current-state evidence

The audit established these implementation facts:

- Web authenticates with Firebase but several library, subscription, live, and billing paths expect a Supabase session.
- Android authenticates with Supabase and sends Supabase access tokens to the current Go generation service.
- The Go API verifies only Supabase HS256 access tokens and registers only `GenerationService` handlers.
- Protobuf declarations exist for generation, interaction, realtime music, narrative generation, and media generation, but several declared RPCs have no Go handlers.
- Web navigation is local component state except for one account-deletion path. Refresh, history, and most deep links are not authoritative.
- Android has reachable empty or false-result fallbacks for home, concert, account, MFA, and repository operations.
- TV starts Jetcaster while other TV product surfaces are unreachable, and detail/navigation identity is not reliably propagated to view models.
- Wear starts a standalone Mave surface while its media application and navigation graph are unreachable. Its tests do not compile.
- Meta dependencies and permissions leak into shared and TV/Wear build paths.
- Web and backend JavaScript tests pass, the web production bundle builds, and Android, TV, and Wear Kotlin compilation succeeds. Root TypeScript checking fails, Wear tests fail to compile, TV has no tests, and the Go toolchain is absent.

These facts make an immediate provider deletion or platform-by-platform rewrite unsafe. The design uses a contract-first migration with authoritative write ownership and measurable cutovers.

## Target architecture

### Account and identity

The identity concept owns these records:

```text
Account
  id: UUID
  status: active | deletion_requested | deleting | deleted | recovery_required
  revision: uint64

IdentityLink
  id: UUID
  account_id: UUID
  issuer: firebase | supabase_legacy
  subject: string
  verified_at: timestamp
  status: active | replaced | revoked

DeviceGrant
  id: UUID
  account_id: UUID
  device_class: tv | wear
  public_key_thumbprint: string
  expires_at: timestamp
  status: awaiting_confirmation | active | revoked | expired
```

`issuer + subject` is unique. Identity links are created only after reauthentication or a signed provider assertion. Matching email text alone never merges accounts. A one-time migration endpoint accepts a valid legacy Supabase session, verifies the target Firebase user, links both subjects to one `account_id`, and records an audit event.

Web and Android use Firebase Authentication directly for sign-in and reauthentication. TV and Wear use a device-link flow: the device creates a short-lived code and key pair, the user approves the code from an authenticated phone or web session, and the backend returns a device-bound grant. Raw phone credentials are never copied to a companion device.

### Client API boundary

All authenticated product commands and queries cross generated Connect services. The Go gateway:

1. validates a Firebase ID token or device grant;
2. resolves the provider subject to `account_id`;
3. creates an immutable application principal;
4. invokes exactly one concept handler;
5. returns typed protobuf data or typed Connect error details.

The legacy Supabase bearer token is accepted only by the identity-link migration endpoint and legacy endpoints during their measured cutover. New product handlers do not expose provider selection to clients.

### Concept boundaries

Each concept is an independent state machine. It owns its schema, commands, pure underscore-prefixed queries, validation, authorization rules, and events. A concept never imports or queries another concept.

| Concept | Owned behavior | Representative state |
|---|---|---|
| Identity | account resolution, sign-in links, MFA, device grants, deletion lifecycle | accounts, identity links, authenticators, grants |
| Profile | public and private profile attributes | profiles, avatars, locale |
| Catalog | tracks, podcasts, audiobooks, episodes, concerts | media metadata, availability |
| Library | likes, bookmarks, playlists, follows, saved concerts | library entries, ordered playlist items |
| Generation | music, lyrics, full tracks, covers, video, narrative jobs | jobs, attempts, provider results |
| Interaction | Mave sessions, conversation history, tool requests | sessions, messages, tool executions |
| Jam | rooms, membership, invitations, presence, collaborative changes | rooms, roles, event log |
| Playback | queue, progress, repeat, shuffle, device handoff | playback session, ordered queue, revision |
| Billing | checkout intents, provider events, subscriptions | customer links, webhook ledger, entitlement facts |
| Preferences | content, notification, accessibility, personalization settings | versioned preference fields |

Cross-concept behavior lives in declarative synchronizations with `when`, `where`, and `then` clauses. Examples include generation completion adding a catalog item, a library-save command attaching it to an account, a verified billing event changing entitlement, and an account-deletion request starting deletion in each concept. Synchronizations exchange polymorphic UUID references and events, never direct concept imports.

### Provider authority and migration

An audited authority registry records, per capability:

- current deployed reader and writer;
- current authentication issuer;
- schema and storage location;
- observed traffic and callers;
- target concept and target provider;
- backfill checkpoint;
- parity and rollback evidence;
- cutover state.

Clients never consult this registry. Server adapters use it to reach the current authoritative store during migration. Every capability has one authoritative writer at a time. Server-side shadow reads may compare candidate data, but clients and handlers never dual-write. A cutover requires complete backfill, parity checks, an observed rollback window, and explicit evidence that no deployed caller depends on the retired path.

### Cross-platform synchronization

Every mutable account-scoped record has an account ID, monotonically increasing revision, update timestamp, and idempotency key. Mutations commit state and an outbox event atomically. Pub/Sub delivers events to synchronizations and invalidation consumers.

`SyncService.Pull` accepts an opaque cursor and returns ordered account changes plus a new cursor. Web and Android maintain a foreground stream of invalidations and pull exact revisions. TV and Wear pull on launch, resume, handoff, and bounded foreground intervals. Every mutation response contains the committed revision so optimistic UI can reconcile without guessing.

Conflict policies are concept-specific:

- entitlement, ownership, deletion, and membership are server-authoritative;
- preferences merge by independently versioned field;
- playlists and queues use ordered operations with revision preconditions;
- playback progress accepts the highest position for the same media session unless an explicit restart creates a new session;
- generated jobs and provider webhook events use immutable state-transition ledgers.

Only permissions, encrypted downloads, cache, output volume, and hardware settings remain device-local.

## Product workstreams

### 1. Identity, account safety, and commercial state

Deliver Firebase authentication on web and Android, legacy Supabase account linking, device linking for TV and Wear, MFA enrollment and challenge, verified entitlement, profile/preferences synchronization, and auditable deletion. Deletion is a durable saga with `requested`, `deleting`, `deleted`, and `recovery_required` outcomes. A client reports completion only after the terminal backend event.

### 2. Music creation and media

Deliver prompt, photo, lyrics, full-track, cover, and video generation through the single contract. `music_generation_jobs` remains the authoritative completion source during its migration. Jobs terminate only as completed, failed, cancelled, or timed out. Completed media receives durable IDs, storage records, catalog metadata, signed delivery URLs, and explicit library actions.

### 3. Podcasts and audiobooks

Deliver topic classification, outline and script generation, multi-speaker or narrator audio, durable series and episode records, subscriptions, episode queues, playback, progress, and failure recovery. Podcast and audiobook routes carry their typed request data through navigation and process death.

### 4. Mave live assistant

Deliver a Go-hosted bidirectional Connect interaction service, server-side Gemini/Lyria provider sessions, short-lived tickets, audio and text input, transcript output, conversation persistence, authorized tool execution, media generation handoff, reconnect, cancellation, and quota failures. Provider API keys never leave server infrastructure. Internal model reasoning is not requested, persisted, or rendered.

### 5. Jams and collaboration

Deliver room creation, role-based membership, invitations, join/leave, presence leases, ordered collaborative operations, reconnection, moderation boundaries, and durable resulting media or playlists. All writes are authenticated and idempotent. Presence expiry never deletes durable membership.

### 6. Concert discovery

Deliver an explicit location disclosure, permission denial handling, server-side provider search, normalized catalog records, caching, pagination, saved events, outbound-link validation, and typed provider errors. The client never marks disclosure accepted merely because the request started.

### 7. Platform completion

Web receives URL-authoritative routing, refresh-safe deep links, generated TypeScript Connect clients, one player state owner, accessible responsive screens, installable production assets, and valid hosting/API routing.

Android receives environment-derived endpoints, complete Navigation 3 entry lifecycles, adaptive Material 3 layouts, one playback authority, foreground/media lifecycle correctness, secure intent validation, and real data for every visible screen.

TV receives device sign-in, focus-safe Material 3 browsing, search, library, details, queue, playback, progress, and handoff. Entry keys are transferred to scoped view models. TV does not request camera, microphone, Bluetooth, or Meta credentials unless a shipped TV feature requires them.

Wear receives device sign-in, Wear Material 3 scaffolds, recent media, library, now playing, queue controls, progress, and handoff. The active app owns a single navigation graph and declares only required permissions. New or migrated Wear composables follow the official pinned Wear Compose samples and do not depend on Horologist composables.

Meta DAT code remains optional and uses the same identity, generation, library, and playback contracts when present. This program does not add DAT features.

## Reliability and error semantics

Every operation returns typed success or a typed category: unauthenticated, permission denied, invalid argument, conflict, quota exhausted, unavailable, deadline exceeded, provider rejected, or permanent internal failure. Repository and UI layers preserve the category and never replace it with empty product data.

Commands carry idempotency keys. Retries use bounded exponential backoff with jitter and honor server retry hints. Billing events, generation transitions, collaboration operations, deletion steps, and synchronization events have durable deduplication ledgers.

Distributed work is a saga. A terminal success means every required step committed. A recoverable partial failure remains visible in durable state and is retried or compensated. Optimistic UI is permitted only where a failed operation can be visibly and deterministically reversed.

Account deletion requires recent authentication, freezes new paid or generated work, revokes device grants, deletes or anonymizes every concept according to policy, and completes provider deletion last. A failed downstream step produces `recovery_required`, not a success response.

Billing entitlement derives from verified Stripe or Play provider events. Clients cannot assert their own plan. Live assistant tickets are short-lived, audience-bound, account-bound, and rate-limited.

## Security boundaries

- Secrets remain in Google Secret Manager or platform secret facilities and are never placed in client bundles, build constants, logs, or responses.
- Every query and command authorizes `account_id` ownership at the concept boundary.
- User endpoints never substitute an unrestricted administrative client for an RLS-scoped flow without an equivalent explicit authorization boundary.
- Redirects, media URLs, deep links, intents, file names, prompts, and collaboration payloads are validated at entry.
- Logs contain correlation IDs, concept operation names, typed result categories, and redacted identifiers. They exclude tokens, prompts marked private, audio, images, and payment data.
- App Check, replay protection, webhook signatures, nonce validation, and device-grant proof-of-possession are enforced where applicable.

## Verification design

Every workstream starts with a failing behavior, contract, authorization, or property test. Pure functions use direct input generation. Provider integration tests use real local service processes and controlled staging tenants; simulated provider success is not completion evidence.

The continuous verification matrix includes:

| Layer | Required evidence |
|---|---|
| Contract | Buf lint, breaking check, generated Go/Kotlin/TypeScript clients, consumer compilation |
| Go | full tests, race detector, vet, static analysis, service integration |
| Firebase | TypeScript check, lint, function tests, emulator integration, staging smoke tests |
| Supabase | local reset, database lint, advisors, Edge Function tests, RLS ownership tests |
| Web | strict scoped TypeScript, lint, unit/property tests, production build, browser end-to-end journeys, accessibility, performance |
| Android | host/unit tests, instrumentation, lint, debug/release compilation, connected-device journeys |
| TV | unit/instrumentation tests, focus/navigation journeys, playback and handoff on Android TV hardware |
| Wear | unit/instrumentation tests, Wear Material/navigation journeys, playback and handoff on Wear OS hardware |
| Security | secret scan, dependency scan, static analysis, token and authorization abuse tests |
| Performance | browser traces, Android/TV/Wear Perfetto and simpleperf evidence, startup, playback, streaming, CPU, cache, memory, and network budgets |

A workstream is merge-ready only when its merge-readiness pack links functional logs, all relevant test output, zero-warning hygiene reports, physical execution evidence where required, contract versions, BriefingScript version, LoopScript version, and the active repository instructions.

## Delivery sequence

The implementation follows dependency order:

1. Repair verification infrastructure and capture deployed authority evidence.
2. Extend the single protobuf contract and generated clients for identity, synchronization, catalog, library, playback, billing, jams, and concerts.
3. Implement canonical accounts, identity linking, Firebase verification, MFA, device grants, and account synchronization.
4. Complete generation and media handlers, then migrate Android and web creation paths.
5. Complete catalog, library, playback, progress, and handoff.
6. Complete billing, profiles, preferences, and deletion.
7. Complete podcasts and audiobooks.
8. Complete Mave interaction and realtime music.
9. Complete jams and concert discovery.
10. Complete web, Android, TV, and Wear experiences against the same contracts.
11. Remove obsolete paths only after authority, traffic, rollback, and parity evidence passes.
12. Run the global completion audit and assemble the final merge-readiness pack.

Each numbered workstream receives a focused child specification and implementation plan before its production changes. A child may land independently only when it preserves the unified target and passes its evidence gates.

## Definition of done

The program is complete only when all of these statements are proven:

1. The same person resolves to the same `account_id` on web, Android, TV, and Wear.
2. Profile, subscription, preferences, library, generated media, podcasts, audiobooks, jams, saved concerts, queue, and playback progress remain consistent across platforms.
3. Every intended surface has a real end-to-end backend path and recoverable UI behavior.
4. No visible action is a no-op, placeholder, false success, or unexplained empty result.
5. Every client uses generated contracts for the same service boundary and no duplicate OpenAPI contract exists for those services.
6. Provider authority and retirement decisions are supported by deployed traffic, parity, integrity, and rollback evidence.
7. Account isolation, MFA, billing, deletion, device linking, and secret handling pass their security tests.
8. Web, Android, TV, and Wear pass their complete test, lint, build, runtime, accessibility, and physical performance gates.
9. Every workstream and the aggregate product have a traceable merge-readiness pack.
10. Meta DAT feature work remains excluded, while its optional code cannot block or over-permission other platforms.

## Approval record

The user approved the product contract, unified identity, component boundaries, complete platform scope, reliability model, verification model, and staged workstreams in conversation on 2026-09-01. After these documents were created, the user explicitly directed implementation to begin without another approval pause. This approval applies to this design, BriefingScript revision 1, and LoopScript revision 1.
