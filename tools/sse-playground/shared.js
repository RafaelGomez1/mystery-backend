const KNOWN_TYPES = ["stage.unlocked", "stage.hintRevealed", "stage.solutionRevealed", "investigation.ended"];
const AUDIENCE_ROLES = { EVERYONE: ["LEAD", "DISPLAY", "DETECTIVE"], DISPLAY_AND_LEAD: ["LEAD", "DISPLAY"], LEAD_ONLY: ["LEAD"] };

const byId = (id) => document.getElementById(id);

function mountPlayground({ role, title, registerPanel }) {
  document.title = title;
  const app = byId("app");
  const api = `${location.protocol}//${location.hostname}:8080`;
  app.innerHTML = `
    <h1>${title}</h1>
    <p class="sub">Page origin <code>${location.origin}</code>. Seat cookies are per hostname, so this page holds its own seat.</p>
    <section>
      <h2>Investigation</h2>
      <label>API base (same hostname as this page, so the seat cookie is sent)</label><code id="api">${api}</code>
      <label>Investigation id</label><input id="investigationId" spellcheck="false" autocomplete="off">
    </section>
    <section id="registerPanel"><h2>Seat</h2></section>
    <section>
      <h2>Event stream <span id="state" class="pill">Closed</span></h2>
      <div class="row">
        <button id="connect">Connect (no backlog)</button>
        <button id="drop" disabled>Drop (keep position)</button>
        <button id="resume" disabled>Resume from last id</button>
        <button id="resumeFrom">Resume from id…</button>
        <input id="fromId" placeholder="id" size="6" style="max-width:80px">
        <button id="clear">Clear log</button>
      </div>
      <p class="hint">Drop closes the stream like a device losing its connection and remembers the last sequence. Resume reopens with <code>?lastEventId=</code> and the server replays what was missed, flagged <code>replayed</code>. Restart the backend to watch the browser's own reconnect (<code>Last-Event-ID</code> header).</p>
      <p>Last id: <b id="lastId">-</b> &nbsp; Received: <span id="received">-</span></p>
      <p>Skipped between first and last: <span id="skipped">-</span></p>
      <ul id="log"></ul>
    </section>
    <section>
      <h2>Integrity check</h2>
      <p class="hint">Sequences are global to the investigation; a role only receives events its audience allows, so gaps are normal. Paste the expected list for this role (the Lead page produces them) to compare.</p>
      <label>Expected sequences, comma separated</label><input id="expected" spellcheck="false">
      <div class="row"><button id="compare">Compare</button><span id="verdict"></span></div>
    </section>
    <section><h2>Last response</h2><pre id="response">-</pre></section>`;

  const state = { source: null, lastId: null, seen: new Map(), ended: false };
  const apiBase = () => api;
  const investigationPath = () => `/v1/api/investigations/${byId("investigationId").value.trim()}`;
  const streamUrl = (lastEventId) => `${apiBase()}${investigationPath()}/events?seat=${role.toLowerCase()}${lastEventId == null ? "" : `&lastEventId=${lastEventId}`}`;

  byId("investigationId").value = localStorage.getItem("investigationId") ?? "";
  byId("investigationId").onchange = () => localStorage.setItem("investigationId", byId("investigationId").value.trim());

  const setState = (kind, text) => {
    const pill = byId("state");
    pill.className = `pill ${kind}`;
    pill.textContent = text;
  };

  const logLine = (text, className = "") => {
    const item = document.createElement("li");
    item.className = className;
    item.textContent = `${new Date().toLocaleTimeString()}  ${text}`;
    byId("log").append(item);
    byId("log").scrollTop = byId("log").scrollHeight;
  };

  const showResponse = (status, body) => {
    let text = body;
    try {
      text = body ? JSON.stringify(JSON.parse(body), null, 2) : "(empty body)";
    } catch {}
    byId("response").textContent = `HTTP ${status}\n${text}`;
  };

  const refreshSummary = () => {
    const sequences = [...state.seen.keys()].sort((a, b) => a - b);
    byId("lastId").textContent = state.lastId ?? "-";
    byId("received").textContent = sequences.length ? sequences.join(", ") : "-";
    const skipped = [];
    for (let i = 1; i < sequences.length; i++) for (let n = sequences[i - 1] + 1; n < sequences[i]; n++) skipped.push(n);
    byId("skipped").textContent = skipped.length ? skipped.join(", ") : "none";
    refreshExtras();
  };

  let refreshExtras = () => {};

  const buttons = (streaming) => {
    byId("connect").disabled = streaming;
    byId("resumeFrom").disabled = streaming;
    byId("drop").disabled = !streaming;
    byId("resume").disabled = streaming || state.lastId == null || state.ended;
  };

  const probe = async (url) => {
    const controller = new AbortController();
    try {
      const result = await fetch(url, { credentials: "include", headers: { Accept: "text/event-stream" }, signal: controller.signal });
      logLine(`probe: server answered HTTP ${result.status}${result.status === 401 ? " (no valid seat cookie, unknown seat or investigation no longer active)" : ""}`, "system");
    } catch (error) {
      logLine(`probe failed: ${error} (is the backend up, and is this origin in CORS_ALLOWED_ORIGINS?)`, "system");
    } finally {
      controller.abort();
    }
  };

  const close = (note) => {
    state.source?.close();
    state.source = null;
    buttons(false);
    setState("", "Closed");
    if (note) logLine(note, "system");
  };

  const onEvent = (message) => {
    let data = {};
    try {
      data = JSON.parse(message.data);
    } catch {}
    const sequence = Number(message.lastEventId || data.sequence);
    const replayed = data.replayed === true;
    const duplicate = state.seen.has(sequence);
    state.seen.set(sequence, { type: message.type, audience: data.audience, replayed });
    state.lastId = Math.max(state.lastId ?? 0, sequence);
    logLine(`#${sequence} ${message.type} [${data.audience}]${replayed ? " REPLAYED" : ""}${duplicate ? " DUPLICATE" : ""} ${JSON.stringify(data.payload)}`, replayed ? "replayed" : "");
    refreshSummary();
    if (message.type === "investigation.ended") {
      state.ended = true;
      close("investigation ended: stream closed by the page, no reconnect");
    }
  };

  const open = (lastEventId) => {
    if (state.source) return;
    if (!byId("investigationId").value.trim()) return logLine("set the investigation id first", "system");
    const url = streamUrl(lastEventId);
    const source = new EventSource(url, { withCredentials: true });
    state.source = source;
    buttons(true);
    setState("warn", "Connecting");
    logLine(`open ${url}`, "system");
    source.onopen = () => {
      setState("ok", "Open");
      logLine("stream open", "system");
    };
    source.onerror = () => {
      if (source.readyState === EventSource.CONNECTING) {
        setState("warn", "Reconnecting");
        logLine("connection lost, the browser is retrying with Last-Event-ID", "system");
      } else {
        close("stream refused or closed by the server");
        probe(url);
      }
    };
    source.onmessage = onEvent;
    KNOWN_TYPES.forEach((type) => source.addEventListener(type, onEvent));
  };

  byId("connect").onclick = () => {
    state.ended = false;
    open(null);
  };
  byId("drop").onclick = () => close(`dropped at last id ${state.lastId ?? "none"}: simulating a lost device`);
  byId("resume").onclick = () => open(state.lastId);
  byId("resumeFrom").onclick = () => {
    const raw = byId("fromId").value.trim();
    if (raw === "" || Number.isNaN(Number(raw))) return logLine("enter a numeric id to resume from", "system");
    state.ended = false;
    open(Number(raw));
  };
  byId("clear").onclick = () => {
    byId("log").replaceChildren();
    state.seen.clear();
    state.lastId = null;
    refreshSummary();
    buttons(Boolean(state.source));
  };

  byId("compare").onclick = () => {
    const expected = byId("expected").value.split(",").map((s) => s.trim()).filter(Boolean).map(Number);
    const received = new Set([...state.seen.keys()]);
    const missing = expected.filter((n) => !received.has(n));
    const unexpected = [...received].filter((n) => !expected.includes(n));
    const verdict = byId("verdict");
    if (!missing.length && !unexpected.length) {
      verdict.className = "pill ok";
      verdict.textContent = "OK: nothing lost, nothing extra";
    } else {
      verdict.className = "pill bad";
      verdict.textContent = `missing: ${missing.join(", ") || "none"}; unexpected: ${unexpected.join(", ") || "none"}`;
    }
  };

  const postJson = async (path, body, headers = {}) => {
    try {
      const result = await fetch(apiBase() + path, {
        method: "POST",
        credentials: "include",
        headers: { ...(body ? { "Content-Type": "application/json" } : {}), ...headers },
        body: body ? JSON.stringify(body) : undefined,
      });
      const text = await result.text();
      showResponse(result.status, text);
      return result.ok && text ? JSON.parse(text) : null;
    } catch (error) {
      byId("response").textContent = `Request failed (is the backend up, and is this origin in CORS_ALLOWED_ORIGINS?): ${error}`;
      return null;
    }
  };

  const context = {
    byId,
    postJson,
    investigationPath,
    logLine,
    seen: state.seen,
    onSummary: (callback) => (refreshExtras = callback),
    panel: byId("registerPanel"),
    setInvestigationId: (id) => {
      byId("investigationId").value = id;
      localStorage.setItem("investigationId", id);
    },
  };
  registerPanel(context);
  buttons(false);
  refreshSummary();
}
