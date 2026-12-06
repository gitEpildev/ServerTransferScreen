"""Installable distributions, independent of the plugin's release version."""
PLATFORMS = ("paper", "velocity")


def filename(platform, version):
    if platform not in PLATFORMS:
        raise ValueError(f"Unknown distribution platform: {platform}")
    return f"{'B' if platform == 'paper' else 'V'}-ServerTransferScreen-{version}.jar"


def modrinth_title(platform, version, loaders):
    kind = "Bukkit backend (Paper, CraftBukkit and Spigot)" if platform == "paper" else "Velocity"
    return f"ServerTransferScreen {version} - {kind}"


TAG_PREFIX = "v"


def release_tag(version):
    return TAG_PREFIX + version
