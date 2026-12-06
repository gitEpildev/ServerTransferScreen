# Changelog

## [1.0.0] - 2026-12-06

First release of ServerTransferScreen by GitEpildev.

### Player experience

- Show departure, confirmed arrival, failure and timeout messages through titles, subtitles, action bars and chat.
- Give each destination a friendly name and customise individual journeys with ordered route rules.
- Present local world changes, including Multiverse travel, and suppress duplicate messages when a player is placed at spawn.
- Choose English, Dutch, German, Spanish, Simplified Chinese or Polish, or supply custom wording.

### Server administration

- Install separate Velocity and Bukkit-compatible builds on a standalone server, a single proxy or a network with several proxies.
- Deliver the arrival message through the destination backend when available, with a timed fallback on the proxy.
- Preview a route in game and reload validated settings with the administrator permission. A rejected reload keeps the previous settings active.
- Identify the backend and proxy in the console by their four-colour `BSTS` and `VSTS` startup banners.
