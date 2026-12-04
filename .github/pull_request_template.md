<!--
Title: use Conventional Commits, e.g. "fix(backend): reject capacity below registrations".
It becomes the squash commit on Initial, and the "PR title" check enforces it.
-->

## What and why

<!-- What does this change, and what problem does it solve? Link the roadmap item or issue. -->

## How it was tested

<!-- Tests added or changed, and anything checked by hand (screens, API calls). -->

## Checklist

- [ ] Tests cover the change, and CI is green (tests, lint, build, coverage floors)
- [ ] Database changes are a new Flyway migration (`V<n>__...sql`), not an edit to an old one
- [ ] New config or env vars are documented in the README and the matching `.env.example` (`backend/` or `frontend/`)
- [ ] No secrets, credentials or personal data in the diff
