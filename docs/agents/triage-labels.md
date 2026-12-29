# Triage labels

Agent skills speak in terms of five canonical triage roles. This table maps those roles to the label strings in this repo's issue tracker.

| Role | Label in our tracker | Meaning |
|---|---|---|
| `needs-triage` | `needs-triage` | A maintainer needs to evaluate this issue |
| `needs-info` | `needs-info` | Waiting on the reporter for more information |
| `ready-for-agent` | `ready-for-agent` | Fully specified; an agent can pick it up without asking questions |
| `ready-for-human` | `ready-for-human` | Needs a human to implement or decide |
| `wontfix` | `wontfix` | Will not be actioned |

When a skill mentions a role, use the label string from this table.

## Workstream labels

| Label | Applied to | Meaning |
|---|---|---|
| `modernization` | Issues and PRs | Part of the modernization and Scrydex migration workstream (#388) |
| `design-review` | PRs | A design doc awaiting or undergoing review. See `docs/design/README.md` |

## Rules for `ready-for-agent`

Apply it only when all of these hold:

- the issue states what done looks like and how to verify it;
- every issue it is blocked by is closed;
- it involves no design change, or the design doc covering it has been merged.

An issue that needs a product decision, a credential or a paid account gets `ready-for-human`.

## Other labels

`bug`, `enhancement`, `feature`, `design`, `missing card`, `RC`, `renovate` and GitHub's defaults predate the workstream. Leave them as they are.
