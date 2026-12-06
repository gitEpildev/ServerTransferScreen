# Reporting a ServerTransferScreen security issue

If you suspect a permission bypass, forged transfer message or unauthorised access through ServerTransferScreen, contact `@Epildev` through the [support Discord](https://discord.gg/E8kpxdGbxn). Ask for a private conversation and wait for the maintainer before sharing details. Do not publish exploit instructions or private logs in a public issue.

Include the ServerTransferScreen version, server software, Minecraft and Java versions, and any Velocity version. State whether the player connected directly to a backend, through one proxy or through a multi-proxy network. Explain the player's permissions, reproduction steps and expected behaviour. Remove credentials, forwarding secrets, private addresses and identifying player information.

## Supported releases

Security fixes target the latest standalone release. Version 1.0.0 is the first standalone release. Internal development builds should be replaced with the released build before comparing behaviour. See the [verification and compatibility guide](docs/verification.md) for qualified platforms.

## Trust boundaries

ServerTransferScreen displays messages and does not grant teleport access. Proxy-mode backends must remain protected by the network's forwarding and firewall controls. The bridge consumes client-origin messages at Velocity and validates backend sessions. Please report any way to cross those boundaries.

For ordinary bugs, use [GitHub issues](https://github.com/gitEpildev/ServerTransferScreen/issues) or the support Discord. See [troubleshooting](docs/troubleshooting.md) before posting logs.
