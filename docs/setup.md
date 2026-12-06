# Install ServerTransferScreen

**ServerTransferScreen 1.0.0** has separate server and proxy downloads. Use the steps for the instances you operate.

## 1. Choose the files

| Instance | File in its `plugins/` directory | Generated configuration folder |
| --- | --- | --- |
| Velocity | `V-ServerTransferScreen-1.0.0.jar` | `plugins/servertransferscreen/` |
| Paper, Spigot or CraftBukkit | `B-ServerTransferScreen-1.0.0.jar` | `plugins/ServerTransferScreen/` |

Use Java 21 for the 1.21.x backend series and Java 25 for 26.x. Check the [runtime matrix](verification.md) for the exact platform versions. Obtain the matching JARs from a release or build from source with `mvn -B -ntp clean verify`. If using release downloads, run `sha256sum -c SHA256SUMS` alongside both JARs.

## 2. Start each instance

On a standalone server, install the backend JAR. For network transfers, install the proxy JAR on each entry point. Add the backend companion wherever you want local world messages or destination-side arrivals. Restart each affected instance normally, one proxy at a time. Look for `[BSTS] Startup complete!` on a backend or `[VSTS] Startup complete!` on a proxy. [Startup messages](console.md)

## 3. Name your destinations

| File in the configuration folder | First edit |
| --- | --- |
| `config.yml` | Choose `bukkit-mode: standalone` for an independent server. Keep `proxy` on a connected backend. |
| `servers.yml` | Map the IDs from `velocity.toml` or the local world names to the labels players should see. |
| `messages.yml` | Set your brand and messages when using the default `language: custom`. |
| `languages/*.yml` | To use a translation, select its code in `config.yml` and edit the corresponding file. |

On a multi-proxy network, apply matching proxy profiles at each entry point. Configure local world names on the backend that owns those worlds. Keep the forwarding and authentication settings already used by your network.

## 4. Verify the first journey

1. Reload the edited proxy with `/servertransferscreen reload` or backend with `/bservertransferscreen reload`.
2. In game, use `/servertransferscreen preview arrived survival lobby` on Velocity, or `/bservertransferscreen preview arrived survival lobby` on a backend. Substitute your actual IDs. The preview requires `transferscreen.admin`.
3. Use your normal portal, world command or server selector. Check the destination name before and after travelling. Initial joins are silent by default.
4. For multiple entry points, repeat through each proxy. For local worlds, travel between two worlds after the join grace period.

[Documentation](README.md) · [Example routes](routes.md) · [Troubleshooting](troubleshooting.md) · [Update an existing installation](migration.md)
