# 📋 Complete command reference

Replace `<phase>`, `<from>` and `<to>` with actual values. All commands below require `transferscreen.admin`.

| Platform | Command | Action |
|---|---|---|
| Velocity | `/servertransferscreen` | Show command usage. |
| Velocity | `/servertransferscreen reload` | Validate and reload proxy configuration. |
| Velocity | `/servertransferscreen preview <phase> <from> <to>` | Preview a message for the command sender. |
| Bukkit | `/bservertransferscreen` | Show command usage. |
| Bukkit | `/bservertransferscreen reload` | Validate and reload backend configuration. |
| Bukkit | `/bservertransferscreen preview <phase> <from> <to>` | Preview a message for the command sender. |

| Platform | Aliases |
|---|---|
| Velocity | `/vservertransferscreen`, `/stscreen`, `/transferscreen`, `/vtransferscreen`, `/tscreen` |
| Bukkit | `/bstscreen`, `/btransferscreen`, `/btscreen` |

Preview phases: `sending`, `arrived`, `failed`, `timeout`. Previews must be run by a player and do not transfer anyone. Reload commands can also be run from the appropriate console.

```text
/servertransferscreen preview sending survival-eu lobby-eu
/servertransferscreen preview failed survival-eu lobby-eu
/bservertransferscreen preview arrived survival-eu lobby-eu
```

The backend uses a separate command name so Velocity does not intercept its reload command. Command labels, aliases and permission nodes are fixed in 1.0.0; displayed help and responses are configurable.

[Documentation](README.md) · [Installation](setup.md)
