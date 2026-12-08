---
name: grill-me
description: Read-only interview that settles the design of a backend feature, then produces the plan. Invoke explicitly with /grill-me.
argument-hint: <feature request>
disable-model-invocation: true
---

Grill and plan: $ARGUMENTS

Read-only. Do not edit files or run builds.

1. Read `CLAUDE.md`, `.claude/rules/architecture.md`, `.claude/rules/testing.md` and the code of the affected context.
2. If the request touches domain behavior, delegate to the `domain-modeler` agent and include its model.
3. Call the Skill tool with "grilling" on the request and the open questions of the model. Look up facts in the
   code yourself; ask the user only for decisions.
4. Once the user confirms a shared understanding, produce the plan in the format of step 3 of
   `.claude/skills/plan-feature/SKILL.md` (Goal, Layers touched, Ports and Fakes, Tests, Risks, Acceptance criteria,
   remaining Open questions).
