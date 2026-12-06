# 🌍 Languages

[Wiki home](../WIKI.md)

Both JARs include these editable language profiles.

| Code | Language | Editable file |
|---|---|---|
| `en` | English (UK) | `languages/en.yml` |
| `nl` | Dutch | `languages/nl.yml` |
| `de` | German | `languages/de.yml` |
| `es` | Spanish | `languages/es.yml` |
| `zh` | Simplified Chinese | `languages/zh.yml` |
| `pl` | Polish | `languages/pl.yml` |

## Select a language

Set the installation-wide language in `config.yml`:

```yaml
language: de
```

Run `/servertransferscreen reload` on Velocity or `/bservertransferscreen reload` on Bukkit. This reloads the selected language as well as configuration and routes. Invalid files reject the reload and retain the previous working configuration.

The default is `language: custom`, which uses the existing `messages.yml` file. Installations without the setting also use `messages.yml`. Existing messages and files are never replaced by a translation during an upgrade. Choose `en` explicitly to use the editable English language file instead.

## Edit text and colours

Each language file includes the brand, all four presentation phases, timings and administrator responses. Edit values using MiniMessage and retain keys, placeholders and command keywords such as `reload`, `preview`, `sending` and `arrived`. An explicit empty text value disables that output. Existing files are never overwritten; deleting a supplied language file lets the plugin recreate it at the next load.

Friendly server/world names and explicit route overrides belong to `servers.yml`. They remain exactly as configured and take priority over the active language. Translate these labels and overrides yourself, or use `phases: {}` to inherit the selected language. The default example route uses inheritance so switching languages changes its text too.

## Missing keys and custom languages

For a supplied language, values are resolved in this order:

1. The selected editable language file.
2. Its bundled translation.
3. The editable English file.
4. Bundled English.

Fallback applies to missing keys, including nested fields. Invalid types, duplicate keys, unsafe YAML or malformed formatting are rejected rather than silently replaced. `messages.yml` remains the complete custom profile and does not participate in translation fallback.

To add another language, copy `languages/en.yml` to a file such as `languages/fr.yml`, translate its values and select `language: fr`. Keep `schema-version: 1`. A partial custom language inherits editable and bundled English. A missing custom language file rejects the load. Codes accept two or three lower-case letters, optionally followed by an underscore and a two-letter region, for example `pt_BR`.

## Multiple proxies and backend worlds

Set the same language and corresponding files on each proxy for consistent network transfers. Velocity resolves network messages and the backend bridge renders those components without translating them a second time. Bukkit uses its own selected language for local world changes, standalone joins and backend administrator commands.

This is an operator-selected language for each installation, not client-locale detection or a per-player language preference. Console startup diagnostics retain English so support logs remain consistent.
