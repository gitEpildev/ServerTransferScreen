# 🌐 ServerTransferScreen

Show players where they are going when they switch servers or worlds. On a journey from Survival to Lobby, the default subtitle reads **“Sending you to Lobby...”** before departure and **“Welcome to Lobby”** after the connection succeeds. You choose the names, wording, colours and timings.

**ServerTransferScreen 1.0.0** · Velocity · Paper · Spigot · CraftBukkit

[Installation](docs/setup.md) · [Configuration](docs/configuration.md) · [Documentation](docs/README.md) · [Changelog](CHANGELOG.md)

## Choose your build

| Where you run Minecraft | Which file to install | What it handles |
| --- | --- | --- |
| Standalone backend | `B-ServerTransferScreen-1.0.0.jar` | World changes, including Multiverse. Set `bukkit-mode: standalone` for an independent server. |
| Velocity proxy | `V-ServerTransferScreen-1.0.0.jar` on each proxy | Departure, arrival, connection failure and timeout for that proxy's players. |
| Backend behind Velocity | Optional `B-ServerTransferScreen-1.0.0.jar` | Arrival on the destination backend and local world changes. Keep the default `bukkit-mode: proxy`. |

The same setup works with one proxy or several. Keep the proxy profiles in sync. Your existing command, portal or teleport plugin starts the journey. Players use their normal Minecraft clients. All settings are local YAML files.

**Compatibility:** Minecraft 1.21 through 1.21.11 and 26.1 through 26.3. The 1.21.x server fixtures use Java 21 and the 26.x fixtures use Java 25. The proxy fixtures cover Velocity 3.3, 3.5 and 4.3.1. See the exact builds and client coverage in the [compatibility guide](docs/verification.md).

## 🎨 Design a journey

Use `servers.yml` to map server or world IDs to the names players recognise. Put a specific route first to give that journey its own greeting. This example adds an arrival subtitle for players returning from Survival to Lobby.

```yaml
schema-version: 1
names:
  survival: 'Survival'
  lobby: 'Lobby'
  unknown: 'the network'
routes:
  - from: 'survival'
    to: 'lobby'
    enabled: true
    phases:
      arrived:
        subtitle: '<gold>Welcome back to <to_server>!</gold>'
```

Give each phase a title, subtitle, action bar or chat line. Minecraft can cover the sending title with its own loading screen. The arrival message is sent after the destination connects. English (UK), Dutch, German, Spanish, Simplified Chinese and Polish are included. You can also supply your own translation. [Routes and matching](docs/routes.md) · [Languages](docs/languages.md)

## Administrator commands

| Platform | Main command | Aliases |
| --- | --- | --- |
| Velocity | `/servertransferscreen` | `/vservertransferscreen`, `/stscreen`, `/transferscreen`, `/vtransferscreen`, `/tscreen` |
| Backend | `/bservertransferscreen` | `/bstscreen`, `/btransferscreen`, `/btscreen` |

After editing the proxy files, run `/servertransferscreen reload`. As an administrator in game, run `/servertransferscreen preview arrived survival lobby` to see the greeting without travelling. On a backend use the same arguments with `/bservertransferscreen`.

Both commands require `transferscreen.admin`. Bukkit grants it to operators by default. On Velocity, grant it through the proxy permission provider. All players can see normal transfer messages. [Command reference](docs/commands.md) · [Permissions](docs/permissions.md)

## Build and verify

Run `mvn -B -ntp clean verify` from the repository root. Java 21 produces the release builds. The same test suite also runs on Java 25. The two installable JARs appear in `target/`, prefixed with `B-` and `V-`. Published builds and checksums belong on the [releases page](https://github.com/gitEpildev/ServerTransferScreen/releases). For a new installation, follow the [first-run guide](docs/setup.md). For an existing one, follow the [update and rollback guide](docs/migration.md).

## Author, support and licence

Developed by **Epildev (GitEpildev)** at **Epildevconnect Ltd**, company number 17247566. [GitHub](https://github.com/GitEpildev) · [Developer website](https://developer.epildevconnect.uk/) · [Company record](https://find-and-update.company-information.service.gov.uk/company/17247566)

For help, include your platform, Java version, transfer route and a short log excerpt. [Support Discord](https://discord.gg/E8kpxdGbxn) · [Email](mailto:enquiries@epildevconnect.uk) · [Report an issue](https://github.com/gitEpildev/ServerTransferScreen/issues)

The project uses the **MIT License with Additional Terms**. Read the full terms for attribution and redistribution. [Licence](LICENSE) · [Attribution](NOTICE.md) · [Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Security reporting](SECURITY.md)
