# Updating ServerTransferScreen 1.0.0

[Wiki home](../WIKI.md)

## Preserve an existing installation

Back up the installed JAR and its configuration folder outside `plugins/`. Stop only the affected instance, remove its previous plugin JAR, install the matching new build and restart normally. Never load both builds of the same platform at once. Keep another proxy available during a multi-proxy rollout.

New installations use `plugins/ServerTransferScreen/` on Bukkit and `plugins/servertransferscreen/` on Velocity. Each contains `config.yml`, `messages.yml` and `servers.yml`.

## Existing configuration folders

For compatibility, a backend can continue using an existing `plugins/TransferScreen/` folder and a proxy can continue using `plugins/transfer-screen/`. If the new folder contains no configuration files and an older folder contains at least one, the plugin loads the existing profile in place. It does not copy, delete, merge or overwrite customised values. Invalid existing settings fail validation rather than silently switching to stock settings.

If both folders contain configuration, the new folder takes priority. To adopt the new path, stop the instance and move the complete profile, including its editable languages directory, after backing it up. Do not divide one profile between the two locations.

The old command labels remain aliases. Existing `transferscreen.admin` grants and the backend messaging channel remain compatible. The Java namespace remains `gitepildev.uk.epildevconnect.transferscreen`.

## Configuration schema

All three files use schema version 1. The optional `world-join-grace-ms` setting defaults to 1500. Compare new defaults and merge required additions carefully. Initial joins are disabled by default, and local world-change presentation works in proxy and standalone modes when enabled.

## Verify and recover

Check both directions of a server transfer, local world changes, an unavailable destination, existing access-denial text and ordinary-player command denial. Use the new management commands from the [command reference](commands.md).

If recovery is needed, stop the affected instance, restore its saved JAR and complete configuration folder, then restart. Preserve the new files separately for investigation. ServerTransferScreen owns no player database. Do not change other plugins' saved data, permissions or proxy forwarding settings.

Language profiles and existing-message preservation are described in [Languages](languages.md).
