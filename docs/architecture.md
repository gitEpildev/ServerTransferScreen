# Transfer lifecycle

```mermaid
sequenceDiagram
    participant P as Player
    participant V as V-ServerTransferScreen
    participant R as Velocity routing
    participant B as B-ServerTransferScreen
    R->>V: Allowed pre-connect event, actual target
    V->>P: Configured sending title
    V-->>R: Resume after configured asynchronous delay
    R->>B: Connect to target backend
    B->>V: Ready, fresh join token
    R->>V: Confirmed post-connect event
    V->>B: Arrival components, join token, operation ID
    B->>P: One configured arrival
```

The ready signal and post-connect event may arrive in either order. The proxy checks the same actual connection before using the companion. After the bounded fallback delay, it renders directly if the companion has not claimed the arrival. Late ready signals cannot repeat it. A failed bridge send retains the proxy fallback.

Each proxy attempt has a random UUID, a configuration snapshot, a timeout and a reference to the player's connection session. New attempts cancel previous pending messages. Disconnects remove state. Shutdown releases deferred event continuations exactly once and cancels owned tasks. Bukkit cancels scheduled work, discards join tokens and clears its world-change grace periods on disable.

Attempt records are intentionally in memory. They carry no economic or teleport state and must not replay after a process restart. There is no cross-proxy database, durable queue or Redis subscription. The proxy to which the player is connected owns that transfer's UI. Display transport is best effort; it cannot prove that a human client rendered a packet.

The proxy never changes a pre-connect result, creates a new connection request, retries a teleport or modifies a kick result. It observes allowed transfers after earlier routing listeners. A plugin running later can still change or deny the destination; actual arrival uses the confirmed destination, and unconfirmed sending messages expire. Do not use presentation as an authoritative teleport receipt.

Failure handling preserves ban messages and fallback policies. A destination kick during connection triggers the configured failed phase. Other unconfirmed outcomes expire with the timeout phase. A later confirmed success may still show the actual arrival after a slow connection.

The bridge protocol is version 1, with a maximum 30,000-byte frame. It carries hello or arrival records only. Schema, lengths, timing bounds and trailing bytes are checked. There are no remote execution, permission, SQL, Redis or inventory operations.

Platform references:

- [Velocity event continuations](https://docs.papermc.io/velocity/dev/event-api/)
- [Velocity plugin messaging](https://docs.papermc.io/velocity/dev/plugin-messaging/)
- [Adventure MiniMessage](https://docs.advntr.dev/minimessage/format.html)

## Platform text and world changes

Paper uses its native Adventure audience. CraftBukkit and Spigot use the supported Bukkit title API and vanilla text commands for action bars and interactive chat, with component JSON chosen for the server data version. No NMS or reflection adapter is required.

World teleports and portals use Bukkit events on the server thread in both modes. A short per-player grace period after join and proxy arrival suppresses destination spawn placement. Genuine subsequent world changes use the actual world ID. Multiverse is optional and is not bundled.

## Topologies

A single Velocity proxy owns each of its connected players' transfer presentations. In a multi-proxy network, every proxy uses the same configuration and the same backend companion. Reconnection creates a new session, so a message from the old proxy cannot be replayed on the new connection. The network's existing teleport plugin remains responsible for routing and cross-proxy player discovery.
