# Case playground

One static page to create and publish a catalogue case and store or delete its documents. For local development only.

```bash
python3 tools/case-playground/serve.py
```

Open http://localhost:5173/ and start the backend with the value `serve.py` prints:

```
CORS_ALLOWED_ORIGINS=http://localhost:5173
```

The page calls the API at the same hostname on port 8080.

## Scenario

1. Paste the admin access token with the scopes `catalogue:create`, `catalogue:publish`, `documents:store` and `documents:delete` (it stays in the page, never stored).
   It is the machine-to-machine token of the Auth0 admin application (client credentials grant for the API audience); a user token gets `403`.
   Get it outside the page, for example
   `curl -s https://<tenant>/oauth/token -H 'Content-Type: application/json' -d '{"grant_type":"client_credentials","client_id":"<admin client id>","client_secret":"<secret>","audience":"<API audience>"}'`,
   and never put the client secret in the page.
2. Create draft: edit the JSON if you like (genre, difficulty, players, duration, synopsis, price are required; Reset body restores the sample) and press Create draft. The server generates the `caseReference` and the catalogue case id is filled in.
3. Pick a kind (cover, character, evidence, phone). The target list comes from the JSON above (characters, evidences of every stage, phone events).
4. Choose a file and press Upload, or press Delete to remove the document.
5. Press Publish to make the draft live so users can get a copy.

Documents are stored under the catalogue case (`caseReference`), so every copy of that case shares them, and deleting one affects all copies.
Cover, character and evidence are images (up to 10 MB); phone is audio (up to 25 MB).
Creating, publishing, uploading and deleting documents all need the admin token.
