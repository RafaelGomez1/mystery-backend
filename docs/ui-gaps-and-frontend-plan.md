# UI gaps and frontend plan

Output of `/plan-feature` on `docs/ui-product-definition.md`, checked against `openapi.yaml`, `SeatRoutes.kt`, `ScopeRules.kt`
and the event classes. Not yet verified: the board edit/remove error codes, the phone entries and characters code, the members
module storage code. The domain-modeler agent was not run.

## 1. Goal and scope

Bring the product definition in line with the code, list the product and technical gaps, and define how to build three views
(Display, Lead, Detective) on a new frontend.

Out of scope for now: same-device Lead and Display (post-beta follow-up), detective write operations, phone image URLs.

## 2. Decisions taken

1. **Detectives are investigators, not spectators.** Communication and actions happen in real life, off the game. The API stays
   read-only for detectives. The Lead is the group's scribe (board, hints, accusation).
2. **Display and Lead are on different devices for beta.** The one-cookie-per-investigation model stays. Same-device is a
   follow-up after beta and needs a seat model that allows more than one cookie per investigation per browser.
3. **Maximum of 12 devices per investigation, display and Lead included.** No minimum.
4. **The frontend does not exist yet.** Greenfield, separate repository.

## 3. The product definition is stale in places

| Doc says | Code says |
|---|---|
| Register paths `POST /investigations/{id}/members/display` and `/detective` | `/v1/api/investigations/members/display` and `/members/detective`. No id in the path: the code identifies the investigation and the response carries `investigationId`. |
| Gap 6: the join link must carry the investigation id | Closed. The join link only needs the code. |
| Gap 5 and section 6.1: only Display reads the board | The Lead reads it too (`SeatRoutes.kt`, `x-seat-roles: DISPLAY, LEAD`). Section 4.3 already says so, so the doc contradicts itself. |
| Header: audiences are inferred, not confirmed | Confirmed: `InvestigationEventFeed` filters with `isVisibleTo(role)`. |

## 4. Gaps

### Product

1. **The Lead cannot reveal a hint it has not seen. Blocking.** `revealHint` needs a `hintId`, but `GET /investigations/{id}`
   returns only revealed hints. No endpoint gives the number of hints of a stage or their ids.
2. **No signal that a solution exists to reveal.** The state has no `hasSolution` or remaining-hints count, so controls cannot be
   enabled or disabled from the API.
3. **No member events.** `EventType` has no join, leave or replaced event. The Lead lobby and the Display roster must poll
   `GET .../members`.
4. **The Lead gets no board events.** Board events are `DisplayOnly` while the Lead can read the board. A second Lead device or a
   refresh goes stale. Less urgent now that the Lead is the scribe.
5. **Undefined rules.** Wrong-accusation cost (retries look unlimited), whether hints affect scoring (`hintsUsed` exists and
   nothing consumes it), what the end screen shows for `finish` versus `solved`.
6. **No "resume" for the Lead.** After clearing storage the Lead must call `POST /investigations` (idempotent for the active
   case). There is no "list my investigations".
7. **No way to abandon.** There is only `finish`.
8. **Seat friction.** One cookie per investigation per browser means the Lead and the Display need separate devices. The UI needs
   a guided "open the Display on another device" step.
9. **Phone images have no URL.** A seat that gets an image message cannot show it.

Closed by decision: detectives' write operations (gap 8 of the product definition).

### Technical (still valid)

- Display-code guessing is not rate limited.
- Invite codes are reusable until they expire.
- The board edit and remove error codes are unconfirmed.

## 5. Backend work

All paths under `src/main/kotlin/mystery/game/backend/investigation/` unless noted. Update `openapi.yaml` first.

### A. Hint listing, numbers and order (gaps 1 and 2), first priority
- Done in code: hints have a `number` (consecutive from 1 in a stage); the investigation holds the hints of its current stage
  (number, id, text), set at start and replaced on unlock, so reveal no longer asks the `cases` module; hints are revealed in
  order (`409 HINT_OUT_OF_ORDER`); `GET /investigations/{id}` returns `currentStage.hints[]` (`number`, `id`, `text`,
  `revealed`) to the Display and the Lead and only the revealed hints, without `revealed`, to a Detective; `stage.hintRevealed`
  is for everyone and carries `hintNumber`.
- Still open: whether a solution exists to reveal (`hasSolution`) and the remaining-hints count (derivable from `hints[]`).
- Never leak the solution before it is revealed, nor an unrevealed hint to a detective.

### B. Member limit of 12 (decision 3)
- Rule: 1 Lead + 1 Display + up to 10 detectives. **Recommended:** limit detectives to 10 and reserve the other two slots, so a
  full lobby never blocks the Lead or the Display. Alternative: first-come cap of 12 on all seats.
