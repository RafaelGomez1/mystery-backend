const STAGE = {
  arrival: "6fdf0042-234d-4d64-980d-af25d2540bd9",
  study: "e0105120-02e7-4df6-bc3a-552a28e208f9",
  accusation: "1bb67944-aae7-4526-9f26-ad7d7197314d",
};

const character = (n) => `9d2f6a01-5c1e-4b7a-8f10-${String(n).padStart(12, "0")}`;
const phoneEvent = (n) => `4e8a7b02-3d9c-4c5f-9a20-${String(n).padStart(12, "0")}`;
const hint = (stage, n) => `5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0${stage}0${n}`;
const evidence = (n) => `7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e0${n}`;

const CHARACTERS = ["Ada Blackwood", "Bob Harlow", "Clara Finch", "Desmond Hale", "Eleanor Voss",
  "Felix Moreau", "Grace Whitlock", "Henry Ashby", "Iris Kemp"];

const known = (n) => ({ type: "known", character: character(n) });
const unknown = (label) => ({ type: "unknown", label });
const text = (value) => ({ type: "text", text: value });
const image = (key) => ({ type: "image", key });
const voiceNote = (key) => ({ type: "voiceNote", key });
const message = (sender, content) => ({ type: "message", sender, content });
const call = (caller, recording) => ({ type: "call", caller, recording });
const stageUnlocked = (stage) => ({ type: "stageUnlocked", stage });
const hintRevealed = (stage, hint) => ({ type: "hintRevealed", stage, hint });
const solutionRevealed = (stage) => ({ type: "solutionRevealed", stage });

const hints = (stage, texts) => texts.map((value, index) => ({ id: hint(stage, index + 1), number: index + 1, text: value }));

const phoneEvents = [
  [stageUnlocked(STAGE.arrival), 5, message(known(2), text("Did you see who just arrived?"))],
  [hintRevealed(STAGE.arrival, hint(1, 1)), 10, message(known(3), image("messages/guest-list.jpg"))],
  [solutionRevealed(STAGE.arrival), 0, call(unknown("Unknown number"), "calls/threat.mp3")],
  [stageUnlocked(STAGE.study), 3, message(unknown("Blocked"), voiceNote("messages/whisper.ogg"))],
  [hintRevealed(STAGE.study, hint(2, 2)), 8, call(known(5), "calls/eleanor-clock.mp3")],
  [solutionRevealed(STAGE.study), 2, message(known(1), text("You should not have opened that clock."))],
  [stageUnlocked(STAGE.accusation), 15, message(known(7), voiceNote("messages/grace-confession.ogg"))],
  [hintRevealed(STAGE.accusation, hint(3, 1)), 0, message(known(9), image("messages/will.jpg"))],
].map(([trigger, delaySeconds, action], index) => ({ id: phoneEvent(index + 1), trigger, delaySeconds, action }));

function sampleCase() {
  return {
    title: "Murder at Blackwood Manor",
    price: { amountMinor: 1999, currency: "EUR" },
    genre: "MURDER",
    difficulty: "MEDIUM",
    players: { min: 2, max: 6 },
    durationMinutes: 90,
    synopsis: "A storm traps the guests of Blackwood Manor with a body in the study. Somebody at the table is lying.",
    stages: [
      {
        id: STAGE.arrival,
        number: 1,
        title: "The arrival",
        challenge: { type: "question", text: "Who rang the bell at midnight?", solution: "The butler" },
        hints: hints(1, ["Look at the guest list", "Count the umbrellas by the door"]),
        evidences: [{ id: evidence(1), name: "Guest list" }, { id: evidence(2), name: "Wet umbrella" }],
      },
      {
        id: STAGE.study,
        number: 2,
        title: "The locked study",
        challenge: { type: "question", text: "Where was the key hidden?", solution: "Inside the grandfather clock" },
        hints: hints(2, ["Time stopped in this room", "Listen to the ticking"]),
        evidences: [{ id: evidence(3), name: "Brass key" }],
      },
      {
        id: STAGE.accusation,
        number: 3,
        title: "The accusation",
        challenge: {
          type: "culpritSelection",
          culprit: character(1),
          walkthrough: "Ada forged the will, locked the study and framed the butler",
        },
        hints: hints(3, ["Who gains the most from the will?", "Compare the handwriting"]),
      },
    ],
    characters: CHARACTERS.map((name, index) => ({ id: character(index + 1), name })),
    phoneEvents,
  };
}

