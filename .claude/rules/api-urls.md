---
paths:
  - "src/main/**"
  - "src/test/**"
  - "src/integrationTest/**"
  - "src/e2eTest/**"
---

# API URL rules

`openapi.yaml` is the source of truth for every URL. These rules apply to each path in it, to every hard-coded path
in `SecurityConfiguration`, and to the literal URLs in tests and `.http` files.

## Shape

```
/v{n}/api/<module>/{id}/<sub-resource>[/{id}...]
```

Example: `/v1/api/investigations/{investigationId}/members/{memberId}`.

1. **Version first.** Every endpoint starts with `/v{n}/api/`, beginning with `/v1`. Write the prefix literally in each
   `openapi.yaml` path. Do not add it with a Spring path prefix, and do not rely on the spec's `servers` base path.
2. **Module next.** The segment after `/api` is the module the endpoint belongs to, as a plural noun (`investigations`).
   The sub-module or feature follows (`members`, `events`), then the resource ids and deeper sub-resources.
3. **Nouns only.** No verbs in a path (`create`, `register`, `issue`, `search`, `list`, `start`, `remove`, `get`...).
   The HTTP method is the verb; an action is a noun the method acts on (`POST .../invite-code`, `GET .../events/history`).
   Segments are lowercase kebab-case; collections are plural. This governs URLs only: operation ids, tags and
   package names (`registerDisplay`, `rest/issueinvite`) stay verb-based. `OpenApiPathsTest` enforces the prefix, the
   kebab-case shape and a deny-list of common verbs; the list is best effort, so a review still has to judge new segments.
4. **No access keywords.** `public`, `internal`, `admin` or `private` never appear in a path. Who may call an endpoint is
   decided by `SecurityConfiguration`, not by the URL.
5. **Parameters.** Path parameters are `{camelCase}` and name what they identify (`{investigationId}`); ids are UUIDs
   validated by the domain. Query parameters are camelCase. No trailing slash. Paths are lowercase.
6. **Not versioned:** the API docs only (`/scalar`, `/scalar/**`, `/openapi.yaml`). Any other unversioned path (for
   example an operational endpoint) needs an explicit entry here first.

## Versions

- A version only grows: new endpoints, new optional request fields, new response fields, new error codes. Anything
  that breaks an existing client (removing or renaming a path, field or code, tightening validation, changing a status)
  is a new version: add the operation under `/v{n+1}/api/...` with its own operation id and tag (`createInvestigationV2`),
  keep the old one until it is retired, and say so in the spec description.
- Where the controllers of a second version live is decided when the first one is written.

## Docs grouping (Scalar)

- Every operation keeps its own single tag, named after the operation, so the generator emits one interface and one
  controller per operation.
- Scalar's sidebar is grouped by module with the top-level `x-tagGroups` in `openapi.yaml`. A group is named after the
  module in plural (`Investigations`, `Members`, `Events`), the same word as the URL's module segment, and lists the
  operation tags that belong to it.
- A new operation therefore needs three things in the spec: its tag, a `tags:` entry with an `x-displayName` and a
  `description`, and a place in exactly one group. `OpenApiTagGroupsTest` fails otherwise. It also pins the group
  names and their order, so adding a new module group means editing that test as well.
- The generator ignores `tags:` metadata and `x-tagGroups`, so none of this changes the generated code.

## In code and tests

- `SecurityConfiguration` builds every path from one `API_PREFIX` constant (`/v1/api`); bumping a version never means
  hunting for string literals.
- Tests keep the full literal URL, so the contract is asserted as written.
- Every new or changed path needs the matching `openapi.yaml` entry first (see `web-api`).
