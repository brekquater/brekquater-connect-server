# Security policy

## Reporting a vulnerability

Please report vulnerabilities privately. Do not open a public issue.

- Preferred: use GitHub's [private vulnerability reporting](https://github.com/brekquater/brekquater-connect-server/security/advisories/new) for this repository.
- Alternative: email `security@brekquater.com`.

Include the affected version, what an attacker could do, and steps to reproduce. Please do not include real secrets or production data.

We aim to acknowledge a report within 5 working days. We will keep you informed while we work on a fix, and we will credit you in the release notes unless you ask us not to.

## Supported versions

Security fixes go into the latest `0.x` release.

## What this library does to stay safe

- A token is accepted only if it follows every rule in [the contract](contract/README.md). Only RS256 and ES256 signatures count.
- An application does not start without a trusted issuer, or with an issuer but no audience.
- Without a security configuration of its own, an application needs a token on every path except its `public-paths`.
- The application's own token goes only to the addresses listed under `calls`.
- A refusal never says which rule failed.
- The library collects no telemetry. It calls only the issuers and the token endpoint you configure.

A deviation from any of these is a vulnerability. Please report it.
