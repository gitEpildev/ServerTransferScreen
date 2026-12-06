# Routes and network setups

| Your setup | Installation | How it works |
|---|---|---|
| Standalone backend | Bukkit build with `bukkit-mode: standalone` | Observes local world changes. Optional initial-join messages can be enabled. |
| One Velocity proxy | Velocity build with an optional Bukkit companion | The proxy handles departure and connection outcomes. The companion presents backend arrivals when available. |
| Multiple Velocity proxies | Velocity build on each proxy with optional backend companions | Each proxy handles its connected players. Keep the same plugin release and matching proxy configuration across entry points. |
| Multiverse worlds | Bukkit build with `world-changes: true` | Observes world changes in either Bukkit mode. Use actual world names in the backend's `servers.yml`. |

Your existing server command, portal or teleport plugin starts the journey. ServerTransferScreen presents it. Existing teleport software remains responsible for cross-proxy discovery and routing.

**No database, Redis service, client mod or resource pack is required.** ServerTransferScreen stores its configuration in YAML and does not own saved homes, balances, ranks or teleport destinations.

## What players see

A journey from `survival-eu` to `lobby-eu` could display:

> **Before departure**
>
> Sending you to Lobby EU...
>
> **After arrival**
>
> Welcome back to Lobby EU.

The text is configurable. A failed connection uses the failure presentation, while an unconfirmed attempt can use the timeout presentation. Existing ban reasons and access decisions remain under Velocity and the responsible plugins.

## A return route to the lobby

This complete `servers.yml` example gives journeys from Survival EU to Lobby EU their own messages. Replace the example IDs with the names registered in your `velocity.toml`. For local world changes, use the backend's world names instead.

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
      sending:
        subtitle: '<grey>Sending you to <aqua><to_server></aqua>...</grey>'
      arrived:
        subtitle: '<grey>Welcome back to <aqua><to_server></aqua>.</grey>'
```

The first matching route wins. `*` is a wildcard, so `to: 'lobby-*'` can match several lobby IDs. Put specific routes before general ones. Omitted message fields inherit the active language profile. Explicit route text is kept exactly as configured, regardless of the selected language. Set `enabled: false` with `phases: {}` to silence a matching route.

On a proxy network, the proxy resolves network arrival wording. Each backend's configuration controls its own local world-change messages. Reload every instance whose files you edit; configuration is not automatically distributed between servers.

[Configuration and placeholders](configuration.md) · [Command reference](commands.md)
