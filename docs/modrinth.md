# 🌐 ServerTransferScreen

A player takes the portal out of Survival. **“Sending you to Lobby...”** appears beneath your network name. Once the lobby accepts the connection, the subtitle changes to **“Welcome to Lobby”**. If the destination refuses the connection, the player gets a different message for that outcome.

**ServerTransferScreen 1.0.0** gives Minecraft server owners control over those moments. Write a welcome for each destination, a different one for the return journey, or a single set of messages for the whole network. Players use the portals, menus and teleport commands they already know.

**Velocity · Paper · Spigot · CraftBukkit**

[Installation guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/setup.md) · [Configuration reference](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/configuration.md) · [Support Discord](https://discord.gg/E8kpxdGbxn)

## ✨ What your players see

| Moment | What you can show |
| --- | --- |
| **Departure** | Name the destination before the switch. Velocity gives a connected player a configurable pause for the sending title. |
| **Arrival** | Welcome the player once the destination accepts the connection. Give your lobby, survival server or creative world its own greeting. |
| **Failed connection** | Show a short explanation when the destination kicks the player during connection. Your existing ban reason and proxy routing rules still apply. |
| **Unconfirmed transfer** | Show a separate timeout message when an attempt takes longer than the configured window. A later confirmed connection can still show its arrival. |

Each phase has its own **title, subtitle, action bar, chat line and timings**. For example, give the lobby a full welcome title and show a quieter action bar when moving between build worlds. Minecraft draws its own loading screen during a switch and can briefly cover the departure title. Put information players need to read in the arrival message.

## 🧭 Pick the setup that fits your server

| Your setup | Install | How it works |
| --- | --- | --- |
| **One Paper, Spigot or CraftBukkit server** | Bukkit build | Set `bukkit-mode: standalone`. Use world names as destinations. Enable an initial welcome if you want one on login. |
| **One Velocity proxy** | Velocity build on the proxy | The proxy handles departure and connection outcomes. Add the Bukkit companion where you want a destination-side arrival or local world messages. |
| **Several Velocity proxies** | Velocity build on every entry proxy | Each proxy handles its connected players. Use the same version, server labels and message profile at every entry point. |
| **Multiverse worlds** | Bukkit build on the server hosting those worlds | Local world changes work in either backend mode. A short join grace period prevents spawn placement from showing another welcome immediately after arrival. |

The proxy can display the arrival itself when a backend companion is unavailable. Your existing teleport software handles routing and player discovery. Configuration lives in YAML, and the companion uses Minecraft's plugin messaging channel. There is no database, Redis service, client mod or resource pack to install for ServerTransferScreen.

## 🎨 Make a route your own

Give your servers names that make sense to players. You might use `survival-eu` and `lobby-eu` internally, but want players to see **Survival EU** and **Lobby EU**. This complete `servers.yml` gives that return journey a gold welcome and keeps the departure wording from the active language.

```yaml
schema-version: 1
names:
  survival-eu: 'Survival EU'
  lobby-eu: 'Lobby EU'
  unknown: 'the network'
routes:
  - from: 'survival-eu'
    to: 'lobby-eu'
    enabled: true
    phases:
      arrived:
        subtitle: '<gold>Welcome back to <to_server>!</gold>'
```

> **Leaving Survival EU**
>
> Sending you to Lobby EU...
>
> **Arriving in Lobby EU**
>
> Welcome back to Lobby EU!

Change the IDs to match `velocity.toml`, or use the actual world names for travel inside a backend. The first matching route wins, so put a named journey above a wildcard such as `lobby-*`. Set a route's `enabled` value to `false` to make that journey silent.

Use MiniMessage for colours, gradients and emphasis. You can reuse `<brand>`, greet `<player>`, display friendly labels with `<from_server>` and `<to_server>`, or include the original IDs with `<from_id>` and `<to_id>`. The `<reason>` placeholder carries a failure detail when one is available. Leave an output empty to turn off that channel. [Route examples](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/routes.md)

## 🌍 Languages and configuration

**English (UK), Dutch, German, Spanish, Simplified Chinese and Polish** are included in both downloads. Select a language per installation, edit a bundled translation or add your own. Missing translation entries fall back to the bundled translation and English. Friendly destination names and route-specific overrides stay under your control.

| File | What to change |
| --- | --- |
| `config.yml` | Language, backend mode, initial joins, world changes and transfer timing. |
| `messages.yml` | Brand, all four phases and administrator responses when using the default `language: custom`. |
| `languages/*.yml` | The selected translation. For example, `language: de` uses `languages/de.yml`. |
| `servers.yml` | Friendly names, route order and destination-specific messages. |

With the default timings, Velocity allows **300 ms** before a switch, waits **750 ms** for the backend arrival renderer and expires an unconfirmed attempt after **15 seconds**. Initial joins are silent by default. A reload validates the edited profile before applying it. If it fails, the previous working settings stay active. [Settings and limits](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/configuration.md) · [Translation guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/languages.md)

## 📦 Downloads and first run

| Download for 1.0.0 | Where it belongs |
| --- | --- |
| `V-ServerTransferScreen-1.0.0.jar` | The `plugins/` directory on each Velocity proxy. |
| `B-ServerTransferScreen-1.0.0.jar` | The `plugins/` directory on each Paper, Spigot or CraftBukkit server that needs the backend features. |

1. Choose the matching download and restart that instance. On a multi-proxy network, restart one proxy at a time.
2. Look for the **VSTS** proxy banner or **BSTS** backend banner and its green startup completion line. The console reports the mode and features loaded on that instance.
3. Edit the generated files in `plugins/servertransferscreen/` on Velocity or `plugins/ServerTransferScreen/` on a backend. Keep `bukkit-mode: proxy` behind Velocity. Select `standalone` for an independent backend.
4. Reload, preview the route as an administrator, then use your regular server selector or portal to try the journey. When updating an existing installation, back up the JAR and complete configuration folder first. [Update and recovery guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/migration.md)

## 🎛 Commands and permissions

| Use | Velocity | Bukkit-compatible backend |
| --- | --- | --- |
| Show help | `/servertransferscreen` | `/bservertransferscreen` |
| Reload settings | `/servertransferscreen reload` | `/bservertransferscreen reload` |
| Preview the example arrival | `/servertransferscreen preview arrived survival-eu lobby-eu` | `/bservertransferscreen preview arrived survival-eu lobby-eu` |

A preview shows the result to the player running the command without moving them. Substitute `sending`, `arrived`, `failed` or `timeout` to check each phase. Reload also works from the appropriate console.

Managers need **`transferscreen.admin`**. Bukkit grants it to operators by default. On Velocity, grant it to your administrator group through the proxy permission provider. Ordinary players see transfer messages automatically.

**Short commands:** use `/stscreen` on Velocity or `/bstscreen` on a backend. Both accept the same arguments as their full commands. [All aliases](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/commands.md) · [Permission reference](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/permissions.md)

## 🧪 Compatibility

The backend targets **Minecraft 1.21 through 1.21.11**, plus **26.1, 26.1.1, 26.1.2, 26.2 and 26.3**. The 1.21.x server tests use Java 21 and the 26.x tests use Java 25. The proxy test matrix covers **Velocity 3.3, 3.5 and 4.3.1**. Paper coverage follows the server builds Paper publishes. CraftBukkit and Spigot have separate checks for each listed Minecraft version.

The network test connects players through two proxies sharing the same backends. It checks both directions of travel, an unavailable destination, a local Multiverse teleport and reconnecting through the other proxy. The compatibility guide lists where tests check server startup and where they also check the actual messages received by a headless player. [Compatibility and verification](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/verification.md)

## 👋 Developer and support

Built and maintained by **Epildev (GitEpildev)** at **Epildevconnect Ltd**. For setup help, contact **@Epildev** in the support Discord. For a bug report, include your plugin, Minecraft, Java and proxy versions, the route you took and the message you saw. [Support Discord](https://discord.gg/E8kpxdGbxn) · [GitEpildev](https://github.com/GitEpildev) · [Developer website](https://developer.epildevconnect.uk/) · [Email](mailto:enquiries@epildevconnect.uk)

ServerTransferScreen is distributed under the **MIT License with Additional Terms**. [Full licence](https://github.com/gitEpildev/ServerTransferScreen/blob/main/LICENSE) · [Changelog](https://github.com/gitEpildev/ServerTransferScreen/blob/main/CHANGELOG.md) · [Documentation](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/README.md)
