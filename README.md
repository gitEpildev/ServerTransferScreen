# 🌐 ServerTransferScreen

ServerTransferScreen shows a player **where they are going and when they have arrived**. They can click Lobby in a server selector, step through a portal or use a world command as usual. Your existing plugins handle the travel. ServerTransferScreen reads the source and destination from that journey and displays your wording in the game.

**ServerTransferScreen 1.0.0** · Velocity · Paper · Spigot · CraftBukkit

[Player experience](#what-players-see) · [File locations](#installation-and-file-locations) · [Routes](#routes-and-worlds) · [Commands](#commands-and-aliases) · [Permissions](#permissions) · [Wiki](https://github.com/gitEpildev/ServerTransferScreen/blob/main/WIKI.md)

## 🎮・What players see

Suppose a player chooses **Lobby** while playing on **Survival**. With the default English profile, your network name appears as the title and the line underneath tells them what is happening.

| Transfer phase | When it appears | Default player-facing text |
| --- | --- | --- |
| Departure (`sending`) | Velocity allows the switch. For a player already on the network, it waits 300 ms by default to give the subtitle time to appear. | **Sending you to Lobby...** |
| Arrival (`arrived`) | The player connects to the destination. The welcome uses the server they actually joined, including a different destination selected by routing. | **Welcome to Lobby** |
| Connection failure (`failed`) | The target kicks the player during an active connection attempt. The failure message can include the server's reason using `<reason>`. | **Unable to connect** / Could not reach Lobby. |
| Unconfirmed transfer (`timeout`) | After 15 seconds by default, the proxy still has no confirmation. A slow connection that succeeds later can still show its arrival. | **Transfer not confirmed** / Check your connection and try again. |

The first two rows describe a successful trip. If the player travels back, Survival becomes the destination and the default welcome becomes **“Welcome to Survival”**. You can give just the return route its own wording, such as **“Welcome back to base!”**. Your proxy and moderation plugins continue to decide access, redirects and kick reasons.

### Portals, local worlds and first joins

On a single backend, the Bukkit build can announce a portal or teleport from `world` into a Multiverse world such as `build_world`. Give that world the label **Build World** and the default arrival becomes **“Welcome to Build World”**. A teleport between two coordinates in the same world stays quiet. Local world travel proceeds immediately, so its departure title can be brief.

First joins are quiet by default. Enable `initial-join` to welcome a player as they join the network or a standalone server. The backend also gives spawn placement a short grace period (1.5 seconds by default), so an immediate world change at login does not produce another welcome.

### Give different journeys different displays

A lobby return might deserve a gold title, while a routine portal crossing might only need a line above the hotbar. Each route can override just the fields you want and inherit the rest. For an action-bar-only arrival, set its `title` and `subtitle` to empty strings and put your message in `action-bar`. With the default empty `chat` field, the trip adds nothing to chat history. Minecraft draws its own loading screen and controls. A client's loading screen can briefly cover a departure title, so the arrival phase is the best place for instructions players need to read.

## 🧭・Choose your setup

| Your network | What to install |
| --- | --- |
| Standalone server, including Multiverse | Install the Bukkit build. Set `bukkit-mode: standalone` for local world travel and optional join messages. |
| One Velocity proxy | Install the Velocity build for network transfers. Add the Bukkit companion to backends where you want destination-side arrival or local world messages. |
| Several Velocity proxies | Install the Velocity build on each entry proxy. Use matching proxy profiles to give players the same messages whichever proxy they join. |

On a proxy network, Velocity resolves the route and the destination companion can display the welcome when the player joins. If the companion is unavailable, Velocity can display the arrival itself after the fallback delay (750 ms by default). Each proxy manages its own connected players. Reconnecting through another proxy starts a fresh session, keeping an old arrival from appearing during the new trip.

Players use their normal Minecraft client. The plugin uses native text components and local YAML files. It requires no client mod, resource pack, database or Redis service.

## 📦・Installation and file locations

Paths below start at the folder where you launch that proxy or game server. The capital letters in the two data folder names matter on Linux.

| Instance | Install this JAR | Edit files under |
| --- | --- | --- |
| Each Velocity proxy | `plugins/V-ServerTransferScreen-1.0.0.jar` | `plugins/servertransferscreen/` |
| Each participating Paper, Spigot or CraftBukkit backend | `plugins/B-ServerTransferScreen-1.0.0.jar` | `plugins/ServerTransferScreen/` |

Start the instance once to generate the files. Look for **VSTS** on a proxy or **BSTS** on a backend, followed by the green startup completion line. On a multi-proxy network, restart one proxy at a time.

| File inside the data folder | What to put there |
| --- | --- |
| `config.yml` | The language, timing, initial-join setting and backend mode. Use `proxy` behind Velocity and `standalone` on an independent server. |
| `servers.yml` | The mapping from server or world IDs to display names, followed by any route-specific overrides. |
| `messages.yml` | Your brand, titles, subtitles, action bars, chat and administrator replies when `language: custom` is selected. |
| `languages/<code>.yml` | An editable translation when you select a language code. The bundled codes are `en`, `nl`, `de`, `es`, `zh` and `pl`. |

For example, edit `plugins/servertransferscreen/servers.yml` on **each proxy** to rename a network destination. Edit `plugins/ServerTransferScreen/servers.yml` on the **backend hosting the worlds** to rename a local world. Reload each instance you edited.

## 🌍・Routes and worlds

A route can give a return to the lobby its own greeting while other journeys inherit the network defaults. Here is a complete `servers.yml` for the proxy.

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

### Which location ID should I use?

| Journey | IDs for `from` and `to` | Where the labels belong |
| --- | --- | --- |
| Survival EU to Lobby EU | Registered server names from the `[servers]` section of `velocity.toml`, such as `survival-eu` and `lobby-eu` | Each entry proxy's `servers.yml` |
| Lobby EU back to Survival EU | The same two IDs in reverse order | A separate return rule on each proxy if you want different wording |
| Overworld to a Multiverse build world | Actual Bukkit world names, such as `world` and `build_world` | The local backend's `servers.yml`, with `world-changes: true` |

Use the internal ID in the rule and put the player-facing label under `names`. Matching is case-sensitive. An ID without a label displays as written. Specific rules go above wildcards because the first match wins.

### Appearance and languages

Each phase has a title, subtitle, action bar, chat line and fade timings. Set your brand once and reuse `<brand>`, `<player>`, `<from_server>` and `<to_server>` in MiniMessage text. Leave a channel empty to silence it.

English (UK), Dutch, German, Spanish, Simplified Chinese and Polish are included in both JARs. Keep `language: custom` for your own wording or select a translation on each installation. [All settings](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/configuration.md) · [Languages and fallback](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/languages.md) · [More route examples](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/routes.md)

## 💻・Commands and aliases

Run the proxy command to preview a network route. Run the backend command to preview a world change. Each command reads the configuration of the instance that handles it.

| Platform | Command | Other names for the same command |
| --- | --- | --- |
| Velocity | `/servertransferscreen` | `/stscreen`, `/vservertransferscreen`, `/transferscreen`, `/vtransferscreen`, `/tscreen` |
| Paper, Spigot and CraftBukkit | `/bservertransferscreen` | `/bstscreen`, `/btransferscreen`, `/btscreen` |

| Arguments after the command | What happens | Who can run it |
| --- | --- | --- |
| No arguments | Show the command help. | Administrator or console |
| `reload` | Validate and apply this instance's settings, routes and active language. A rejected reload keeps the previous settings active. | Administrator or console |
| `preview <phase> <from> <to>` | Display one phase to the sender without moving them. Both location IDs are required. | Administrator in game |

Choose `sending` for departure, `arrived` for a confirmed arrival, `failed` for a failed connection or `timeout` for an unconfirmed transfer. The short aliases accept the same arguments.

**Preview the example journey on Velocity**

```text
/stscreen reload
/stscreen preview sending survival-eu lobby-eu
/stscreen preview arrived survival-eu lobby-eu
```

**Preview a local world on the backend**

```text
/bstscreen reload
/bstscreen preview arrived world build_world
```

## 🔐・Permissions

ServerTransferScreen defines one permission, **`transferscreen.admin`**. It covers help, reload and preview.

| Who | Access |
| --- | --- |
| Ordinary player | Sees the configured messages during travel automatically. No player permission is required. |
| Backend operator | Has administrator command access by default. A permissions provider can delegate the same node to a non-operator. |
| Velocity administrator | Needs the node through the proxy's permissions provider. Being an operator on a backend does not grant it on Velocity. |

**Using LuckPerms?** If your existing administrator group is named `admin`, choose the command for the platform you manage. On a shared permissions store, a global grant may already cover both. Use your own group name and any server contexts your network normally applies. [LuckPerms command reference](https://luckperms.net/wiki/Command-Usage)

```text
/lpv group admin permission set transferscreen.admin true
/lp group admin permission set transferscreen.admin true
```

The first command runs on Velocity. The second runs on the backend. Normal players do not need either grant.

## 🧩・Compatibility

The backend supports Minecraft **1.21 through 1.21.11** and **26.1 through 26.3**. Backend fixtures use Java 21 for 1.21.x and Java 25 for 26.x. Proxy fixtures cover Velocity 3.3, 3.5 and 4.3.1. The verification guide lists the exact builds and distinguishes server startup checks from headless player tests. [Compatibility matrix](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/verification.md)

## 🔧・Build and verify

Run `mvn -B -ntp clean verify` from the repository root. Java 21 produces the release builds. The same test suite also runs on Java 25. The two installable JARs appear in `target/`, prefixed with `B-` and `V-`. Published builds and checksums belong on the [releases page](https://github.com/gitEpildev/ServerTransferScreen/releases). For a new installation, follow the [first-run guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/setup.md). For an existing one, follow the [update and rollback guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/migration.md).

## 💬・Author, support and licence

Developed by **Epildev (GitEpildev)** at **Epildevconnect Ltd**, company number 17247566. [GitHub](https://github.com/GitEpildev) · [Developer website](https://developer.epildevconnect.uk/) · [Company record](https://find-and-update.company-information.service.gov.uk/company/17247566)

For help, include your platform, Java version, transfer route and a short log excerpt. [Support Discord](https://discord.gg/E8kpxdGbxn) · [Email](mailto:enquiries@epildevconnect.uk) · [Report an issue](https://github.com/gitEpildev/ServerTransferScreen/issues)

The project uses the **MIT License with Additional Terms**. Read the full terms for attribution and redistribution. [Licence](https://github.com/gitEpildev/ServerTransferScreen/blob/main/LICENSE) · [Attribution](https://github.com/gitEpildev/ServerTransferScreen/blob/main/NOTICE.md) · [Contributing](https://github.com/gitEpildev/ServerTransferScreen/blob/main/CONTRIBUTING.md) · [Code of conduct](https://github.com/gitEpildev/ServerTransferScreen/blob/main/CODE_OF_CONDUCT.md) · [Security reporting](https://github.com/gitEpildev/ServerTransferScreen/blob/main/SECURITY.md)
