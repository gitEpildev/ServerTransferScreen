# Contributing to ServerTransferScreen

Clear reports and small, verifiable changes are welcome. Include your ServerTransferScreen, Minecraft, Java, backend and proxy versions, then describe what starts the transfer, the expected text and the observed result. Explain whether the journey crosses worlds, backends or proxy connections. Replace private addresses, forwarding secrets and player information with examples.

[Security reporting](SECURITY.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Licence](LICENSE)

## Project layout

| Area | Location |
| --- | --- |
| Configuration, text components and session protocol | [Shared code](src/main/java/gitepildev/uk/epildevconnect/transferscreen/common/) |
| Bukkit lifecycle, world events and commands | [Backend code](src/main/java/gitepildev/uk/epildevconnect/transferscreen/bukkit/) |
| Velocity lifecycle, routing observations and commands | [Proxy code](src/main/java/gitepildev/uk/epildevconnect/transferscreen/velocity/) |
| Default YAML and Bukkit metadata | [Resources](src/main/resources/) |
| Regression tests | [Java tests](src/test/java/) |
| Real servers and headless player fixtures | [Runtime tests](src/test/runtime/) |
| Build, compatibility and release gates | [GitHub Actions](.github/workflows/) |

One Maven project produces two separate JARs. Keep platform APIs out of shared code and preserve the existing namespace and author attribution.

Use short `//` comments in Java and JavaScript. Avoid block comments and Javadoc. Explain intent only where the code needs it. YAML, Python and shell files retain their required `#` syntax. Keep licence and author attribution intact.

## Making a change

1. Work on the current version branch for maintainer changes (`v1.0.0` for this release). For an external contribution, create a branch in your fork and target the upstream version branch. Describe the observable change.
2. Preserve existing YAML values and schema compatibility. Validate new settings before applying them.
3. Keep management commands administrator-only. Exercise an ordinary player and an authorised administrator.
4. Keep Bukkit work on the server thread and use Velocity's asynchronous event and scheduling APIs. Never block the proxy event loop.
5. Preserve session validation, bounded payloads, task cleanup and the existing routing/kick decisions.
6. Update the relevant guide and `CHANGELOG.md`. Use British English and hyphens or commas rather than em dashes in authored prose.

## Running checks

Use Java 21 or Java 25 and Maven:

```sh
mvn -B -ntp clean verify
python3 src/test/runtime/verify_artifacts.py
npm ci --prefix src/test/runtime --ignore-scripts --no-audit --no-fund
python3 src/test/runtime/runtime.py network --directory target/network-test
```

The network fixture runs on Java 25 and uses Node.js and Python 3. It binds to loopback, downloads checksum-pinned test servers and creates disposable worlds. Use a fresh output directory on each run. Do not copy its offline authentication configuration to a public server. SQL and Redis are not required by this plugin.

GitHub Actions additionally tests the supported server releases on their matching Java versions. Report which checks you actually ran. A sent packet is not proof that every graphical client rendered it. See [verification](docs/verification.md) and [architecture](docs/architecture.md).

See [release preparation](docs/releases.md) for the dated changelog format, version synchronisation and publishing gates.

## Pull requests

Explain the problem, resulting behaviour, checks and any migration requirement. Include focused log excerpts or screenshots where they help. Never commit JARs, generated worlds, secrets or production configuration. Keep unrelated refactors separate so reviewers can assess the change.
