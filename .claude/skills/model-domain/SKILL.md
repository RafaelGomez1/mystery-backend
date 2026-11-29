---
name: model-domain
description: Read-only DDD modeling of a feature (aggregates, value objects, invariants, events, use cases, ports). Use when behavior or business rules are being designed, before implementation.
argument-hint: <feature or behavior>
---

Model: $ARGUMENTS

Read-only. Delegate to the `domain-modeler` agent with the request and any relevant existing
files, then present its model to the user. Highlight invariants and open questions.
Do not write code. If the model implies new ports, list the Fake and contract test each needs.
