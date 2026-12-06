# Verification and compatibility

The ServerTransferScreen 1.0.0 test suite checks the two distributions, server startup and the messages received by headless players.

## Build and regression checks

`mvn -B -ntp clean verify` builds the two platform distributions and runs the Java regression suite on the selected JDK. The CI matrix repeats the build on Java 21 and Java 25. Coverage includes configuration validation and reload retention, safe literal placeholders, bridge bounds and stale sessions, transfer lifecycle and failure handling, management permissions, world-change grace periods, all six language profiles, translation fallback and preservation of existing custom messages.

`python3 src/test/runtime/verify_artifacts.py` verifies that the packaged descriptors identify author `GitEpildev`, version `1.0.0` and the namespace `gitepildev.uk.epildevconnect.transferscreen`. It checks platform separation, bundled YAML, Java 21 bytecode and Bukkit's administrator permission with operator access by default. Neither JAR bundles the server API.

## Runtime matrix

The [runtime inventory](../src/test/runtime/compatibility.json) records the source revisions, server JAR hashes and Java versions. Pins are independently checked before use. Historical snapshot builds are isolated test fixtures, not recommendations for a production server engine upgrade.

| Platform | Coverage | Checks |
| --- | --- | --- |
| Paper | Available releases from 1.21 through 26.3 | Enable, configuration reload and clean shutdown |
| Velocity | 3.3, 3.5 and 4.3.1 | Enable, configuration reload and clean shutdown |
| CraftBukkit and Spigot | Every 1.21.x release, 26.1, 26.1.1, 26.1.2, 26.2 and 26.3 | Build pinned upstream source, enable, reload and shutdown; native player presentation where a protocol client schema is available |

Paper does not publish a separate server build for every client patch version. The fixture uses available official builds; CraftBukkit and Spigot cover their own exact releases. Java 21 is used for 1.21.x and Java 25 for 26.x. Supported protocol clients are pinned separately from server versions. Where no protocol schema is available, server startup checks must not be described as client rendering checks.

## Network and Multiverse fixture

Two Velocity proxies share two Paper backends. Headless players enter through both proxies, transfer in both directions and reconnect through the other proxy. Multiverse-Core is installed only in the isolated test backend. Assertions cover:

- One sending and one arrival presentation for each confirmed transfer.
- The actual source and destination labels.
- An unavailable destination, while retaining the healthy source connection.
- Denied backend management commands for an ordinary player and working previews for an operator.
- Local Multiverse world changes while the backend is behind Velocity.
- No stale arrival after reconnecting through the other proxy.
- Live language reloads, German network messages through the backend bridge and Polish local backend previews.

The fixture binds to loopback with disposable worlds and offline accounts. Its authentication settings must never be copied into a public deployment. ServerTransferScreen does not alter production forwarding or authentication.

## Continuous integration and releases

GitHub Actions builds on Java 21 and 25, verifies both distributions, runs the pinned platform matrix and exercises the two-proxy fixture. Every mandatory job must succeed before the readiness gate passes. After a successful main push, the release workflow publishes the exact tested build artefacts with SHA-256 sums. Version preparation, coverage and immutable publication are documented in [release automation](releases.md). Third-party actions are pinned to commit hashes and build jobs have read-only repository permissions.

To run a local network check after building:

```sh
npm ci --prefix src/test/runtime --ignore-scripts --no-audit --no-fund
python3 src/test/runtime/runtime.py network --directory target/network-test
```

Use a fresh directory for each run. The harness refuses to replace existing test evidence. Full logs remain as workflow artefacts; inspect the run matching the exact commit being released.

## Limits

Packet assertions establish transmitted native text, ordering and single delivery. They cannot establish how every graphical client, resource pack, Bedrock translator or competing title plugin displays messages. ServerTransferScreen does not replace Minecraft's native loading-screen widget. Folia is not declared supported. Production acceptance requires a controlled rollout and observation of the installed plugin's logs.