const byId = (id) => document.getElementById(id);
const API = `${location.protocol}//${location.hostname}:8080`;
const TARGETS = {
  cover: () => [],
  character: (c) => (c.characters ?? []).map((x) => [x.id, x.name]),
  evidence: (c) => (c.stages ?? []).flatMap((s) => (s.evidences ?? []).map((e) => [e.id, e.name])),
  phone: (c) => (c.phoneEvents ?? []).map((e) => [e.id, e.action?.type ?? ""]),
};

function freshCase() {
  return JSON.stringify(sampleCase(), null, 2);
}

function show(label, response, body) {
  byId("response").textContent = `${label}\n${response.status} ${response.statusText}\n${body}`;
}

function parsedCase() {
  try { return JSON.parse(byId("caseJson").value); } catch { return {}; }
}

function refreshTargets() {
  const kind = byId("kind").value;
  const select = byId("target");
  select.replaceChildren();
  for (const [id, label] of TARGETS[kind](parsedCase())) {
    const option = document.createElement("option");
    option.value = id;
    option.textContent = label ? `${label} (${id})` : id;
    select.append(option);
  }
  select.disabled = kind === "cover";
}

function documentQuery() {
  const params = new URLSearchParams({ kind: byId("kind").value });
  if (byId("kind").value !== "cover") params.set("targetId", byId("target").value);
  return params;
}

function catalogueCaseId() { return byId("caseId").value.trim(); }

function authorization() {
  const token = byId("token").value.trim();
  return token ? { Authorization: `Bearer ${token}` } : null;
}

function needsToken() {
  byId("response").textContent = "Paste an access token first (catalogue:create, catalogue:publish, documents:store or documents:delete).";
}

async function createCatalogueCase() {
  const auth = authorization();
  if (!auth) { needsToken(); return; }
  const response = await fetch(`${API}/v1/api/catalogue/cases`, {
    method: "POST", headers: { "Content-Type": "application/json", ...auth }, body: byId("caseJson").value });
  const body = await response.text();
  show("Create catalogue case", response, body);
  if (response.ok) byId("caseId").value = JSON.parse(body).id;
}

async function publishCatalogueCase() {
  const auth = authorization();
  if (!auth) { needsToken(); return; }
  const response = await fetch(`${API}/v1/api/catalogue/cases/${catalogueCaseId()}/publish`, { method: "POST", headers: auth });
  show("Publish catalogue case", response, await response.text());
}

async function storeDocument() {
  const file = byId("file").files[0];
  if (!file) { byId("response").textContent = "Choose a file first."; return; }
  const auth = authorization();
  if (!auth) { needsToken(); return; }
  const form = new FormData();
  form.append("file", file);
  const response = await fetch(`${API}/v1/api/catalogue/cases/${catalogueCaseId()}/documents?${documentQuery()}`, { method: "POST", headers: auth, body: form });
  show("Store document", response, await response.text());
}

async function deleteDocument() {
  const auth = authorization();
  if (!auth) { needsToken(); return; }
  const response = await fetch(`${API}/v1/api/catalogue/cases/${catalogueCaseId()}/documents?${documentQuery()}`, { method: "DELETE", headers: auth });
  show("Delete document", response, await response.text());
}

byId("api").textContent = API;
byId("caseJson").value = freshCase();
byId("newCase").onclick = () => { byId("caseJson").value = freshCase(); refreshTargets(); };
byId("caseJson").oninput = refreshTargets;
byId("kind").onchange = refreshTargets;
byId("create").onclick = createCatalogueCase;
byId("publish").onclick = publishCatalogueCase;
byId("store").onclick = storeDocument;
byId("delete").onclick = deleteDocument;
refreshTargets();
