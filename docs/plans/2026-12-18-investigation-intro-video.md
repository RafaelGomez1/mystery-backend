# Investigation intro video

## Goal

Every new catalogue case has a cinematic intro (an mp4). When the lead presses a button, the Display plays it. When it ends
(or the lead skips it), stage 1 unlocks by itself and the game goes on.

Decisions taken while grilling:

- **Model:** the intro is a separate `intro` member of the case (an `id: StageId` and a `title`), **outside `stages`**. Real
  stages keep their numbers `1..n`, `totalStages` excludes the intro, and the culprit-on-last rule is untouched. A new
  investigation starts with the intro as its current stage.
- **Mandatory for new cases:** `create` requires the `intro` object; `publish` fails until the video is in storage.
  Existing cases, copies and investigations are **out of scope**: the user migrates them. Code assumes every case has an intro.
- **Document:** new `DocumentKind.Intro` (value `intro`, no target id, like `Cover`), mp4 only (checked by the `ftyp` box in the
  first bytes, never by the client's content type), at most 100 MB. Stored and deleted through the existing admin-only
  `POST`/`DELETE /v1/api/catalogue/cases/{catalogueCaseId}/documents`. Shared by every purchased copy.
- **Start:** `POST /v1/api/investigations/{id}/intro/start`, Bearer token of the lead (owner) with the new scope
  `investigations:start-intro`. Idempotent. Phase `NOT_STARTED` -> `STARTED`; records `investigation.introStarted`
  (`Audience.Everyone`, empty payload). It does not check that a Display is registered.
- **Read:** `GET /v1/api/investigations/{id}/intro`, Display seat only: `{ phase: NOT_STARTED | STARTED | FINISHED, url? }`.
  `url` (signed, 4 h) only while `STARTED`; afterwards `200` with `FINISHED` and no url (no replay).
- **Finish:** `POST /v1/api/investigations/{id}/intro/finish`, a seat route for the Display and lead seats (the seat chain
  accepts POST on this one route). Allowed from `NOT_STARTED` (a skip) or `STARTED`. Unlocks stage 1: records the existing
  `stage.unlocked` and fires the phone events triggered by stage 1, in one transaction, like `unlockNextStage`. There is no
  `introFinished` event: clients move on with `stage.unlocked`. Idempotent: once past the intro it answers `204`, records nothing.
- **Guards while the intro is current:** the normal `.../stages/{stageId}/unlock` -> `409 INTRO_NOT_FINISHED` (new). Reveal hint
  (`HINT_NOT_FOUND` / `STAGE_NOT_CURRENT`), reveal solution (no-op) and accusations (`StageNotFinal`) keep today's behavior.
- **`GET /investigations/{id}`:** while the intro is current, `stage` is a distinct `INTRO` variant
  (`id`, `title`, `phase`), with no challenge, hints or url.
- The intro carries only a `title` (no synopsis or transcript).

Out of scope: the frontend, replay, playback position, extra context text on the intro, migration of existing cases, copies
and investigations, a Display check on start.

## Model

- Contexts: `cases` (modules `catalogue`, `cases`, `document`) and `investigation` (`investigation`, `events`, `members`).
- New terms (ubiquitous language): **Intro** (the opening cinematic of a case), **IntroPhase** (`NotStarted`, `Started(at)`,
  `Finished(at)`, a sealed interface), **IntroUrl** (signed url of the video).
- `Investigation` (aggregate, immutable): `Progress` gains `intro: IntroPhase`. New behaviors, each returning a copy:
  `startIntro(at)` (`requireOngoing`, no-op when `Started` or `Finished`), `finishIntro(outline, at)` (moves `currentStage` to
  the first real stage and loads its hints; no-op when already `Finished`); `unlockStage` throws `IntroNotFinished` while the
  intro is current. `disclose` / the finder returns a sealed disclosed stage with an `Intro` variant.
- `CaseOutline` gains `intro: IntroOutline(id, title)`; `Investigation.start` takes the intro as first stage.
- `Case` and `CatalogueCase` gain `intro: Intro`; `CatalogueCase.introDocument()` returns `DocumentReference.Intro(caseReference)`.
  Create rejects an intro whose id duplicates a stage id (`DuplicateStageId`).
- Events: `IntroStarted` notice, `EventType.IntroStarted = "investigation.introStarted"`, `Audience.Everyone`, not terminal.
- Exceptions (sealed per model): `InvestigationException.IntroNotFinished` (409); `CatalogueCaseException.IntroVideoNotStored`
  (409, on publish) and no new create code: a missing or blank `intro` is `400 INVALID_CASE_CONTENT`, an intro id equal to a stage id is
  `422 DUPLICATE_STAGE_ID` (existing); the new publish code is `INTRO_VIDEO_NOT_STORED`;
  `DocumentException.InvalidDocument` is reused for a non-mp4 upload.

## Layers touched

Contract first, `src/main/resources/static/openapi.yaml`:

- Catalogue `create` request: required `intro { id, title }`; the catalogue case detail response exposes it if stages are exposed.
- `DocumentKind` enum / `kind` parameter: add `intro` (no `targetId`); size text: images 10 MB, phone 25 MB, intro 100 MB.
- Three new operations with their tags in `x-tagGroups`: `startIntro` (`x-required-scopes: investigations:start-intro`),
  `findIntro` (`x-seat-roles: [DISPLAY]`), `finishIntro` (`x-seat-roles: [DISPLAY, LEAD]`).
- `findInvestigation` response: `stage` becomes a `oneOf` with the `INTRO` variant; `InvestigationErrorCode` gets
  `INTRO_NOT_FINISHED`; the catalogue error codes get the publish error.
- Event `type` descriptions list `investigation.introStarted`.

Domain (all pure Kotlin):

- `cases/document/domain/DocumentKind.kt`: `Intro`, `VIDEO_MAX_BYTES = 100 MiB`, `createOrElse` branch.
- `shared/casecontent/DocumentReference.kt`: `Intro(caseReference)`; new `shared/casecontent/Intro.kt`.
- `cases/catalogue/domain/CatalogueCase.kt` (+ `exception/CatalogueCaseException.kt`), `cases/cases/domain/Case.kt`.
- `cases/cases/domain/DocumentClient.kt`: new `exists(reference): Boolean` (used by publish).
- `investigation/investigation/domain/`: `IntroPhase.kt`, `IntroUrl.kt`, `Progress.kt`, `Investigation.kt`, `CaseOutline.kt`,
  `DisclosedStage.kt`, `exception/InvestigationException.kt`, and the new port `IntroDocument` (`urlOf(caseId, ownerId): IntroUrl?`).
- `investigation/events/domain/`: `IntroStarted.kt`, `EventType.kt`.

Application (one package per use case, command/query + handler + use case):

- `cases/document/application/DocumentTarget.kt` (`ForIntro`) and `DocumentStorer` (mp4 check on the content bytes: a
  `Document` or `DocumentKind` function `requireFormat`, called from the storer).
- `cases/catalogue/application/create/*` (parse `intro`), `.../publish/CatalogueCasePublisher.kt` (takes `DocumentClient`,
  throws `IntroVideoNotStored`), `cases/cases/application/purchase/CasePurchaser.kt` (copies the intro),
  `cases/cases/application/outline/*` (`FindCaseOutlineQuery.Intro`, outline view with the intro).
- `investigation/investigation/application/startintro/` (`StartIntroCommand`, handler, `IntroStarter`: saves, records
  `RecordIntroStarted` in one transaction, metric), `.../finishintro/` (`FinishIntroCommand`, handler, `IntroFinisher`:
  `finishIntro`, saves, records `stage.unlocked`, fires stage 1 phone events like `NextStageUnlocker`), `.../findintro/`
  (`FindIntroQuery`, handler, `IntroFinder`: phase plus url while `STARTED`), `.../create/InvestigationCreator.kt`,
  `.../find/InvestigationFinder.kt` (intro branch: no `stageContent` lookup), `.../unlocknextstage/NextStageUnlocker.kt`.
- `investigation/events/application/record/`: `RecordIntroStarted` command and its mapping in the handler.

Adapters:

- `cases/cases/infrastructure/client/S3DocumentClient.kt`: `exists` (HEAD), the intro key and `video/mp4` content type
  (check how the cover key is built; do not break the `<caseReference>/<kind>/...` layout).
- `cases/*/infrastructure/database/Jpa*`: intro fields in `JpaCatalogueCase` and `JpaCase`; `JpaInvestigation`: intro phase.
  New non-null fields: old documents do not read (out of scope, see risks).
- `cases/document/infrastructure/config/DocumentMultipartLimits.kt`: raise the part and disk limits to 100 MB for `intro`.
- `cases/catalogue/infrastructure/rest/create/*`, `.../publish/*` mappers, `CatalogueCaseExceptionHandler`.
- `investigation/investigation/infrastructure/`: `rest/startintro/`, `rest/findintro/`, `rest/finishintro/` (controller + mapper
  each), `InvestigationExceptionHandler`, `caserules/CasesCaseRules.kt` (outline with intro) and a new
  `caserules/CasesIntroDocument.kt` (like `CasesPhoneAudio`), `rest/find/FindInvestigationApiMapper.kt` and its response mixins
  (the `INTRO` variant).
- `investigation/events/infrastructure/`: `EventContent`/payload codec and `InvestigationEventResponseMapper` (new payload type).
- Security: `shared/security/ScopeRules.kt` (+ `OpenApiScopesTest`), `investigation/members/infrastructure/security/SeatRoutes.kt`
  (`SeatRoute` gets an HTTP method, default `GET`; `findIntro` is `GET` for `DISPLAY`, `finishIntro` is `POST` for `DISPLAY`,
  `LEAD`) and `MembersSecurityConfiguration.kt` (matchers use the route's method instead of fixed GET/HEAD).
- Config: `InvestigationDependencies`, `CaseDependencies`, `CatalogueDependencies`, `DocumentDependencies` (new handlers and
  the port adapter). `InvestigationObservability` and `RecordedMetrics`: `recordIntroStarted` and `recordIntroFinished`, each
  with its caller.
- `src/main/resources/requests/*.http`: the three new calls; update the create-case example with `intro`.
- `CLAUDE.md`: the seat-route list and the scope count (twenty-two -> twenty-three), the document kinds and their limits.

## Ports and Fakes

- `DocumentClient.exists` -> `FakeDocumentClient` (`src/test/.../cases/cases/fakes`), and its `FakeDocumentClientTest`.
- New `IntroDocument` port -> `FakeIntroDocument` (`src/test/.../investigation/investigation/fakes`).
- `CaseRules.outline` returns the intro -> `FakeCaseRules`.
- Mothers: `IntroMother` (shared casecontent), `IntroPhaseMother`, `IntroUrlMother`; update `CaseMother`,
  `CatalogueCaseMother`, `InvestigationMother`, `CaseOutlineMother`, `DocumentKindMother`, `DocumentReferenceMother`.

## Tests (the order `/implement-feature` writes them)

Application behavior tests (`src/test`, fakes only):

- Document: store an `intro` video (mp4 accepted, a non-mp4 file -> `InvalidDocument`, over 100 MB -> `DocumentTooLarge`, a
  `targetId` with `intro` -> `InvalidDocumentTarget`, unknown or deleted case -> `CatalogueCaseNotFound`); delete an intro.
- Catalogue: create without `intro` fails, with an intro id equal to a stage id fails; publish without the video ->
  `IntroVideoNotStored`, publish with it works; purchase copies the intro into the case.
- Investigation: a new investigation starts at the intro with `NOT_STARTED`; `startIntro` records `introStarted` once (second
  call: no new event); only the owner can start; finish from `STARTED` and from `NOT_STARTED` unlocks stage 1, records
  `stage.unlocked` and the stage 1 phone events; finish twice records once; finish after stage 2 is a no-op; normal unlock while
  on the intro -> `IntroNotFinished`; reveal hint / reveal solution / accuse behave as decided; abandoned or finished
  investigation -> existing errors; `findIntro`: url only while `STARTED`, `FINISHED` without url; the investigation state shows
  the `INTRO` variant, then stage 1 with `totalStages` excluding the intro.
- Events: `introStarted` is visible to every role and is not terminal.

Controller tests (`src/integrationTest`, WebFlux slice, handler as `@MockitoBean`; strict happy-path payloads):

- `startIntro`: `204`; `401`, `403` (no scope), `404` investigation not found, `409` already canceled or finished.
- `findIntro`: payloads `STARTED` (with url), `NOT_STARTED` and `FINISHED` (no url); `401`, `403` for lead and detective seats.
- `finishIntro`: `204`; `401` (no cookie, wrong investigation or role), `403` detective seat, `404`, `409`.
- `unlockNextStage`: `409 INTRO_NOT_FINISHED`. `findInvestigation`: the `INTRO` variant payload.
- Catalogue create (`intro` required, `400` when missing or duplicated) and publish (`409 IntroVideoNotStored`); documents:
  `kind=intro` accepted, `INVALID_DOCUMENT` for a non-mp4. Security tests: `SeatRoutes` rows for the two new routes, and the
  `POST` seat route accepts a cookie while an unlisted `POST` still needs the Bearer token (`DocumentRoutesSecurityTest`
  style), `OpenApiScopesTest`.

Adapter integration tests:

- `S3DocumentClientTest` (Testcontainers): store and `exists` for the intro key, signed url, delete.
- `MongoCatalogueCaseRepositoryTest`, `MongoCaseRepositoryTest`, `MongoInvestigationRepositoryTest`: the intro and its phase
  round-trip through the port; a stored-shape read for the investigation.
- `CasesIntroDocument` / `CasesCaseRules`: against the real handlers if that is how the sibling adapters are tested.

E2E (`src/e2eTest`, happy path, JSON in resources): create a catalogue case with an `intro`, store the mp4, publish, purchase,
create an investigation, register the display, start the intro (lead token), read it as the Display, finish it as the Display,
and see `stage.unlocked` and stage 1 in `GET /investigations/{id}`.

## Risks

- **Breaking contract and storage change:** `create` requires `intro` and cases, copies and investigations gain non-null
  fields. Documents stored before this change do not restore (`Case.restore`, `JpaInvestigation`) until the user migrates them.
  The plan assumes that migration happens outside it.
- **Memory:** `Document` holds a `ByteArray` and `PartContent` joins the whole part into a buffer before copying it, so a
  100 MB upload peaks at about 200 MB of heap (the JVM runs with `-XX:MaxRAMPercentage=75`). Size the container for it.
  The endpoint is admin-only and rare; streaming the part to storage would be a larger, separate change.
- **Cookie-authenticated POST:** `finishIntro` is the first seat route that changes state. The cookie is `SameSite=Lax`, so
  cross-site POSTs do not carry it, but check the CSRF and CORS (`credentials`) configuration and add a test that proves it.
- **Seat chain change:** the matchers are no longer fixed to `GET`/`HEAD`. Keep every existing route `GET`/`HEAD`-only.
- **Signed url:** valid 4 h (`DO_SPACES_URL_VALIDITY`); it is not stored, never logged and never put in an SSE payload. Do not
  record it in metrics or exception messages.
- **Stuck game:** if the Display never calls `finish` the game stays on the intro until the lead skips. Accepted.
- **Removed video:** if an admin deletes the video while an intro is `STARTED`, `GET .../intro` answers `STARTED` with no url
  and the lead skips with `finish` (decided: no automatic phase change). `IntroDocument.urlOf` must return `null`, not fail.
- **Client contract:** clients that read `stage` in `GET /investigations/{id}` must handle the new `INTRO` variant.
- **Order of publish check:** `publish` now does I/O (`exists`) before saving; a storage failure must bubble up and leave the
  case unpublished.

## Acceptance criteria

- [ ] `openapi.yaml` defines `intro` on create, `kind=intro`, the three operations, the `INTRO` stage variant and the new error codes, before any code.
- [ ] An mp4 is stored as the intro of a catalogue case; a non-mp4 or a file over 100 MB is rejected with the documented codes.
- [ ] A case cannot be created without an intro, nor published before its video is stored.
- [ ] A new investigation starts on the intro with phase `NOT_STARTED`; `GET /investigations/{id}` shows the `INTRO` stage.
- [ ] `start` (lead token with `investigations:start-intro`) moves it to `STARTED` and every seat receives `investigation.introStarted`; a second call records nothing.
- [ ] Only the Display seat can `GET .../intro`; it gets a signed url only while `STARTED`.
- [ ] `finish` by the Display or the lead (also from `NOT_STARTED`) unlocks stage 1, records `stage.unlocked`, fires stage 1 phone events, and is idempotent; a detective gets `403`.
- [ ] The normal unlock on the intro answers `409 INTRO_NOT_FINISHED`.
- [ ] `totalStages` and stage numbering exclude the intro.
- [ ] No domain or application class imports a framework; no mocking library outside controller tests; no code only tests call.
- [ ] `CLAUDE.md` and the `.http` requests are updated.

Commands that prove them:

```bash
./gradlew test
./gradlew integrationTest   # Docker, for the adapter tests
./gradlew e2eTest           # Docker
```

and `/verify full`, then the `architecture-reviewer` agent through `/implement-feature`.

## Decisions settled after grilling

- **Video cap:** 100 MB (images stay 10 MB, phone recordings 25 MB), kept as an in-memory `ByteArray`.
- **Intro id:** supplied by the client in `intro.id`, validated as a `StageId`; a clash with a stage id is `422 DUPLICATE_STAGE_ID`.
- **Errors:** missing or blank `intro` on create is `400 INVALID_CASE_CONTENT`; publish without the video is
  `409 INTRO_VIDEO_NOT_STORED` (new code); no other new create codes.

## Open questions

- **Existing data:** when you migrate it, `Progress.intro` for running investigations can be stored as `Finished` so they
  never see the intro; this plan does not implement that.

## Work breakdown (parallel tasks)

The plan above is the whole feature. It is cut into 11 tasks so that several can run at once, each in its own worktree and
branch, merged into **one integration branch** (`feature/intro-video`) and opened as one PR. The rules that make the split
safe:

- Two tasks never write the same file at the same time. The few shared files are listed under "Shared files" below.
- Each task owns its own `openapi.yaml` hunk and updates it **first** (contract first), so a task compiles on its own branch
  with the generated interfaces of its own operations only.
- A task that depends on another merges that branch into its own before starting; it never re-implements it.
- The rule "no code only tests call" is judged on the integration branch at the end, not per task: a public function may have
  its production caller in a sibling task (the callers are named in each task).
- The application does not start (Spring context) until E is merged, because the handlers need the `IntroDocument` adapter;
  the unit, controller-slice and adapter tests of every task still pass on its own branch.
- Each task finishes with `/verify` on its scope, and tests first, as `/implement-feature` does.

### Dependency graph

```
T0 ──┬─> A
     └─> B1 ──> B2 ──┐
C1 ──> C2 ──┬─> D-start │
            ├─> D-find  ├──> E ──> F
            ├─> D-finish│
            └─> D-state ┘   (D-* also feed F)
```

Start now, in parallel: **T0** and **C1**. After T0: **A** and **B1**. After C2: the four **D** tasks, all at once.
**E** needs B2 and C2. **F** needs everything. At most six tasks run at the same time (A, B1/B2, and the four D's).

### T0 - Document port and reference for the intro (small, blocks A and B1)

- Scope: `DocumentReference.Intro(caseReference)` and `CatalogueCase.introDocument()`; `DocumentClient.exists(reference)`; the
  S3 key and `video/mp4` content type of the intro.
- Files: `shared/casecontent/DocumentReference.kt`, `cases/catalogue/domain/CatalogueCase.kt` (one function),
  `cases/cases/domain/DocumentClient.kt`, `cases/cases/infrastructure/client/S3DocumentClient.kt`, `FakeDocumentClient`
  (+ `FakeDocumentClientTest`), `DocumentReferenceMother`, `S3DocumentClientTest`.
- Tests: Fake `exists` before and after `store` and after `delete`; S3 (Testcontainers): store, `exists`, signed url, delete for
  the intro key.
- Production callers (sibling tasks): `exists` by B1 (publish); `introDocument()` by A (`DocumentTarget.ForIntro`).
- Done when: `./gradlew test` and the S3 integration test pass.

### A - Intro document kind and upload (needs T0)

- Scope: `DocumentKind.Intro` (`intro`, `VIDEO_MAX_BYTES`), `DocumentTarget.ForIntro` (no target id), the mp4 check
  (`ftyp` box) in `DocumentStorer`, the raised multipart limits, the `kind` text in `openapi.yaml`.
- Files: `cases/document/**`, `DocumentMultipartLimits`, `DocumentKindMother`, the documents hunk of `openapi.yaml`.
- Tests: `StoreDocumentTest` / `DeleteDocumentTest` (mp4 accepted, non-mp4 -> `InvalidDocument`, over 100 MB ->
  `DocumentTooLarge`, `targetId` with `intro` -> `InvalidDocumentTarget`, unknown case -> `CatalogueCaseNotFound`, delete);
  `StoreDocumentControllerTest` / `DeleteDocumentControllerTest` / `DocumentExceptionHandlerTest` with `kind=intro`.
- Settled: the cap is 100 MB (see "Decisions settled after grilling"); the peak heap of an upload is about twice the file.
- Done when: `./gradlew test integrationTest` pass for the document packages.

### B1 - Catalogue case with an intro (needs T0)

- Scope: `shared/casecontent/Intro.kt` (`id: StageId`, `title: StageTitle`); `CatalogueCase.intro` with its validation
  (duplicate stage id -> `DuplicateStageId`); `create` takes and requires `intro`; `publish` throws `IntroVideoNotStored` when
  `documentClient.exists` is false; persistence in `JpaCatalogueCase`.
- Files: `cases/catalogue/**`, `shared/casecontent/Intro.kt`, `IntroMother`, `CatalogueCaseMother`, the catalogue hunks of
  `openapi.yaml` (create request, detail response, publish `409`, error codes), `CatalogueCaseExceptionHandler`.
- Tests: create without intro, duplicate id, with intro; publish without and with the video (Fake `DocumentClient`); controller
  tests for create (`400`) and publish (`409`); `MongoCatalogueCaseRepositoryTest` round-trip.
- Settled: `intro.id` is supplied by the client; errors are `400 INVALID_CASE_CONTENT`, `422 DUPLICATE_STAGE_ID` and the publish
  code `409 INTRO_VIDEO_NOT_STORED`.
- Done when: `./gradlew test integrationTest` pass for `cases.catalogue`.

### B2 - Purchased case keeps the intro (needs B1)

- Scope: `Case.intro` (copied by `CasePurchaser`), `JpaCase` persistence, the case outline query and view expose the intro
  (`FindCaseOutlineQuery.Intro` returning id and title; the signed url is a separate query used by E).
- Files: `cases/cases/**`, `CaseMother`, `FakeCaseRepository`, the `cases` hunk of `openapi.yaml` if the purchased case is
  exposed.
- Tests: purchase copies the intro; outline view; `MongoCaseRepositoryTest` round-trip; purchase controller payload if it changes.
- Done when: `./gradlew test integrationTest` pass for `cases.cases`.

### C1 - Investigation domain (no dependency; start now)

- Scope: `IntroPhase` (sealed), `Progress.intro`, `Investigation.startIntro` / `finishIntro` / guard in `unlockStage`,
  `CaseOutline.intro` (`IntroOutline`) and `Investigation.start` from the intro, the disclosed `Intro` stage variant,
  `IntroNotFinished`, `IntroStarted` notice and `EventType.IntroStarted`.
- Files: `investigation/investigation/domain/**`, `investigation/events/domain/**`, `InvestigationMother`, `CaseOutlineMother`,
  `IntroPhaseMother`.
- Tests: through the public behavior of the aggregate inside application tests of C2 (no isolated class tests); C1 alone is
  checked by compiling and by the existing investigation tests staying green after the `Progress` and `CaseOutline` change.
- Done when: `./gradlew test` is green with the existing tests adapted (`CaseOutline` and `Progress` constructors).

### C2 - Investigation use cases (needs C1)

- Scope: `startintro/`, `finishintro/`, `findintro/` (command/query, handler, use case); the change in
  `InvestigationCreator` (starts on the intro), `InvestigationFinder` (intro stage without `stageContent`) and `NextStageUnlocker`
  (guard); `RecordIntroStarted` and its mapping; `IntroDocument` port; `recordIntroStarted` / `recordIntroFinished` metrics;
  the three handler beans in `InvestigationDependencies`; `FakeIntroDocument`, `FakeCaseRules` with the intro.
- **Interfaces the D tasks code against** (fix them first, in the first commit of C2):
  `StartIntroCommand(investigationId: String, ownerId: String)`, `FinishIntroCommand(investigationId: String, ownerId: String)`,
  `FindIntroQuery(investigationId: String, ownerId: String)` -> `IntroView(phase: IntroPhaseView, url: String?)`, each handler with
  `suspend fun handle(...)`; `InvestigationState.stage` as a sealed type with an `Intro(id, title, phase)` variant.
- Tests: all the "Investigation" and "Events" application behavior tests of the plan (fakes only, no Docker).
- Done when: `./gradlew test` green.

### D-start - `POST .../intro/start` (needs C2)

- Scope: `investigations:start-intro` in `ScopeRules.kt` and `x-required-scopes`; `startIntro` operation in `openapi.yaml`;
  controller and mapper in `rest/startintro/`.
- Tests: controller test (`204`, `401`, `403` no scope, `404`, `409`), `OpenApiScopesTest`.

### D-find - `GET .../intro` (needs C2)

- Scope: `findIntro` operation (`x-seat-roles: [DISPLAY]`), its row in `SEAT_ROUTES`, controller and mapper in `rest/findintro/`.
- Tests: controller test for `STARTED` (with url), `NOT_STARTED`, `FINISHED` (without url), `401`, `403` for lead and detective.

### D-finish - `POST .../intro/finish` and the seat chain (needs C2)

- Scope: `finishIntro` operation (`x-seat-roles: [DISPLAY, LEAD]`); `SeatRoute` gets an HTTP method (default `GET`),
  `MembersSecurityConfiguration` matchers use it; controller and mapper in `rest/finishintro/`; the CSRF and CORS check.
- Tests: controller test (`204`, `401` with no cookie or the wrong investigation or role, `403` detective, `404`, `409`); a
  security test that a seat `POST` works with the cookie and that every other `POST` still needs the Bearer token.
- This task owns the change of the seat security chain: no other task edits `MembersSecurityConfiguration`.

### D-state - Read model, error and persistence of the intro (needs C2)

- Scope: `INTRO` variant of `stage` in `findInvestigation` (openapi, `FindInvestigationApiMapper`, response mixins);
  `INTRO_NOT_FINISHED` (openapi code, `InvestigationExceptionHandler`); `investigation.introStarted` in the event codec,
  `InvestigationEventResponseMapper`, the stream and event type descriptions; `JpaInvestigation` stores the intro phase.
- Tests: `findInvestigation` payload for the intro stage; `409 INTRO_NOT_FINISHED` on the normal unlock; the event in the
  record/search/stream tests; `MongoInvestigationRepositoryTest` (round-trip and stored shape).

### E - Wiring the investigation to the cases (needs B2 and C2)

- Scope: `CasesCaseRules.outline` returns the intro; `CasesIntroDocument` (the `IntroDocument` adapter, like `CasesPhoneAudio`,
  returns `null` when the video is gone) and its bean; the signed url query on the cases side if B2 left it out.
- Files: `investigation/investigation/infrastructure/caserules/**`, `InvestigationDependencies` (one bean), `cases/cases/application/outline/**`
  (the url query only).
- Tests: adapter tests against the real cases handlers with the Fake `DocumentClient`; `null` when the video does not exist.

### F - Closing (needs everything)

- E2E happy path (`src/e2eTest`, JSON in resources); `src/main/resources/requests/*.http`; `CLAUDE.md` (seat routes, scope
  count, document kinds and limits); `/verify full`; the `architecture-reviewer` pass on the whole diff; the check of the
  "no code only tests call" rule across the integration branch.
- Done when: every acceptance criterion above is checked.

### Shared files (merge in this order if two tasks touch them)

| File | Tasks | Note |
| --- | --- | --- |
| `src/main/resources/static/openapi.yaml` | A, B1, B2, D-* | Each task edits its own hunk; `x-tagGroups` and the tag list are the only common lines: add one line each |
| `CatalogueCase.kt` | T0, B1 | T0 first (one function), B1 after |
| `InvestigationDependencies.kt` | C2, E | C2 adds the three handlers, E adds the adapter bean |
| `SeatRoutes.kt` | D-find, D-finish | One row each; D-finish owns the type change |
| `FakeCaseRules`, `InvestigationMother`, `CaseOutlineMother` | C1, C2 | Serial anyway |
| `CLAUDE.md` | F only | |

No open question blocks any task: the three that did (cap, intro id, create errors) are settled above.
