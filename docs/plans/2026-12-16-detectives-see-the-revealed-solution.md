# Detectives are told the solution is revealed and can read it

## Goal

When the lead reveals the solution of a stage, detectives receive `stage.solutionRevealed` on their event stream and can
read that solution in `GET /v1/api/investigations/{id}?seat=detective`. On the last stage nothing changes for them: no event
and no solution until the investigation is finished.

Decisions taken while grilling:

- **Event:** `stage.solutionRevealed` is for everyone on a question stage, and for the display and the lead only on the last
  stage, as today. Its payload stays `{stage}`; it never carries the solution. Clients
  re-read the investigation when it arrives.
- **Question stages:** a detective gets `solutionRevealed` always, and `solution` and `walkthrough` once revealed, exactly
  like the display and the lead.
- **Last stage (culprit selection):** the detective's investigation response does not change: no `solution`, `walkthrough`
  or `solutionRevealed`, whatever the status. The walkthrough stays readable from `GET .../culprit` once the investigation
  is `FINISHED`, as today.

Out of scope: the frontend, push notifications outside the open stream, solutions of earlier stages (the endpoint returns
only the current stage), the culprit endpoint, and the other fields hidden from detectives (unrevealed hints, `hintsUsed`,
`accusationAttemptsLeft`, `accusationStartedAt`, `accusedCharacters`).

## Model

- Context `investigation`, modules `events` and `investigation`. No new aggregates, events, exceptions or use cases.
- New term `StagePosition` (invented here, module `events`): a sealed interface with `Intermediate` and `Last`, saying where
  the stage of a reveal stands in the case. A sealed type, not a boolean, per the domain rules.
- Invariant changed: the audience of `StageSolutionRevealed` follows its position with an exhaustive `when`: `Intermediate`
  is `Audience.Everyone`, `Last` is `Audience.DisplayAndLead`.
- Invariants kept: an unrevealed solution reaches nobody (`Investigation.disclose`); the last stage's walkthrough reaches a
  detective only when the investigation is finished (`Investigation.requireFinished`).
- The per-role narrowing stays in the operation's mapper, the exception allowed by `.claude/rules/architecture.md`.

## Layers touched

Contract first:

- `src/main/resources/static/openapi.yaml`:
  - tag `RevealSolution` (its description names only the display and the lead);
  - `findInvestigation` description (what a detective gets);
  - `CurrentStageResponse`: its description and those of `solution`, `walkthrough` and `solutionRevealed`;
  - both event `type` descriptions (`StreamedInvestigationEvent`, `InvestigationEventResponse`): say that
    `stage.solutionRevealed` is for `EVERYONE`, except on the last stage, where it is for `DISPLAY_AND_LEAD`.
  - No schema, enum, status or scope changes. The stage's position is not exposed in the event payload.

Domain:

- `src/main/kotlin/mystery/game/backend/investigation/events/domain/StagePosition.kt` (new).
- `src/main/kotlin/mystery/game/backend/investigation/events/domain/StageSolutionRevealed.kt`: carries `position: StagePosition`
  and derives its audience from it.

Application:

- `.../events/application/record/RecordInvestigationEventCommand.kt`: `RecordStageSolutionRevealed` gains `isLastStage: Boolean`
  (raw field, no default), and `RecordInvestigationEventsCommandHandler.kt` turns it into a `StagePosition`.
- `.../investigation/application/revealsolution/SolutionRevealer.kt`: after the no-op check, reads `caseRules.outline(...)`
  (`CaseNotOwned` when null, as `NextStageUnlocker` does) and passes `outline.isLastStage(stage)`.

Adapters:

- `.../events/infrastructure/database/InvestigationEventPayloadCodec.kt`: stores the position as a `lastStage` boolean in the
  payload of `stage.solutionRevealed`. A stored event without the field (recorded before this change) decodes as `Last`, so
  old reveals keep today's audience. A field that is present but not a boolean is corrupt and fails like the others.
- `.../events/infrastructure/rest/record/RecordInvestigationEventApiMapper.kt`: the temporary development endpoint does not
  know the case, so it records `isLastStage = false`. Its request does not change.
- `src/main/kotlin/mystery/game/backend/investigation/investigation/infrastructure/rest/find/FindInvestigationApiMapper.kt`:
  decide `solution`, `walkthrough` and `solutionRevealed` with a solution visibility rule separate from `withProgress`:
  the lead and the display on every stage, a detective on every stage except the last (`isLast`). `withProgress` keeps
  governing hints and progress fields.

Ports and config: none (`CaseRules.outline` and `CaseOutline.isLastStage` already exist). `InvestigationEventFeed` already filters live and replayed events with
`InvestigationEvent.isVisibleTo(role)`.

Docs and manual requests:

- `docs/ui-product-definition.md`: the state table and the mapper paragraph (4.4), the event table (5).
- `docs/ui-views-and-experience.md`: the Detective view (6) and the event to feedback map (10).
- `docs/ui-gaps-and-frontend-plan.md`: gap 2, its "Done" line, and the criterion "No detective response contains ... the solution".
- `.claude/rules/architecture.md`: the seat-role paragraph, if its wording needs the new detective rule.
- `src/main/resources/requests/investigation/investigation/reveal-solution.http`,
  `.../events/record-investigation-event.http` and `.../events/stream-investigation-events.http`: comments on who receives the event.

