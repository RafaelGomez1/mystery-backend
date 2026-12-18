# Intro video: what the frontend does

Context for whoever builds the Display, Lead and Detective views. The backend side is done on branch `feature/intro-video`;
the contract is `src/main/resources/static/openapi.yaml` (operations `startIntro`, `findIntro`, `finishIntro`, and the
`currentStage` of `findInvestigation`), the plan is `docs/plans/2026-12-18-investigation-intro-video.md`, and ready-made calls
are in `src/main/resources/requests/investigation/investigation/{start,find,finish}-intro.http`.

## 1. What this feature is

Every case now opens with a short cinematic (an mp4): how things start and a bit of context. It plays **on the Display**,
always, when the **Lead** presses a button. When the video ends, the first real stage unlocks **by itself**; nobody has to
press anything else.

For the frontend this adds one step in front of stage 1:

```
registration + onboarding  ->  [ intro: NOT_STARTED -> STARTED -> (finished) ]  ->  stage 1, 2, ... (as today)
```

The intro is **not a stage of the case**: it is never counted in `totalStages`, never `isLastStage`, and has no challenge,
hints, solution or evidences. It is only "the thing the investigation is on" until the video ends.

"Onboarding" is a frontend concept: the backend has no such state. The only signal the backend gets that onboarding is over is
the Lead pressing the start button. So the frontend decides when to offer that button (for example once the Display and the
detectives have joined).

## 2. Who does what

| Role | During the intro |
| --- | --- |
| **Display** | Reads the video URL, plays it full screen, and calls `finish` when the video ends. It is the only seat that can read the URL. |
| **Lead** | Shows the **Start intro** button (once onboarding is done). Can also **skip**: `finish` works at any moment, also before the intro started. |
| **Detective** | Read-only, as always. Sees that the intro is `NOT_STARTED` or `STARTED` and can show "look at the screen" while it plays. Cannot read the URL, cannot finish. |

## 3. The flow, step by step

1. **Investigation created.** `GET /v1/api/investigations/{id}` returns `currentStage` with `kind: "INTRO"` and
   `phase: "NOT_STARTED"`. Everyone is in onboarding.
2. **Lead presses Start.** `POST /v1/api/investigations/{id}/intro/start` (Bearer token). The phase becomes `STARTED` and the
   event `investigation.introStarted` goes out on the stream to **every** seat (empty payload).
3. **Display plays the video.** On `investigation.introStarted` (or on load, if it finds `phase: "STARTED"`) the Display calls
   `GET /v1/api/investigations/{id}/intro?seat=display` and plays the returned `url`.
4. **The video ends.** The Display calls `POST /v1/api/investigations/{id}/intro/finish?seat=display`. The backend unlocks the
   first stage, records `stage.unlocked` and fires the phone events of that stage, all in one transaction.
5. **Everyone moves on.** `stage.unlocked` arrives on every stream; the clients re-read `GET /investigations/{id}`, whose
   `currentStage` is now the first real stage (`kind: "CHALLENGE"`).
6. **Skip (optional).** The Lead can call the same `finish` endpoint with `seat=lead` at any time, even in `NOT_STARTED`.

## 4. Calls

All paths are under `/v1/api`. Seat calls take the cookie `part-{investigationId}-{role}` (set when the member registered),
named by the required `seat=lead|display|detective` query parameter; the `Authorization` header is ignored on them. Send
`credentials: 'include'` with `fetch` and `withCredentials: true` with `EventSource`. The frontend and the API must share the
same registrable domain (the cookie is `SameSite=Lax`).

### 4.1 `POST /investigations/{id}/intro/start` - Lead, Bearer token

- Auth: the Lead's **Bearer** token, with the new scope/permission **`investigations:start-intro`**. Without it the answer is
  `403 FORBIDDEN`. This permission has to exist in the Auth0 API and be granted to the role of users who play the Lead
  (Auth0 RBAC, `permissions` claim) before the button can work.
- `204` when started. Calling it again (already started or finished) is also `204` and records nothing, so the button is safe
  to retry or double-click.
