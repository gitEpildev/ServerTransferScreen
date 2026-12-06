# Common questions

### Does it include a teleport command?

Use the server selector, portal or teleport plugin you already have. ServerTransferScreen observes the journey and displays the configured messages. Its own commands reload settings and preview messages.

### Do I need both downloads?

One Velocity build per proxy is enough for network messages. Add the backend build for destination-side arrival and local world changes. A standalone server only needs the backend build. [Installation](setup.md)

### Can it change the button on the loading screen?

Minecraft draws the native loading screen and its controls. ServerTransferScreen sends in-game titles, subtitles, action bars and chat around the transition. A client can cover the departure title while loading. Use the arrival phase for important information.

### Can several proxies share the same backends?

Yes. Each proxy presents transfers for its connected players. Apply the same version, routes and language settings on all entry proxies. A fresh connection starts a new session. [Network behaviour](architecture.md)

### Does it need a client mod, database or Redis?

The plugin uses Minecraft text components, YAML files and the existing proxy connection. Players join with their regular client. The proxy and backend communicate over a plugin messaging channel.

### Can players select their own language?

The administrator selects the language for each installation. Each included translation is editable, and route-specific wording can override it. [Language guide](languages.md)
