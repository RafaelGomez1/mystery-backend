---
name: review
description: Read-only adversarial review of the working tree or a diff against a base ref. Invoke explicitly with /review.
argument-hint: [base ref]
disable-model-invocation: true
---

Review: ${ARGUMENTS:-working tree}

Read-only. Do not edit files.

1. Collect the diff: with a base ref run `git diff <ref>...HEAD` and `git status --short`; otherwise `git diff` and `git status --short`.
2. Delegate to the `architecture-reviewer` agent and pass it the diff and changed file list (it cannot see this conversation).
3. Verify each finding yourself against the code before reporting it; drop anything you cannot confirm.
4. Report findings ranked blocker, major, minor with file:line and a concrete failure scenario, then the refactor
   candidates separately (the user decides whether to do them). State what was and was not checked. Do not run the build; suggest `/verify` if tests are needed.
