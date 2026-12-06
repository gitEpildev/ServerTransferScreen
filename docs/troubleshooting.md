# Troubleshooting

## The plugin does not load

Check that the `V-` JAR is installed only on Velocity and the `B-` JAR only on the backend. Keep one version per instance and perform a normal restart after replacing it. Check the startup log for `[VSTS] Startup complete!` on Velocity or `[BSTS] Startup complete!` on Bukkit. Use the Java version required by the server itself. See [compatibility](verification.md).

## A command is unavailable

All management commands require `transferscreen.admin`. Bukkit defaults to operators; Velocity needs a permission grant from its permission provider. Proxy commands use `/servertransferscreen`, while backend commands use `/bservertransferscreen`. Ordinary players need no permission to see transfer messages. Do not grant a wildcard to fix an ordinary player's visibility.

## There is no transfer message

Check `enabled`, `initial-join`, route order and empty output fields. Initial joins are silent by default. Names in `servers.yml` must match Velocity's registered server IDs, or Bukkit world IDs for local world changes. Run an administrator preview to check the text without moving a player.

On a Velocity network, keep `bukkit-mode: proxy`. On a directly accessible independent backend, use `standalone`. World changes work in both modes when `world-changes: true`. The join grace period intentionally suppresses spawn placement immediately after a network join.

## The text differs between proxies

Use the same plugin release and matching proxy YAML on every entry point, then reload each edited instance. Backend world labels are local configuration. Existing teleport software remains responsible for cross-proxy routing and discovery; ServerTransferScreen does not need its database or Redis credentials.

## A title is brief or gets replaced

Minecraft's native loading screen may cover an in-game title during a transfer. Local world teleports are not delayed, so their sending title can be brief. Other plugins can also replace a title or action bar. Test one output channel at a time in an isolated environment. This plugin cannot dynamically replace the client's loading-screen widget or disconnect button.

## A reload is rejected

The previous valid configuration stays active. Read the validation error in the console, fix the YAML or MiniMessage syntax and retry the platform's reload command. Duplicate keys and unsafe YAML object tags are rejected. Back up existing values before editing.

## Reporting a problem

Include exact plugin, server, Java and client versions, topology, the command or portal used, reproduction steps and a short redacted log excerpt. State which proxy and backend handled the journey. Use [GitHub issues](https://github.com/gitEpildev/ServerTransferScreen/issues) for ordinary bugs and the [security policy](../SECURITY.md) for private vulnerability reports.
