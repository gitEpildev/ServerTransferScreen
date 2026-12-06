# 🖥️ Console startup

[Wiki home](../WIKI.md)

Look for **BSTS** in the backend console and **VSTS** on Velocity. The four-colour banner appears once at startup. On a backend the header includes the plugin version, platform, Minecraft version, author and developer website. The proxy shows the plugin version, platform and author.

The completion line reports the settings loaded by that instance. A red failure line identifies an error during startup.

## Backend sequence

```text
[BSTS] Loading and validating configuration...
[BSTS] Registering backend messaging and world-change listeners...
[BSTS] Registering administrator commands and active player sessions...
[BSTS] Startup complete! Mode: proxy | Presentation: true | World changes: true
```

The final values reflect the loaded configuration. An independent backend reports `standalone` instead of `proxy`.

## Velocity sequence

```text
[VSTS] Loading and validating configuration...
[VSTS] Registering backend messaging channel...
[VSTS] Registering administrator commands and aliases...
[VSTS] Startup complete! Presentation: true | Backend bridge: true | Routing: existing Velocity network
```

No database or Redis connection is claimed or attempted. The proxy uses its existing network routing. A disabled presentation setting is reported as `false`, rather than shown as enabled.

## Failed configuration

An invalid initial configuration prints a red startup failure message and its validation error. It does not print a successful readiness line. Correct the file and restart the affected instance. A failed reload after successful startup retains the previous working settings.

Console colour depends on the terminal or panel displaying the output. Plain log collectors may strip colours while preserving the text and block lettering.

## Colour palette

| Colour | Value | Use |
| --- | --- | --- |
| Green | `#22C55E` | Banner, labels and successful startup |
| Orange | `#F59E0B` | Banner and loading prefixes |
| Red | `#EF4444` | Banner accent; failure messages also use red |
| Purple | `#A855F7` | Banner accent |

White details and grey separators keep the metadata readable.
