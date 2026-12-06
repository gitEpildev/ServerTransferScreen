"""Publishing metadata derives from the pinned runtime test inventory."""
import json
from pathlib import Path

INVENTORY = json.loads((Path(__file__).resolve().parents[2] / "src/test/runtime/compatibility.json").read_text())


def game_versions(platform):
    if platform not in ("paper", "velocity"):
        raise ValueError(f"Unknown platform: {platform}")
    # The backend JAR supports Bukkit and Spigot for patches without a separate Paper build.
    return list(INVENTORY["buildtools"])


def platform_loaders(platform):
    return ["paper", "bukkit", "spigot"] if platform == "paper" else ["velocity"]
