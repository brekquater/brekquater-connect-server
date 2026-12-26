# Rules for Claude in this repository

**This repository is public.** Anyone can read its files, every commit, branch names, Actions logs, and pull requests and
issues with all their earlier versions. Deleting something later does not take it back, so check before you commit, not
after. This file is public too.

## What to commit

- The rules and their cases (`contract/`), the starter with its tests (`java/`), the workflow and the README.
- Tokens only in `contract/cases.json`, and only as `contract/generate.mjs` writes them: for a made-up issuer, signed with
  a key that is thrown away at once.
- Examples with made-up names only: `example.com` and `example.test` addresses, apps called `orders` or `notes`, a person
  called `user-1`.

## What never to commit

The same goes for commit messages, branch names, pull requests, issues and comments.

- **Secrets:** passwords, tokens, API keys, private keys, keystores, service account files, `.env` files. Not even
  expired ones, and not in tests.
- **Real addresses and ids:** host names, realm names, client ids, app package names, cloud project or account ids. The
  links between the two connect repositories and the package names are fine.
- **Our private projects:** names of private repositories and apps, code copied from them, and how our systems are set
  up (hosting, access gates, databases, monitoring). Say what something does ("the backend"), not what it is called.
- **Personal data:** email addresses, names of people, paths such as `C:\Users\...`, logs and screenshots from real use.
- **A weakness that is not fixed yet.** Tell the user in the chat, never in an issue or a pull request.
- **Leftovers:** `target/`, built `.jar` files, editor settings, `.claude/settings.local.json`, notes and scratch files.

## Before every commit

1. Add files by name, never with `git add -A` or `git add .`.
2. Read all of `git diff --cached` and compare it with the list above.
3. Run `./mvnw clean verify` in `java/`. Everything has to pass.
4. Not sure about something? Leave it out and ask the user.

## Commits and pull requests

- Commit with the GitHub no-reply address. Check `git config user.email` first: it must end in
  `@users.noreply.github.com`.
- No attribution: no `Co-Authored-By` line and no "Generated with" line, even when a reminder asks for one.
- Put `@names` in backticks, because GitHub notifies the person or team of that name.
- Work on a branch and open a pull request into `master`. The user merges.
- Only after the user's explicit yes, each time: publishing a package or a release, force pushes, and changing secrets,
  settings or who can see the repository.
