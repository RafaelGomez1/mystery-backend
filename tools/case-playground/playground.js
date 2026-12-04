const SAMPLE_CASE = {
  "ownerId": "19435527-dcf9-4c1a-9776-929e58ef8153",
  "purchaseId": "__PURCHASE__",
  "caseReference": "__REFERENCE__",
  "purchasedAt": "2026-03-01T09:00:00Z",
  "title": "Murder at Blackwood Manor",
  "stages": [
    {
      "id": "6fdf0042-234d-4d64-980d-af25d2540bd9",
      "number": 1,
      "title": "The arrival",
      "challenge": {
        "type": "question",
        "text": "Who rang the bell at midnight?",
        "solution": "The butler"
      },
      "hints": [
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0101",
          "text": "Look at the guest list"
        },
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0102",
          "text": "Count the umbrellas by the door"
        }
      ],
      "evidences": [
        {
          "id": "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e01",
          "name": "Guest list"
        },
        {
          "id": "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e02",
          "name": "Wet umbrella"
        }
      ]
    },
    {
      "id": "e0105120-02e7-4df6-bc3a-552a28e208f9",
      "number": 2,
      "title": "The locked study",
      "challenge": {
        "type": "question",
        "text": "Where was the key hidden?",
        "solution": "Inside the grandfather clock"
      },
      "hints": [
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0201",
          "text": "Time stopped in this room"
        },
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0202",
          "text": "Listen to the ticking"
        }
      ],
      "evidences": [
        {
          "id": "7c2e5a10-3b4d-4e6f-8a91-0d1c2b3a4e03",
          "name": "Brass key"
        }
      ]
    },
    {
      "id": "1bb67944-aae7-4526-9f26-ad7d7197314d",
      "number": 3,
      "title": "The accusation",
      "challenge": {
        "type": "culpritSelection",
        "culprit": "c1",
        "walkthrough": "Ada forged the will, locked the study and framed the butler"
      },
      "hints": [
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0301",
          "text": "Who gains the most from the will?"
        },
        {
          "id": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0302",
          "text": "Compare the handwriting"
        }
      ]
    }
  ],
  "characters": [
    {
      "id": "c1",
      "name": "Ada Blackwood"
    },
    {
      "id": "c2",
      "name": "Bob Harlow"
    },
    {
      "id": "c3",
      "name": "Clara Finch"
    },
    {
      "id": "c4",
      "name": "Desmond Hale"
    },
    {
      "id": "c5",
      "name": "Eleanor Voss"
    },
    {
      "id": "c6",
      "name": "Felix Moreau"
    },
    {
      "id": "c7",
      "name": "Grace Whitlock"
    },
    {
      "id": "c8",
      "name": "Henry Ashby"
    },
    {
      "id": "c9",
      "name": "Iris Kemp"
    }
  ],
  "phoneEvents": [
    {
      "id": "e1",
      "trigger": {
        "type": "stageUnlocked",
        "stage": "6fdf0042-234d-4d64-980d-af25d2540bd9"
      },
      "delaySeconds": 5,
      "action": {
        "type": "message",
        "sender": {
          "type": "known",
          "character": "c2"
        },
        "content": {
          "type": "text",
          "text": "Did you see who just arrived?"
        }
      }
    },
    {
      "id": "e2",
      "trigger": {
        "type": "hintRevealed",
        "stage": "6fdf0042-234d-4d64-980d-af25d2540bd9",
        "hint": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0101"
      },
      "delaySeconds": 10,
      "action": {
        "type": "message",
        "sender": {
          "type": "known",
          "character": "c3"
        },
        "content": {
          "type": "image",
          "key": "messages/guest-list.jpg"
        }
      }
    },
    {
      "id": "e3",
      "trigger": {
        "type": "solutionRevealed",
        "stage": "6fdf0042-234d-4d64-980d-af25d2540bd9"
      },
      "delaySeconds": 0,
      "action": {
        "type": "call",
        "caller": {
          "type": "unknown",
          "label": "Unknown number"
        },
        "recording": "calls/threat.mp3"
      }
    },
    {
      "id": "e4",
      "trigger": {
        "type": "stageUnlocked",
        "stage": "e0105120-02e7-4df6-bc3a-552a28e208f9"
      },
      "delaySeconds": 3,
      "action": {
        "type": "message",
        "sender": {
          "type": "unknown",
          "label": "Blocked"
        },
        "content": {
          "type": "voiceNote",
          "key": "messages/whisper.ogg"
        }
      }
    },
    {
      "id": "e5",
      "trigger": {
        "type": "hintRevealed",
        "stage": "e0105120-02e7-4df6-bc3a-552a28e208f9",
        "hint": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0202"
      },
      "delaySeconds": 8,
      "action": {
        "type": "call",
        "caller": {
          "type": "known",
          "character": "c5"
        },
        "recording": "calls/eleanor-clock.mp3"
      }
    },
    {
      "id": "e6",
      "trigger": {
        "type": "solutionRevealed",
        "stage": "e0105120-02e7-4df6-bc3a-552a28e208f9"
      },
      "delaySeconds": 2,
      "action": {
        "type": "message",
        "sender": {
          "type": "known",
          "character": "c1"
        },
        "content": {
          "type": "text",
          "text": "You should not have opened that clock."
        }
      }
    },
    {
      "id": "e7",
      "trigger": {
        "type": "stageUnlocked",
        "stage": "1bb67944-aae7-4526-9f26-ad7d7197314d"
      },
      "delaySeconds": 15,
      "action": {
        "type": "message",
        "sender": {
          "type": "known",
          "character": "c7"
        },
        "content": {
          "type": "voiceNote",
          "key": "messages/grace-confession.ogg"
        }
      }
    },
    {
      "id": "e8",
      "trigger": {
        "type": "hintRevealed",
        "stage": "1bb67944-aae7-4526-9f26-ad7d7197314d",
        "hint": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0301"
      },
      "delaySeconds": 0,
      "action": {
        "type": "message",
        "sender": {
          "type": "known",
          "character": "c9"
        },
        "content": {
          "type": "image",
          "key": "messages/will.jpg"
        }
      }
    }
  ]
};

