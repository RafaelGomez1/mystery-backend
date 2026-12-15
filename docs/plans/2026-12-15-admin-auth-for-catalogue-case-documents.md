# Admin authentication for catalogue case documents

## Goal

`POST` and `DELETE /v1/api/catalogue/cases/{catalogueCaseId}/documents` (module `cases.document`) stop being anonymous.
They accept only the admin token (Auth0 client-credentials token of the admin M2M application: `azp` is `JWT_ADMIN_CLIENT_ID`),
with the new scopes `documents:store` and `documents:delete` in its `scope` claim. Same model as catalogue create/publish/delete.

Decisions taken while grilling:

- Callers: admin only. A user token gets `403` (`FORBIDDEN`), no token gets `401`.
- Scopes: `documents:store` (POST) and `documents:delete` (DELETE), `<module>:<operation>` convention.
- The temporary no-token behaviour is removed entirely: no flag, no bypass.

Out of scope: any change to the document use cases, domain, ports, adapters (`DocumentClient`), upload limits or error
codes; user-facing document reads; per-case ownership of documents.

## Layers touched

No domain, application or port change. Everything is security wiring, contract and docs.

Changed:

- `src/main/kotlin/mystery/game/backend/shared/security/ScopeRules.kt`: add `private const val CATALOGUE_DOCUMENTS_PATH = "$CATALOGUE_CASES_PATH/*/documents"` and two rules
  `ScopeRule(HttpMethod.POST, ..., "documents:store", setOf(Caller.ADMIN))` and `ScopeRule(HttpMethod.DELETE, ..., "documents:delete", setOf(Caller.ADMIN))`.
  `ADMIN_SCOPE_RULES` then makes `AdminTokenRequestMatcher` and `CatalogueAdminSecurityConfiguration` route and authorize them with no further change.
- `src/main/kotlin/mystery/game/backend/shared/security/SecurityConfiguration.kt`: delete the two `permitAll` lines (106-107) and the `CASE_DOCUMENTS_PATH` constant (135) if nothing else uses it.
- `src/main/resources/static/openapi.yaml` (first, before the code): on `storeDocument` and `deleteDocument` replace `security: []` with `security: [bearerAuth: []]`,
  add `x-callers: [admin]` and `x-required-scopes: [documents:store | documents:delete]`, remove the "Temporary, for development only / needs no access token / anyone can upload" wording,
  and add `401` (`UNAUTHORIZED`) and `403` (`FORBIDDEN`) responses reusing the `ErrorResponse` shape the catalogue admin operations already declare.
- `src/main/resources/requests/cases/catalogue/store-document.http` and `delete-document.http`: send the admin Bearer token from `http-client.private.env.json` (never the shared file), as `create-catalogue-case` does.
- `CLAUDE.md`: remove the `POST`/`DELETE .../documents` "temporary, for development only" exception from the "no open flags" sentence; "Nineteen operations" becomes "Twenty-one"; add `documents:store` and `documents:delete` to the admin-only list next to the catalogue scopes.

## New or changed ports and Fakes

None.

## Tests (order for `/implement-feature`)

1. Application behavior tests: none, behavior unchanged. `StoreDocumentTest` and `DeleteDocumentTest` stay as they are.
2. Contract and rules tests, red first: `OpenApiScopesTest` must fail until `ScopeRules.kt` and `openapi.yaml` agree on the two new scopes and on `x-callers: [admin]`.
3. Controller tests (`src/integrationTest`, WebFlux slice):
   - Replace `DocumentRoutesSecurityTest` (it asserts the anonymous behaviour). New `DocumentRoutesSecurityTest`, in the style of `CatalogueAdminSecurityTest` (WireMock JWKS, `SecurityConfiguration` and `CatalogueAdminSecurityConfiguration` imported), for both POST and DELETE:
     - admin token with the right scope: `204`;
     - no token: `401`; invalid or expired token: `401`;
     - admin token without the scope (the other document scope only): `403`;
     - user token, even with `documents:store` in `permissions`: `403`;
     - other methods on the route (`GET`, `PUT`) still `401`.
   - `StoreDocumentControllerTest` and `DeleteDocumentControllerTest` keep their payload and error scenarios; add the admin token to their requests if their base class now enforces security.
4. Adapter integration tests: none, no adapter changes.
5. E2E (`StoreAndDeleteDocumentE2ETest`): rename "without a token" in the test name, call store and delete with `clientAuthenticatedAsAdmin()`; keep the happy-path journey only (the 401/403 cases live in the controller tests).

## Risks

- **Operational prerequisite (Auth0):** create `documents:store` and `documents:delete` as permissions on the API and grant them to the admin M2M application before deploying. Without that every store/delete is `403` in production. This is not code and cannot be verified here.
- **Breaking API change:** any tool or script that uploads documents anonymously (including the frontend, if it ever used it) gets `401`. The route was documented as temporary, so the blast radius should be dev tooling only; the `.http` files are updated.
- **Security:** closes an unauthenticated 25 MB upload and delete of case media. The admin chain only matches when the `azp` equals the admin client id, so an admin token cannot reach other routes (existing rule, unchanged).
- **Chain ordering:** the routes must reach the admin chain only through `ADMIN_SCOPE_RULES`; if they were also left in the user chain's `permitAll`, anonymous access would silently survive. The `permitAll` removal and the no-token `401` test cover this.
- Multipart limits (`DocumentMultipartLimits`) now run after authentication in the filter chain order: confirm an oversized unauthenticated upload is rejected `401` before the body is buffered (observe in the security test).

## Acceptance criteria

- [ ] `POST` and `DELETE .../documents` without a token answer `401`; with a user token `403`; with an admin token lacking the scope `403`; with an admin token holding the scope `204`.
- [ ] `ScopeRules.kt` and `openapi.yaml` list `documents:store` and `documents:delete` as admin-only and `OpenApiScopesTest` passes.
- [ ] No `permitAll` and no `security: []` remain for the documents routes; no "temporary, for development only" wording remains in `openapi.yaml` or `CLAUDE.md`.
- [ ] The `.http` requests for documents use the admin Bearer token from the private env file.
- [ ] `./gradlew test`, `./gradlew integrationTest` and `./gradlew e2eTest` pass; `/verify full` and the `architecture-reviewer` agent report clean.

## Open questions

- Is the admin M2M application already allowed to be granted new permissions on the API, and who creates the two permissions in Auth0 before the release? (Does not change the code, changes the rollout order.)
