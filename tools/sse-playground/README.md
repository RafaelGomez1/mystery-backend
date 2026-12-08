# SSE playground

Three static pages, one per role, to watch the investigation event stream from each seat. For local development only.

```bash
python3 tools/sse-playground/serve.py
```

| Role | URL | Why this origin |
| --- | --- | --- |
| Lead detective | http://localhost:5173/lead.html | the port configured for the Auth0 callback |
| Display | http://127.0.0.1:8002/display.html | different hostname, so a different cookie jar |
| Detective | http://mystery.localhost:8003/detective.html | different hostname, so a different cookie jar |

Seat cookies (`part-<investigationId>-<role>`) are scoped by hostname, not port, and a browser keeps one per investigation and role.
The three pages still use three hostnames to keep their sessions apart, and each request names its cookie with `seat=<role>`.
Each page calls the API on its own hostname at port 8080. `*.localhost` resolves in Chrome and Firefox; in Safari
use a private window or another browser profile for the third role.

Start the backend with the values `serve.py` prints:

```
COOKIE_SECURE=false
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://127.0.0.1:8002,http://mystery.localhost:8003
```

## Scenario

1. Lead: sign in with Auth0, Create investigation, Register lead seat, Issue invite code.
2. Display: paste the investigation id and display code, Register display, Connect.
3. Detective: paste the investigation id and invite code, Register detective, Connect.
4. Lead: Connect, then trigger events: Reveal hint (needs a hint id of the current stage), Reveal solution, then Unlock
   next stage (and set Current stage to the unlocked one). These call the real endpoints, so the token needs the scopes
   `investigations:reveal-hint`, `investigations:reveal-solution` and `investigations:unlock-next-stage`. Hint and
   solution events reach the display and the lead; `stage.unlocked` reaches everyone.
5. Display: Drop, record 3 events on the Lead page, Resume from last id: the 3 events arrive flagged `REPLAYED`.
6. Paste the Lead page's expected list into the Integrity check of each page and Compare.
7. Lead: Finish investigation; every page receives `investigation.ended`, closes and does not reconnect.

The access token stays in memory and is never displayed; the invite code is not saved.
