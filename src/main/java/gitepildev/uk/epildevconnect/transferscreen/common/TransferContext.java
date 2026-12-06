package gitepildev.uk.epildevconnect.transferscreen.common;

// Describes a transfer without moving the player.
public record TransferContext(String player, String from, String to, String reason) {}