## New or changed ports and Fakes

None.

## Tests (order for `/implement-feature`)

1. Domain and application (`src/test`), red first:
   - `InvestigationEventPayloadMother.stageSolutionRevealed(stage, position)`: add the parameter; update the tests that build
     the event or the command directly (`RevealSolutionTest`, `UnlockNextStageTest`, `RecordInvestigationEventsTest`, the reveal
     and unlock atomicity and concurrency tests, `RecordInvestigationEventControllerTest`).
   - `InvestigationEventPayloadTest`: `StageSolutionRevealed` is for everyone when `Intermediate` and for the display and the
     lead when `Last`. Its table has one audience per class, so the two positions need their own cases.
   - `RevealSolutionTest`: revealing a question stage records an `Intermediate` event for everyone; revealing the last stage
     records a `Last` event for the display and the lead; a case whose outline is not available is rejected with
     `CaseNotOwned` and nothing is saved or recorded.
   - `RecordInvestigationEventsTest`: both values of `isLastStage` record the matching position.
2. Events adapters (`src/integrationTest`):
   - `MongoInvestigationEventRepositoryTest`: the stored shape of both positions (`lastStage` and the `audience` list), their
     round trip, and the existing golden documents without `lastStage`, which must decode as `Last`.
   - `StreamInvestigationEventsControllerTest`:
     - new: every role is sent the reveal of a question stage, strict payload, `"audience": "EVERYONE"`; a detective
       reconnecting with a last event id gets it with `"replayed": true`;
     - the private `revealed(sequence)` helper builds a `Last` event, so the existing audience, replay and hint tests, where a
       detective skips it, keep their meaning and their `DISPLAY_AND_LEAD` payload.
   - `InvestigationEventFeedTest`, `each role receives only the events of its audience`: use a `Last` reveal.
3. Investigation state, `FindInvestigationControllerTest`, strict payloads for a detective:
   - question stage, revealed: `solution`, `walkthrough`, `solutionRevealed: true`, still only the revealed hints without their flag;
   - question stage, revealed, without a walkthrough: no `walkthrough` key;
   - question stage, not revealed: `solutionRevealed: false`, no `solution` or `walkthrough`;
   - last stage, revealed, both `ONGOING` and `FINISHED`: none of the three fields (the `FINISHED` case exists and must stay
     green unchanged; add `ONGOING`);
   - lead and display payloads and every error scenario stay unchanged.
4. Outbound clients (WireMock): none.
5. E2E (`src/e2eTest`), no new endpoint, so existing journeys are extended:
   - `events/responses/streamed-stage-solution-revealed-event.json`: `"audience": "EVERYONE"` (shared by two journeys, neither on the last stage);
   - `RevealSolutionE2ETest`: a registered detective also receives the event;
   - `FindInvestigationE2ETest`: the detective reads the solution after the reveal. Update
     `investigation-state-detective.json` (`solutionRevealed: false`) and `investigation-state-detective-after-hint.json`
     (the three fields); `assertHiddenFromDetective` checks `$..solution`, so move that check to the read before the reveal.

## Risks

- **Spoilers:** the one thing that must not leak is the last stage's walkthrough while the investigation is ongoing. The
  strict `ONGOING` last-stage test guards it.
- **API compatibility:** on question stages the event's `audience` value changes from `DISPLAY_AND_LEAD` to `EVERYONE`, and detectives receive
  an event type and fields they did not get before. Clients with strict switches or strict parsing must accept them.
- **Stored events:** the payload of `stage.solutionRevealed` gains `lastStage`. No migration or index change: the stored
  `audience` is never read back, and events without the field decode as `Last`. So a detective replaying the log does not
  get reveals recorded before the deploy, but still reads the current stage's solution from the investigation. The decoder
  ignores unknown fields today, so a rollback can still read the new events.
- **One more case read per reveal:** `SolutionRevealer` also loads the outline, inside the same transaction.
- **Security:** no route, scope, cookie or role rule changes.

## Acceptance criteria

- [ ] When a question stage is revealed, a detective with an open stream receives `stage.solutionRevealed` with `audience` `EVERYONE` and only `stage` set in its payload.
- [ ] When the last stage is revealed, the display and the lead receive the event (`DISPLAY_AND_LEAD`) and a detective does not,
      live or replayed.
- [ ] Events stored before this change still load, with the display and the lead as their audience.
- [ ] A detective reconnecting with a last event id receives missed question stage reveals flagged `replayed: true`.
- [ ] On a question stage, a detective reads `solution`, `walkthrough` (when there is one) and `solutionRevealed: true` after the
      reveal, and only `solutionRevealed: false` before it.
- [ ] On the last stage, a detective's response has none of the three fields, revealed or not, ongoing or finished.
- [ ] The lead's and the display's responses are unchanged.
- [ ] `openapi.yaml`, the UI docs and the `.http` comments no longer say that detectives miss the event or never see the solution.
- [ ] `./gradlew test`, `./gradlew integrationTest` and `./gradlew e2eTest` pass; `/verify full` and the
      `architecture-reviewer` agent report clean.

## Open questions

None.
