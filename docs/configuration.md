# Configuration reference

All main YAML files and language profiles require `schema-version: 1`. Missing files are installed from bundled defaults. Existing files are never overwritten. Invalid YAML, duplicate keys, unsafe object tags, excessive sizes, out-of-range timings and unclosed MiniMessage formatting reject the reload. The previous valid snapshot remains active.

## config.yml

| Setting | Default | Meaning |
| --- | --- | --- |
| `language` | `custom` | Use `messages.yml`, or select an editable language profile such as `en`, `nl`, `de`, `es`, `zh` or `pl` |
| `enabled` | `true` | Enable automatic presentation |
| `initial-join` | `false` | Include the initial network/server join |
| `before-transfer-ms` | `300` | Velocity delay before an existing player's switch, 0-2000 ms |
| `transfer-timeout-ms` | `15000` | Expiry for unconfirmed connections, 3000-60000 ms |
| `backend-bridge` | `true` | Use the Bukkit arrival renderer if ready |
| `arrival-fallback-ms` | `750` | Delay before Velocity renders without a ready companion, 100-5000 ms |
| `bukkit-mode` | `proxy` | `proxy` or `standalone` |
| `world-join-grace-ms` | `1500` | Suppress spawn placement after joining a backend, 0-10000 ms |
| `world-changes` | `true` | Show local world-change presentation in either Bukkit mode |

Both builds load the same schema, but Velocity owns network timing and Bukkit owns its local mode. In-flight Velocity attempts retain the configuration snapshot with which they began. New attempts use the reloaded settings. Modes and permissions do not grant players access to any destination.

In `proxy` mode, Bukkit does not announce network joins independently. Local world changes, including Multiverse teleports, still use its own `servers.yml` world labels and routes. A per-player join grace period prevents spawn placement from becoming a duplicate transfer title. For a network arrival, the backend renders the components already resolved by the proxy. This keeps one source of truth for routes and prevents two competing arrival titles. If all presentation should come directly from Velocity, set `backend-bridge: false` on the proxies.

In `standalone` mode the Bukkit bridge is disabled. World IDs replace server IDs, and `initial-join: true` enables a join greeting. Bukkit observes existing world teleports without delaying or rerouting them. The sending title can therefore be brief. A standalone Bukkit plugin cannot observe remote Velocity transfers without the proxy component.

An initial network join may still be in Minecraft's configuration protocol, so a pre-join title is not guaranteed visible. Arrival is the reliable initial-join presentation. Existing-player transfers receive the configured pre-transfer delay.

## messages.yml and language profiles

`language: custom` uses `messages.yml`. Other language codes use `languages/<code>.yml` with validated fallback. Both have the same structure below. See [Languages](languages.md) for priority, custom translations and multi-proxy configuration.

`brand` is a reusable MiniMessage component. `phases` contains `sending`, `arrived`, `failed` and `timeout`. Each phase contains:

- `title`, `subtitle`, `action-bar`, `chat`: MiniMessage text. Empty strings disable the corresponding output. Two empty title fields suppress the title packet.
- `fade-in-ms`, `stay-ms`, `fade-out-ms`: integer durations from 0 to 60000.

`admin` contains command help, permission denial, player-only, reload success/failure, invalid-preview and unavailable messages. The emergency first-load failure uses a minimal built-in console-directed response because the message file itself may be unreadable.

| Placeholder | Value |
| --- | --- |
| `<brand>` | Formatted configured network brand |
| `<player>` | Current player name, inserted literally |
| `<from_server>` | Friendly source name |
| `<to_server>` | Friendly destination name |
| `<from_id>` | Source ID, inserted literally |
| `<to_id>` | Destination ID, inserted literally |
| `<reason>` | Failure detail when available, otherwise empty |
| `<command>` | Command name in administrative messages |

Names from the configuration may contain operator-authored formatting. Unknown server IDs and runtime player/reason text are literal components, so they cannot inject MiniMessage tags.

## servers.yml

`names` maps exact registered IDs to friendly labels. Unknown IDs display literally. `unknown` supplies the source label for an initial join. `routes` is an ordered list, with up to 200 entries. Matching is case-sensitive, consistent with the configured IDs.

Each route requires `from`, `to`, `enabled` and `phases`. Use `phases: {}` when no overrides are needed. The first matching route wins. `*` is the only wildcard; punctuation otherwise matches literally. Put a specific `eu` to `lobby-eu` rule above a general `*` to `lobby-*` rule.

## Backend trust

The plugin message channel carries display data only. Velocity consumes client-origin messages on the owned channel and accepts a ready signal only from the player's current backend connection. Bukkit checks a fresh per-join token and permits one arrival for that session. Old-session and duplicate responses are discarded.

Backends in proxy mode must be secured behind Velocity with the network's forwarding and firewall protections. A client connecting directly to an insecure backend is outside this trust boundary. Use standalone mode for an independently reachable Bukkit server. Do not alter production forwarding or authentication to install ServerTransferScreen.
