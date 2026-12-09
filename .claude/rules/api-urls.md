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
2. **Module next.** The segment after `/api` is the module the endpoint belongs to, as a plural noun (`investigations`); the one exception is `catalogue`, an uncountable noun (`/v1/api/catalogue/cases`).
   The sub-module or feature follows (`members`, `events`), then the resource ids and deeper sub-resources.
3. **Nouns, plus one trailing verb.** Every segment is a noun (collections plural, an action named as a noun:
   `POST .../invite-code`, `POST .../members/lead`), with one exception: the **last** segment may be a verb when the
   operation is an action on the resource named just before it, written in the imperative as a single lowercase word
   (`POST /v1/api/investigations/{investigationId}/stages/{stageId}/hints/{hintId}/reveal`). The verb is never
   followed by anything, never replaces a resource that the HTTP method already expresses (`create`, `get`, `list`,
   `search`, `update`, `delete`, `remove` stay out: use `POST`/`GET`/`PUT`/`PATCH`/`DELETE` on the noun), and never
   appears in the middle of a path. Segments are lowercase kebab-case. This governs URLs only: operation ids, tags and
   package names (`registerDisplay`, `rest/issueinvite`) stay verb-based. `OpenApiPathsTest` enforces the prefix, the
   kebab-case shape and a deny-list of common verbs in non-final segments (it allows a final verb that is not one of the
   method verbs listed above); the list is best effort, so a review still has to judge new segments.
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
