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

## Installation and file locations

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

### Which location ID should I use?

| Journey | IDs for `from` and `to` | Where the labels belong |
| --- | --- | --- |
| Survival EU to Lobby EU | Registered server names from the `[servers]` section of `velocity.toml`, such as `survival-eu` and `lobby-eu` | Each entry proxy's `servers.yml` |
| Lobby EU back to Survival EU | The same two IDs in reverse order | A separate return rule on each proxy if you want different wording |
| Overworld to a Multiverse build world | Actual Bukkit world names, such as `world` and `build_world` | The local backend's `servers.yml`, with `world-changes: true` |

Use the internal ID in the rule and put the player-facing label under `names`. Matching is case-sensitive. An ID without a label displays as written. Specific rules go above wildcards because the first match wins. You can silence a matching route with `enabled: false`.

Use MiniMessage for colours, gradients and emphasis. You can reuse `<brand>`, greet `<player>`, display friendly labels with `<from_server>` and `<to_server>`, or include the original IDs with `<from_id>` and `<to_id>`. The `<reason>` placeholder carries a failure detail when one is available. Leave an output empty to turn off that channel. [Route examples](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/routes.md)

## 🌍 Languages and timing

**English (UK), Dutch, German, Spanish, Simplified Chinese and Polish** are included in both downloads. Select a language per installation, edit a bundled translation or add your own. Missing translation entries fall back to the bundled translation and English. Friendly destination names and route-specific overrides stay under your control.

With the default timings, Velocity allows **300 ms** before a switch, waits **750 ms** for the backend arrival renderer and expires an unconfirmed attempt after **15 seconds**. Initial joins are silent by default. A reload validates the edited profile before applying it. If it fails, the previous working settings stay active. [Settings and limits](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/configuration.md) · [Translation guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/languages.md)

## First run

After choosing the correct JAR, start the instance, edit its profile and reload. Preview an arrival before trying your usual portal or server selector. For an existing installation, back up the JAR and complete configuration folder before replacing it. [Update guide](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/migration.md)

## Commands and aliases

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

## Permissions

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

## 🧪 Compatibility

The backend targets **Minecraft 1.21 through 1.21.11**, plus **26.1, 26.1.1, 26.1.2, 26.2 and 26.3**. The 1.21.x server tests use Java 21 and the 26.x tests use Java 25. The proxy test matrix covers **Velocity 3.3, 3.5 and 4.3.1**. Paper coverage follows the server builds Paper publishes. CraftBukkit and Spigot have separate checks for each listed Minecraft version.

The network test connects players through two proxies sharing the same backends. It checks both directions of travel, an unavailable destination, a local Multiverse teleport and reconnecting through the other proxy. The compatibility guide lists where tests check server startup and where they also check the actual messages received by a headless player. [Compatibility and verification](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/verification.md)

## 👋 Developer and support

Built and maintained by **Epildev (GitEpildev)** at **Epildevconnect Ltd**. For setup help, contact **@Epildev** in the support Discord. For a bug report, include your plugin, Minecraft, Java and proxy versions, the route you took and the message you saw. [Support Discord](https://discord.gg/E8kpxdGbxn) · [GitEpildev](https://github.com/GitEpildev) · [Developer website](https://developer.epildevconnect.uk/) · [Email](mailto:enquiries@epildevconnect.uk)

ServerTransferScreen is distributed under the **MIT License with Additional Terms**. [Full licence](https://github.com/gitEpildev/ServerTransferScreen/blob/main/LICENSE) · [Changelog](https://github.com/gitEpildev/ServerTransferScreen/blob/main/CHANGELOG.md) · [Documentation](https://github.com/gitEpildev/ServerTransferScreen/blob/main/docs/README.md)
