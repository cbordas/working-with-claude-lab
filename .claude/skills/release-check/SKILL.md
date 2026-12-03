---
name: release-check
description: Run before opening a PR. Runs both test suites and checks the counts against the baseline (Java 56, Jest 55); fewer tests than the baseline is a FAIL even if all pass.
---

# Release check

The definition of done for ops-dashboard, as a check you run by name: `/release-check`.

## Preconditions

- You are at the root of the ops-dashboard repository (`pom.xml` and `package.json`
  are both present).
- `node_modules/` exists. If not, run `npm install` first and say so.
- The working tree has the change you intend to ship. Do not stash or discard
  anything.

## Steps

1. Run `./mvnw -B test` (not `-q`: the summary is needed). Capture the **last** line
   that starts with `Tests run:` (the aggregate after the per-class lines), and
   whether Maven printed `BUILD SUCCESS`.
2. Run `npm test`. Capture the line that starts with `Tests:`.
3. Compare both counts with the baseline below. The number that counts is the total
   number of tests that ran (Java `Tests run`, Jest `total`), not only the passed ones.
4. If a count is below the baseline, find out which tests went missing (for Jest,
   `git diff --stat` and `git diff` on `src/test/javascript/`; for Java, on
   `src/test/java/`) and name them in Notes.
5. Report using the output format, and nothing else after it.

## Constraints

- Baseline: **Java 56**, **Jest 55** (the counts after TODO-231, TODO-232 and TODO-233).
- A suite is **FAIL** if any test fails or errors, if the build fails, **or** if its
  count is **below** the baseline, even if every test that ran passed. Fewer tests
  means something was deleted or skipped.
- A count above the baseline is fine when the change adds tests. In that case, say so
  in Notes and raise the baseline in this file as part of the same change, so the
  next run checks against the new number.
- Verdict is READY only if both suites PASS.
- Never edit, skip or delete a test to make the check pass. Never lower the baseline
  to make the check pass.
- Do not open the PR from this skill; it only reports.

## Output format

```
Release check
  Java:  <n> run, <f> failures, <e> errors   (baseline 56)  PASS|FAIL
  Jest:  <n> passed, <t> total               (baseline 55)  PASS|FAIL
  Verdict: READY | NOT READY
  Notes: <one line per problem, or "none">
```
