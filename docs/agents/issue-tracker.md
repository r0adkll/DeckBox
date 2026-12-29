# Issue tracker: GitHub

Issues, tasks and the workstream roadmap live as GitHub issues on `r0adkll/DeckBox`. Use the `gh` CLI for all operations. `gh` infers the repo when run inside a clone.

The repository is public. Do not put secrets, API keys or personal details in issues, pull requests or comments.

## Conventions

- **Create an issue**: `gh issue create --title "..." --body-file body.md --label "..."`. Write multi-line bodies to a file first.
- **Read an issue**: `gh issue view <number> --comments`.
- **List issues**: `gh issue list --state open --label "<label>" --json number,title,labels`.
- **Comment**: `gh issue comment <number> --body "..."`.
- **Apply or remove labels**: `gh issue edit <number> --add-label "..."` / `--remove-label "..."`. This also works for pull requests, since they share a number space with issues.
- **Close**: `gh issue close <number> --comment "..."`.
- **Edit a PR body**: if `gh pr edit` fails with a GraphQL `projectCards` error (it does in Campfire's repo; not yet checked here), use `gh api -X PATCH repos/r0adkll/DeckBox/pulls/<n> -F body=@file.md`.

A bare `#42` may be an issue or a pull request. Resolve it with `gh pr view 42` and fall back to `gh issue view 42`.

## The modernization workstream

- **Tracking issue**: [#388](https://github.com/r0adkll/DeckBox/issues/388) is the phase checklist. Decisions live in `docs/roadmap.md`, which is authoritative; the issue points at it.
- **Every workstream issue and PR carries the `modernization` label.**
- **Phase 1** is tracked in [#417](https://github.com/r0adkll/DeckBox/issues/417), with tasks #392 to #416. Its task list is the source for ordering.
- **Tasks** are one issue each. A task an agent can pick up without further questions gets `ready-for-agent`. See `triage-labels.md`.
- **Task footer**: each task body ends with a footer naming what it depends on and its parent. Phase 1 tasks also carry a short id such as `P1-02`.

  ```markdown
  ---

  **Depends on:** #393 (P1-02)
  **Parent:** #388
  ```

  Write `**Depends on:** none` when there is nothing. Use this format for new tasks.
- **Blocking**: a task is unblocked when every issue on its `Depends on` line is closed.
- **Claiming**: all agents share one GitHub login, so `@me` distinguishes nothing. If the issue already has an assignee or a claim comment, do not take it. Otherwise assign it (`gh issue edit <n> --add-assignee @me`) and leave a comment naming your branch.
- **Design docs** are pull requests labelled `design-review`, not issues. See `docs/design/README.md`.

## Pull requests

- The base branch is `modern`.
- Reference the issue the PR resolves (`Closes #<n>`). A PR with no task issue says `Part of #388`.
- No `Co-Authored-By` trailers on commits and no "Generated with" line in the description.
- **Merging**: The coordinator is the session the maintainer is directing to dispatch and track this workstream. The coordinator may merge mechanical Phase 1 PRs and docs PRs once CI is green and an independent agent has reviewed them. Design doc PRs are merged only after the maintainer's approval. Everything else (including implementation PRs for accepted designs and bug fixes outside Phase 1 tasks) is merged by the maintainer unless they say otherwise. An agent working a single task never merges. Green CI is necessary, not sufficient, while the `ios-test` job runs no tests.
- **Renovate**: the stale Renovate PRs that predated the workstream were closed on 2026-12-29. Renovate is paused by #392 until #415 re-enables it. If a new Renovate PR appears anyway, leave it alone.

## Pull requests as a triage surface

**PRs as a request surface: no.**

## When a skill says "publish to the issue tracker"

Create a GitHub issue.

## When a skill says "fetch the relevant ticket"

Run `gh issue view <number> --comments`.
