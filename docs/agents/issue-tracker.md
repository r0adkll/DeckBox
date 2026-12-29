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

- **Tracking issue**: [#388](https://github.com/r0adkll/DeckBox/issues/388) holds the goals, decisions and phase checklist. `docs/roadmap.md` mirrors it.
- **Every workstream issue and PR carries the `modernization` label.**
- **Phase 1** is tracked in [#417](https://github.com/r0adkll/DeckBox/issues/417), with tasks #392 to #416.
- **Tasks** are one issue each, with `Part of #<phase issue>` (or `Part of #388`) at the top of the body. A task an agent can pick up without further questions gets `ready-for-agent`. See `triage-labels.md`.
- **Blocking**: put `Blocked by: #<n>, #<n>` at the top of the body. A task is unblocked when every blocker is closed.
- **Claiming**: assign the issue (`gh issue edit <n> --add-assignee @me`) before starting, so two agents do not take the same task.
- **Design docs** are pull requests labelled `design-review`, not issues. See `docs/design/README.md`.

## Pull requests

- The base branch is `modern`.
- Reference the issue the PR resolves (`Closes #<n>`) or belongs to (`Part of #388`).
- No `Co-Authored-By` trailers on commits and no "Generated with" line in the description.
- **Merging**: the coordinating agent may merge a mechanical PR once CI is green and an agent that did not write it has reviewed it. Design doc PRs (`design-review`) are merged only by the maintainer.
- Renovate opens dependency PRs. The stale ones that predated the workstream were closed on 2026-12-29, since the coordinated toolchain upgrade supersedes them. Leave new Renovate PRs alone unless a task says otherwise.

## Pull requests as a triage surface

**PRs as a request surface: no.**

## When a skill says "publish to the issue tracker"

Create a GitHub issue.

## When a skill says "fetch the relevant ticket"

Run `gh issue view <number> --comments`.