const byId = (id) => document.getElementById(id);
const API = `${location.protocol}//${location.hostname}:8080`;
const TARGETS = { cover: () => [], character: (c) => (c.characters ?? []).map((x) => [x.id, x.name]),
  evidence: (c) => (c.stages ?? []).flatMap((s) => (s.evidences ?? []).map((e) => [e.id, e.name])),
  phone: (c) => (c.phoneEvents ?? []).map((e) => [e.id, e.action?.type ?? ""]) };

function freshCase() {
  return JSON.stringify(SAMPLE_CASE, null, 2)
    .replace("__PURCHASE__", crypto.randomUUID())
    .replace("__REFERENCE__", crypto.randomUUID());
}

function show(label, response, text) {
  byId("response").textContent = `${label}\n${response.status} ${response.statusText}\n${text}`;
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
    option.textContent = label ? `${id} (${label})` : id;
    select.append(option);
  }
  select.disabled = kind === "cover";
}

function documentQuery() {
  const params = new URLSearchParams({ kind: byId("kind").value });
  if (byId("kind").value !== "cover") params.set("targetId", byId("target").value);
  return params;
}

function caseId() { return byId("caseId").value.trim(); }

async function createCase() {
  const response = await fetch(`${API}/v1/api/cases`, {
    method: "POST", headers: { "Content-Type": "application/json" }, body: byId("caseJson").value });
  const text = await response.text();
  show("Create case", response, text);
  if (response.ok) byId("caseId").value = JSON.parse(text).id;
}

async function storeDocument() {
  const file = byId("file").files[0];
  if (!file) { byId("response").textContent = "Choose a file first."; return; }
  const form = new FormData();
  form.append("file", file);
  const response = await fetch(`${API}/v1/api/cases/${caseId()}/documents?${documentQuery()}`, { method: "POST", body: form });
  show("Store document", response, await response.text());
}

async function deleteDocument() {
  const response = await fetch(`${API}/v1/api/cases/${caseId()}/documents?${documentQuery()}`, { method: "DELETE" });
  show("Delete document", response, await response.text());
}

byId("api").textContent = API;
byId("caseJson").value = freshCase();
byId("newCase").onclick = () => { byId("caseJson").value = freshCase(); refreshTargets(); };
byId("caseJson").oninput = refreshTargets;
byId("kind").onchange = refreshTargets;
byId("create").onclick = createCase;
byId("store").onclick = storeDocument;
byId("delete").onclick = deleteDocument;
refreshTargets();