- A Display replacement keeps the count. Removing a member frees a slot. A refreshing detective does not register again.
- Domain (`members/domain`): a value object for the limit and an `InvestigationFull` subclass of the sealed members exception.
- Application (`members/application/registerdetective`): count the current detectives through the existing members port and
  reject at 10. A new port method only if no existing one fits.
- Persistence: invite codes are reusable, so two phones can join at once. The check must be atomic (transaction, counter or
  unique-index design). Not yet confirmed how members are stored.
- REST (`members/infrastructure/rest`): map `InvestigationFull` to `409` with code `INVESTIGATION_FULL` in the members exception
  handler.
- `openapi.yaml`: add the `409` to `registerDetective`, the code to `MemberErrorCode`, and the cap to the description.

### C. Member events (gap 3)
- New payloads in `events/domain` (member registered, removed, replaced) with codecs, audience `DisplayAndLead`, recorded from
  the `members` use cases. Fakes for the recorder need updating.

### D. Lead board events (gap 4)
- Change the three board payloads' audience from `DisplayOnly` to `DisplayAndLead`. Smallest change.

### E. Documentation
- Fix `docs/ui-product-definition.md`: sections 4.2 and 6 (register paths and flows), close gaps 5, 6 and 8, add the cap and
  `INVESTIGATION_FULL`.

## 6. Tests

- **Application behavior (fakes only):**
  - A Lead state lists every hint of the stage with `revealed`; a detective state lists only the revealed ones.
  - The 10th detective joins; the 11th gets `InvestigationFull`.
  - The Lead and Display can still join a full lobby.
  - Replacing a Display does not change the count; removing a detective frees a slot.
  - Registering, removing and replacing a member each record exactly one event.
- **Controller (WebFlux slice):** strict happy-path payload for the new state field per role; the `409 INVESTIGATION_FULL`
  response; the existing error responses.
- **Adapter (Testcontainers):** concurrent joins at 9 detectives let exactly one through; event codec round trip per new payload.
- **E2E:** one happy-path journey (Lead starts, Detective joins, Lead sees the join event).

## 7. Frontend plan (separate repository)

- One SPA, three lazy-loaded route trees: `/lead/*`, `/display/*`, `/detective/*`. A phone detective never downloads Lead code.
- **Role is a seat, not a login.** A `SeatStore` keyed by `investigationId` holds `{memberId, role, name}` and is the only source
  of "who am I". A role guard per route tree redirects to Join when the seat is missing or a seat call returns `401`.
- **Two API clients:** `bearerClient` (Auth0, Lead only) and `seatClient` (`credentials: 'include'`), both generated from
  `openapi.yaml` so types, error codes and scopes stay in sync. Treat unknown error codes generically.
- **One shared live core:** `useInvestigationStream(seat)` (SSE, last sequence, `replayed` handling, stop on
  `investigation.ended`). Events only invalidate queries (state, phone, evidences, board, members). REST reads stay the source of
  truth.
- **Capability map:** one `can(action)` from role and token scopes decides what each view renders.
- **Shared components:** evidence gallery, phone feed, character wall, stage header. Display is large type and read-only, Lead is
  controls, Detective is mobile reading.
- **Join links:** `https://app/join#code=...`, code in the fragment so it stays out of server logs.
- **Detective:** reference tool (challenge, evidences, characters, phone). Optional private notes in `localStorage`, never sent to
  the server; can wait until after beta.
- **Build order:** shared live core, then Detective (smallest), then Display, then Lead. The Lead stage controls wait for
  backend item A.

## 8. Risks

- Unrevealed hints must never reach a detective and the solution never before it is revealed (mapper and controller tests assert it).
- A non-atomic count lets a race exceed the cap.
- New event types and error codes are an API change for clients with strict switches.
- Widening the board audience changes what a Lead stream receives.

## 9. Acceptance criteria

- A Lead can reveal a hint using only ids returned by the API.
- An 11th detective gets `409 INVESTIGATION_FULL`; the Lead and Display never do; the concurrency test passes.
- The Lead lobby updates without polling.
- No detective response contains hints, solution or the board.
- `docs/ui-product-definition.md` matches the spec.

Proof: `./gradlew test`, `./gradlew integrationTest`, `./gradlew e2eTest`. `OpenApiScopesTest` stays green.

## 10. Open questions

1. Reserved slots (10 detectives) or first-come 12? Recommended: reserved.
2. Rules for wrong accusations, hints and scoring (gap 5).
3. Should abandoning be a separate operation from `finish` (gap 7)?
