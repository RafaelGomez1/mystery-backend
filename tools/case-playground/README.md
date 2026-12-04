# Case playground

One static page to create a case and store or delete its documents. For local development only.

```bash
python3 tools/case-playground/serve.py
```

Open http://localhost:5173/ and start the backend with the value `serve.py` prints:

```
CORS_ALLOWED_ORIGINS=http://localhost:5173
```

The page calls the API at the same hostname on port 8080.

## Scenario

1. Create case: edit the JSON if you like (New ids gives a fresh `purchaseId` and `caseReference`) and press Create case. The case id is filled in.
2. Pick a kind (cover, character, evidence, phone). The target list comes from the JSON above (characters, evidences of every stage, phone events).
3. Choose a file and press Upload, or press Delete to remove the document.

Documents are stored under the catalog case (`caseReference`), so every copy of that case shares them, and deleting one affects all copies.
Cover, character and evidence are images (up to 10 MB); phone is audio (up to 25 MB).
Both document endpoints and `POST /v1/api/cases` need no token for now.
