# ServerTransferScreen Wiki

When a player selects **Lobby** from **Survival**, ServerTransferScreen can show **“Sending you to Lobby...”** as they leave and **“Welcome to Lobby”** when they arrive. The player uses your existing portal, selector or teleport command. You choose the wording, colours and where each message appears.

## Install for your setup

| Where players travel | What to install | Where to edit |
| --- | --- | --- |
| Between servers on Velocity | Put the `V-ServerTransferScreen` JAR in each proxy’s `plugins/` folder. The proxy can display both departure and arrival. | `plugins/servertransferscreen/` on each proxy |
| Between worlds on a standalone Paper, Spigot or CraftBukkit server | Put the `B-ServerTransferScreen` JAR in `plugins/`. Set `bukkit-mode: standalone` for this server. | `plugins/ServerTransferScreen/` on the backend |
| Between servers **and** between worlds on those servers | Install the proxy build as above. Add the backend build wherever you want local world messages or destination-side arrival rendering. Keep `bukkit-mode: proxy` on connected backends. | Proxy files control network journeys. Each backend controls its own worlds. |

Start each instance once to generate its YAML files. Look for `[VSTS] Startup complete!` on Velocity or `[BSTS] Startup complete!` on a backend. If you run multiple proxies, use matching releases and route files on each entry point. See the [first-run guide](docs/setup.md) for JAR names and the [compatibility guide](docs/verification.md) for Minecraft and Java versions.

## Try a return to the lobby

1. Open the proxy’s `servers.yml`. Under `names`, give the server IDs from `velocity.toml` the labels players should see. The bundled example already maps `survival` to **Survival** and `lobby` to **Lobby**.
2. If you edited the file, run `/servertransferscreen reload`. Then run `/servertransferscreen preview arrived survival lobby` **in game** as an administrator. With the default profile you should see **“Welcome to Lobby”** and stay where you are.
3. Travel from Survival to Lobby using your usual selector. Check that you see the lobby welcome after you arrive. Travel back to see the label change to Survival. First joins are quiet by default, so test a switch while already connected.

For a **local world** test, use real world names, such as `world` and `build_world`, in the backend’s `servers.yml`. Run `/bservertransferscreen preview arrived world build_world`, then use your normal portal between those worlds. Leave `world-changes: true` enabled. A teleport within the same world stays quiet.

## Change what players see

| I want to… | What to edit |
| --- | --- |
| Change the network name, text, colours or timings | With the default `language: custom`, edit `messages.yml`. Each phase has its own title, subtitle, action bar and chat text. An empty field silences that output. [Settings and placeholders](docs/configuration.md) |
| Welcome returning players with different text | Add a source and destination rule to `servers.yml`. Put the most specific route first. Omitted fields inherit the selected message profile. [Copy a complete return route](docs/routes.md#a-return-route-to-the-lobby) |
| Use a translation | Set `language` in `config.yml` to `en`, `nl`, `de`, `es`, `zh` or `pl`. Edit its file under `languages/` for local wording. [Languages and custom translations](docs/languages.md) |
| Show a welcome on the first join | Set `initial-join: true` on the proxy or standalone server. Put instructions in the arrival message, where players can read them after the client loading screen clears. [Join and transfer settings](docs/configuration.md) |

Reload each instance you edited. On a multi-proxy network, preview and travel through each entry point to check the wording there.

## Commands and permissions

| Action | Velocity | Bukkit backend |
| --- | --- | --- |
| Reload the configuration | `/stscreen reload` | `/bstscreen reload` |
| Preview a phase in game | `/stscreen preview <phase> <from> <to>` | `/bstscreen preview <phase> <from> <to>` |

Use `sending` for departure, `arrived` for arrival, `failed` for a rejected connection and `timeout` for an unconfirmed transfer. A preview shows the result only to the sender. Administrators need `transferscreen.admin`. Bukkit operators have it by default. Grant it explicitly through your Velocity permission provider for proxy commands. Ordinary players see transfer messages automatically. [Full command list](docs/commands.md) · [Permissions](docs/permissions.md)

## Troubleshooting and updates

- **A preview works but the journey is silent.** Check the actual server IDs or world names and the first matching route. For local worlds, test after the initial join grace period. [Diagnose missing messages](docs/troubleshooting.md)
- **Two proxies show different wording.** Check the active language and route files on both proxies, then reload each one. For network arrivals the proxy chooses the wording, even when the backend displays it. [How the hand-off works](docs/architecture.md)
- **A reload reports an error.** The previous valid configuration stays active. Check the instance console for the failing file, correct the YAML or MiniMessage and reload again. [Console guide](docs/console.md)
- **You are updating an existing installation.** Back up its JAR and configuration folder first. Follow the [update and rollback guide](docs/migration.md) for the replacement and verification steps.

[Project overview](README.md) · [All guides](docs/README.md) · [Common questions](docs/faq.md) · [Changelog](CHANGELOG.md)
