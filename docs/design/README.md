# Design docs

Every design change to DeckBox is written up, reviewed and approved here before anyone implements it.

## What needs a design doc

A change needs one if it does any of these:

- changes the domain model, the database schema or the shape of data crossing a module boundary;
- adds or changes an external dependency the app talks to (an API, a backend, a paid service);
- introduces an architecture or convention that Campfire does not already use;
- changes user-facing behaviour, navigation or visual design;
- adds, removes or parks a feature.

### Exempt

Three kinds of change need no design doc:

1. **Mechanical Campfire-parity work** that does not change behaviour. Examples: version bumps, replacing kotlin-inject with Metro, renaming `public` modules to `api`, moving to ktlint, adding tests for existing behaviour.
2. **Plain bug fixes**: making the code do what it was already meant to do.
3. **Changes the maintainer has already decided** and recorded under Decisions in `docs/roadmap.md`. Examples: parking tournaments and playtest, dropped targets, dropped buy links, and in Phase 1, desktop database persistence and the desktop sharing fix.

**Not exempt: the Settings rebuild.** The decision to rebuild it is recorded, but what it becomes is user-facing UI and needs a design.

If you are unsure whether a change is exempt, treat it as a design change and ask on the tracking issue (#388).

## Process

1. **Draft.** Copy the template below to `docs/design/NNNN-short-title.md`, using the next free number. Open a pull request against `modern` containing only the design doc (and mockups, for UI designs). Label it `design-review` and `modernization`.
2. **Agent critique.** An agent that did not write the doc reviews it cold and posts its critique as a comment on the PR. It should check the proposal against the research in `docs/research/`, look for unstated assumptions and missing alternatives, and say what it would change.
3. **Revise.** The author answers each point, either by changing the doc or by explaining why not.
4. **Approval.** The maintainer reviews and approves. Only the maintainer's approval counts; an agent's approval does not.
5. **Merge.** After the maintainer's approval, and before the merge, the PR author sets Status to Accepted in the doc and in the index below as the last commit, and the PR is merged. An agent spawned for the workstream does this only when the coordinator tells it the maintainer has approved the design, and never merges the PR itself. A design PR is never merged before that approval. Implementation issues may then be filed and labelled `ready-for-agent`.

No implementation of a design starts before step 5. Throwaway prototypes that inform a design are fine, as long as they are not merged.

## After acceptance

- If implementation shows the design is wrong, stop and open a PR that amends the doc. Do not quietly diverge from it.
- A design that replaces an earlier one sets the earlier doc's status to "Superseded by NNNN".
- Typo-level errata in an accepted design, which do not change its meaning, may be fixed as mechanical changes after agent review. Anything that changes meaning still needs the maintainer's approval.

## Index

| No. | Title | Status |
|---|---|---|
| [0001](0001-multi-game-card-model.md) | Multi-game card model and schema | Accepted (2026-12-29), PR #389. Amendment 1 accepted (2026-12-29), PR #471. Amendment 2 accepted (2026-12-29), PR #510. Amendment 3 accepted (2026-12-29), PR #513. Amendment 4 accepted (2026-12-30), PR #525. Amendment 5 accepted (2026-12-30), PR #533. Amendment 6 accepted (2027-01-01), PR #628. Amendment 7 accepted (2027-01-02), PR #648 |
| [0002](0002-scrydex-access-and-proxy.md) | Scrydex access and backend | Accepted (2026-12-29), PR #390. Amendment 1 accepted (2026-12-29), PR #471. Amendment 2 accepted (2026-12-29), PR #510. Amendment 3 accepted (2026-12-29), PR #513. Amendment 4 accepted (2026-12-30), PR #525. Amendment 5 accepted (2026-12-30), PR #533. Amendment 6 accepted (2027-01-01), PR #628. Amendment 7 accepted (2027-01-02), PR #648. Amendment 8 accepted (2027-01-02), PR #PRNUM |
| 0003 (provisional) | Accounts, entitlements and monetization | Planned. Direction is recorded in `docs/roadmap.md`; not yet drafted |
| [0004](0004-pricing-ui.md) | Pricing UI for the switch-over | Accepted (2026-12-29) as the switch-over minimum, PR #468. The deferred parts await a Phase 5 pricing design. Amendment 1 accepted (2026-12-29), PR #510. Amendment 2 accepted (2026-12-29), PR #513. Amendment 3 accepted (2026-12-31), PR #596. Amendment 4 accepted (2027-01-01), PR #628. Amendment 5 accepted (2027-01-02), PR #648 |
| [0005](0005-settings.md) | Settings rebuild | Accepted (2026-12-29), PR #467. Amendment 1 accepted (2026-12-29), PR #510. Amendment 2 accepted (2026-12-30), PR #533. Amendment 3 accepted (2026-12-31), PR #601. Amendment 4 accepted (2027-01-01), PR #628. Amendment 5 accepted (2027-01-02), PR #648. Amendment 6 accepted (2027-01-02), PR #PRNUM |
| [0006](0006-multi-game-ux.md) | Multi-game UX | Accepted (2026-12-29), PR #466. Amendment 1 accepted (2026-12-29), PR #510. Amendment 2 accepted (2026-12-30), PR #525. Amendment 3 accepted (2026-12-31), PR #567. Amendment 4 accepted (2027-01-01), PR #628. Amendment 5 accepted (2027-01-01), PR #643. Amendment 6 accepted (2027-01-02), PR #648. Amendment 7 accepted (2027-01-02), PR #PRNUM |
| [0007](0007-export-file-format.md) | Export file format, and what "Delete my data" removes | Accepted (2026-12-30), PR #533 |
| [Switch-over scope](switch-over-scope.md) | UI and settings work the Phase 3 switch-over (#440) needs, across 0004, 0005 and 0006 | Accepted (2026-12-29), PR #466 |

Planned, not yet started: product scope.

Maintainer decisions that designs must follow are recorded in `docs/roadmap.md`. A design that needs to depart from one says so under Open questions.

## Template

```markdown
# NNNN: Title

## Status

Draft | In review | Accepted | Superseded by NNNN

Author, date, and a link to the PR.

## Context

What exists today and why it needs to change. Link to the relevant research in `docs/research/` instead of repeating it. State which facts are verified and which are assumed.

## Goals and non-goals

What this design must achieve, and what it deliberately leaves out.

## Proposal

The design, specific enough to implement from: types, schema, module placement, API shapes, and for UI designs, mockups. Use the vocabulary in `CONTEXT.md`.

## Alternatives considered

Each serious alternative, and why it was not chosen.

## Open questions

Anything the reviewer needs to decide, and anything that can only be settled by testing. Empty when the doc is accepted.

## Rollout

The order of implementation, how it is split into issues, what is tested, and how to back out.
```
