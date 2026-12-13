---
name: implement-feature
description: Test-first implementation of a backend feature in vertical slices, looping through review and verify until the change is clean. Invoke explicitly with /implement-feature.
argument-hint: <plan file under docs/plans | feature request>
disable-model-invocation: true
---

Implement: $ARGUMENTS

## Input

If the argument is a plan file (`docs/plans/*.md`, written by `/grill-me`), read it: it is the contract (scope, ports,
tests, acceptance criteria). Otherwise use the plan from this conversation. With no plan at all and domain behavior
involved, run the `model-domain` skill first and settle its open questions with the user.

Read `CLAUDE.md` and `.claude/rules/*.md`. Load the focused skill for each layer as you reach it (`domain-patterns`,
`testing-with-fakes`, `test-mothers`, `web-api`, `controller-testing`, `mongo-persistence`, `outbound-client`,
`adapter-testing`, `e2e-testing`). Make the smallest change that satisfies the plan.

## Build test-first, one vertical slice at a time

Red before green: write one failing test at its seam, run it, and see it fail for the right reason; then write only
enough production code to make it pass; then the next test. Never write all the tests first, never write production
code no failing test asks for, never anticipate a later test. The seams are fixed (`.claude/rules/testing.md`):

1. **Use cases.** For each behavior in the plan (happy path, each rejection, idempotency, events, failure paths):
   a failing application test through the command/query handler with Fakes and mothers, then the smallest domain and
   application change (value objects, aggregate behavior, events, sealed exception, handler, use case, port). Add a
   Fake or mother the first time a test needs it.
2. **REST operations.** For each operation: `openapi.yaml` first and `./gradlew openApiGenerate`, then a failing
   controller test (strict happy path, then each error condition), then the controller, mapper and exception handler mapping.
3. **Adapters.** For each driven adapter: a failing Testcontainers or WireMock test through the port, then the adapter,
   then the wiring in `<Module>Dependencies`.
4. **E2E.** One happy-path journey per new client-facing endpoint.

After each slice run the targeted tests (`./gradlew test --tests '<pattern>'`, or `integrationTest --tests` for slices 2 and 3).
When a test fails unexpectedly, use the `systematic-debugging` skill before changing code.

## Loop until clean

1. Run the `verify` skill with `full` (static checks, `test`, `integrationTest`, `e2eTest`). Fix every failure.
2. Spawn the `architecture-reviewer` agent with the full diff (`git diff`, `git status --short` and the untracked files;
   it cannot see this conversation). Verify each finding against the code. Fix every blocker and major, and each other
   minor that is cheap. Do not act on **refactor candidates**: collect them for the report.
3. If anything changed, run `verify full` again, and the reviewer a second time if a blocker or major was fixed.
   At most 2 review passes; whatever is still open after the second goes to the user.

**Done** only when all of these hold, each read from real output:
- the reviewer reports no blocker and no major;
- `verify full` is green;
- every acceptance criterion in the plan is checked off.

## Stop and ask instead of continuing when

- a fix needs a decision the plan does not cover (a new or changed port, an API contract change, a different aggregate
  boundary, a new dependency);
- the same check still fails after `systematic-debugging` and 3 fix attempts;
- Docker or a Gradle task is unavailable.

Report what is red and why. Never weaken, skip or delete a test to get green.

## Final report

- What changed (paths) and the acceptance criteria, each checked off with the command that proves it.
- What ran and the result; what could not run and why.
- Minor findings left open.
- **Refactor candidates** from the review (location and the suggested refactor), for the user to accept or not in a later prompt.

A person reviews and merges; never commit, push or merge unless asked.