- Errors: `401` no/expired token, `403` missing scope, `404 INVESTIGATION_NOT_FOUND` (not found **or not yours**),
  `409 INVESTIGATION_ALREADY_CANCELED | INVESTIGATION_ALREADY_FINISHED`, `400 INVALID_INVESTIGATION_ID`.
- It does **not** check that a Display is registered. If the Lead starts before the Display has joined, the Display will see
  `STARTED` when it loads and play from the beginning (see 6).

### 4.2 `GET /investigations/{id}/intro?seat=display` - Display only

Response `200`:

```json
{ "phase": "STARTED", "url": "https://.../intro.mp4?...signature..." }
```

| `phase` | `url` | Meaning |
| --- | --- | --- |
| `NOT_STARTED` | absent | The Lead has not pressed Start. Show the waiting/onboarding screen. |
| `STARTED` | present | The video should be playing. `url` is a signed link, valid **4 hours**, signed again on **every** read. |
| `FINISHED` | absent | The intro is over. There is no replay: do not offer the video again. |

- Lead and detective seats get `403 FORBIDDEN`. A canceled, long-finished or unknown investigation, or a wrong/missing seat
  cookie, is `401`. The answer is `200` (not `404`) after the intro finished, so a Display that reloads afterwards does not
  see an error.
- **`phase: "STARTED"` with no `url`** is possible: it means the video was removed from storage after the investigation began.
  Show a clear "video unavailable" state; the Lead's skip is the way out. Do not retry forever.

### 4.3 `POST /investigations/{id}/intro/finish?seat=display|lead` - Display or Lead

- `204` when the intro ended, **and also** when the investigation is already past it (idempotent), so retrying is safe.
- Errors: `401` (cookie/seat), `403` detective seat, `404`, `409` canceled/finished investigation.
- This is the first seat route that **changes state** (every other seat route is read-only). It is a `POST` with the cookie, so
  it needs `credentials: 'include'`.
- The Display calls it on the video's `ended` event. The Lead calls it from a **Skip** control. Neither needs a request body.

### 4.4 `GET /investigations/{id}?seat=...` - `currentStage` is now a union

`currentStage` has a `kind` discriminator:

```json
{ "kind": "INTRO", "id": "...", "title": "Opening scene", "phase": "NOT_STARTED" }
```

or, as before (plus `kind`):

```json
{ "kind": "CHALLENGE", "id": "...", "number": 1, "title": "...", "totalStages": 5, "isLastStage": false, "challenge": { }, "hints": [ ] }
```

- Branch on `kind` first. An `INTRO` stage has **no** challenge, hints, number or url. Its `phase` is `NOT_STARTED` or `STARTED`;
  once finished the stage is the first `CHALLENGE`.
- `totalStages` counts only real stages. Do not add one for the intro, and do not number the intro.
- This is the same for all three seats; only the Display can fetch the video URL.

## 5. Events (SSE) and how to react

Stream: `GET /investigations/{id}/events?seat=...` (`EventSource` with `withCredentials: true`).

| Event | Who gets it | Payload | Frontend reaction |
| --- | --- | --- | --- |
| `investigation.introStarted` | everyone | empty | **Display:** fetch `GET .../intro` and play. **Lead:** hide the Start button, show Skip. **Detective:** show "look at the screen". |
| `stage.unlocked` | everyone | as today | Re-read `GET /investigations/{id}`. The stage is now the first `CHALLENGE`: leave the intro UI and show the stage. |

- There is no `introFinished` event: the end of the intro **is** `stage.unlocked` for stage 1.
- Reconnecting with `Last-Event-ID` replays the missed events, flagged `replayed`. A client that was away during the video
  will receive `introStarted` and then `stage.unlocked` on replay: do **not** start the video on a replayed `introStarted` if a
  later `stage.unlocked` follows; the simplest rule is to always re-read the investigation (and `GET .../intro` on the Display)
  after replay and render from that state, using events only as triggers.
- `investigation.ended` / `investigation.canceled` are terminal: close the `EventSource`; do not reconnect.

## 6. Rendering rules (what to show, per role and state)

Render from `currentStage.kind` and `phase`, not from the events you happened to see.

| State | Display | Lead | Detective |
| --- | --- | --- | --- |
| `INTRO` / `NOT_STARTED` | waiting screen (onboarding) | **Start intro** button (+ Skip) | waiting, onboarding |
| `INTRO` / `STARTED` | full-screen video, calls `finish` on end | "Intro playing" + **Skip** | "Look at the screen" |
| first `CHALLENGE` | stage view, as today | stage view | stage view |

**Display, playing the video**

- Use a plain `<video>` with the signed `url`; the browser does range requests by itself. Turn on fullscreen/`object-fit: contain`.
- `ended` -> `POST .../intro/finish`. If the call fails with a network error, retry a few times; a `204` means done.
- **Autoplay:** browsers block autoplay with sound without a user gesture. Keep a visible **tap to play** fallback for when
  `video.play()` is rejected. Do not play muted as a workaround: the cinematic has sound.
- **Reload mid-video:** the backend does not track playback position. A Display that reloads while `STARTED` restarts the video
  from the beginning (it re-reads `GET .../intro`, which signs a fresh URL). That is accepted behavior.
- **A second Display** replaces the first (an investigation has one display); the old stream is closed within about 5 seconds.
- Do not cache the `url` beyond one read. If the video errors out (`error` event), re-read `GET .../intro` once for a fresh
  URL before showing the "unavailable" state.

**Lead**

- The **Start intro** button belongs to the moment the Lead decides everyone is ready. It is `POST .../intro/start`; after
  `204` (or on `investigation.introStarted`) swap it for the Skip control.
- **Skip** = `finish` with `seat=lead`. It is allowed from `NOT_STARTED` too, so the Lead can skip the cinematic without
  ever starting it.
- If the Display never reports the end (TV browser closed or crashed), the game stays on the intro until the Lead skips. Keep
  Skip visible while `STARTED`.

## 7. Things that change for existing screens

- **`currentStage.kind`:** existing code that reads `currentStage.number`, `challenge` or `hints` must check `kind` first, or it
  will break during the intro.
- **First stage after joining:** a new investigation no longer starts on stage 1; it starts on the intro. A screen that assumes
  "current stage = stage 1" at the beginning is wrong now.
- **While the intro is current:**
  - `GET .../evidences` returns an empty list (not an error).
  - Revealing a hint answers an error (there are no hints), revealing a solution is a no-op `204`, and the normal
    `.../stages/{stageId}/unlock` answers `409 INTRO_NOT_FINISHED`. The UI should not offer these actions during the intro; the
    only way forward is `finish`.
  - Accusing is not available (the intro is never the last stage).
  - The phone, board and members reads keep working.
- **Event sequence numbers:** an investigation now has one more event before stage 1 (`introStarted`) and the unlock of stage 1
  comes from `finish`. Do not hard-code sequences.

## 8. Not part of the frontend

- **Uploading the video** is an admin task (admin machine-to-machine token, not a user token): `POST
  /catalogue/cases/{catalogueCaseId}/documents` with `kind=intro`. The file must be an mp4 (the server checks the file itself)
  of at most **100 MB**. A catalogue case cannot be published until its video is stored. The player never sees that API.
- No replay, no scrubbing sync, no playback position, no subtitles/transcript, no per-case intro text beyond its title.

## 9. Open questions for the frontend and product

1. **Where is the Start button, and what makes the Lead press it?** The backend only needs the call. Decide the onboarding
   completion rule (all expected detectives joined? Display joined? just the Lead's judgment?).
2. **Should the Display offer any control** (for example a hidden skip), or is Skip only the Lead's? The API allows both.
3. **What does the Display show when the video is unavailable** (`STARTED` without `url`)? Proposed: a short message plus
   waiting for the Lead's skip.
4. **Detective copy** during `STARTED` ("Look at the screen"): do detective phones show anything else (title of the intro)?
5. **Auth0:** who adds `investigations:start-intro` to the Lead's role, and in which environments?
