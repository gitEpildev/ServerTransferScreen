"""Prepare versioned, immutable releases from the checked ServerTransferScreen source."""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile

from artefacts import PLATFORMS, filename, release_tag, TAG_PREFIX
from changelog import VERSION, check_update, checked_notes, newest_entry
from checksums import manifest
import version_sources

DIST = Path("release-bundle")
PACKAGE = "gitepildev/uk/epildevconnect/transferscreen/"


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def release_version(value, channel=""):
    match = VERSION.fullmatch(value)
    if not match or len(value) > 32:
        raise ValueError("Use X.Y.Z with an optional -alpha.N or -beta.N suffix")
    inferred = match.group(1) or "release"
    if channel and channel != inferred:
        raise ValueError("Version suffix and release channel disagree")
    return value, inferred


def changelog_release(expected=None):
    version, entry = newest_entry(Path("CHANGELOG.md").read_text(), expected)
    release_version(version)
    return version, entry


def source_versions(version):
    version_sources.apply(version)


def prepare(publishing):
    requested = os.getenv("REQUEST_VERSION", "")
    tag = os.getenv("TAG_NAME", "")
    if tag:
        if not tag.startswith(TAG_PREFIX) or requested and requested != tag[len(TAG_PREFIX):]:
            raise ValueError("Selected tag disagrees with the release request")
        requested = tag[len(TAG_PREFIX):]
    version, entry = changelog_release(requested or None)
    version, channel = release_version(version, os.getenv("REQUEST_CHANNEL", ""))
    source_versions(version)
    base = os.getenv("CHANGE_BASE", "")
    if base and base != "0" * 40:
        if not re.fullmatch(r"[a-f0-9]{40}", base):
            raise ValueError("Expected a full comparison commit SHA")
        if git("diff", "--name-only", base, "HEAD", "--", "pom.xml", "src/main"):
            check_update(git("show", base + ":CHANGELOG.md"), entry)
    # Published source is immutable. Documentation-only commits may keep its version.
    tag_ref = "refs/tags/" + release_tag(version)
    if subprocess.run(["git", "show-ref", "--verify", "--quiet", tag_ref]).returncode == 0:
        if git("diff", tag_ref, "HEAD", "--", "src/main", "pom.xml"):
            raise ValueError(f"Version {version} is already tagged. Add a new changelog version before changing the product")
    final = checked_notes(version, os.getenv("CUSTOM_NOTES", "").strip() or entry)
    if publishing:
        DIST.mkdir(exist_ok=True)
        (DIST / "notes.md").write_text(final)
    if os.getenv("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a") as output:
            print(f"version={version}\nchannel={channel}", file=output)
    print(f"Validated ServerTransferScreen {version} ({channel})")


def verify_test_reports():
    reports = list(Path("target/surefire-reports").glob("TEST-*.xml"))
    total = 0
    for report in reports:
        suite = ET.parse(report).getroot()
        total += int(suite.attrib["tests"])
        if any(int(suite.attrib[key]) for key in ("errors", "failures", "skipped")):
            raise ValueError(f"{report}: every test must run and pass")
    if not total:
        raise ValueError("No executed tests. Run a full clean verify build")
    print(f"Verified {total} executed tests with no skips or failures")


def verify_jars(version, directory=Path("target")):
    for platform in PLATFORMS:
        path = directory / filename(platform, version)
        with ZipFile(path) as jar:
            if jar.testzip():
                raise ValueError(f"Corrupt JAR: {path}")
            names = set(jar.namelist())
            entrypoint = "bukkit/BukkitTransferScreen.class" if platform == "paper" else "velocity/VelocityTransferScreen.class"
            required = {PACKAGE + entrypoint, PACKAGE + "common/Configuration.class",
                        PACKAGE + "common/Bridge.class", PACKAGE + "libs/yaml/Yaml.class",
                        *("defaults/" + f for f in ("config.yml", "messages.yml", "servers.yml"))}
            if required - names:
                raise ValueError(f"{path}: missing runtime files {sorted(required - names)}")
            forbidden = ("org/bukkit/", "com/velocitypowered/api/", "io/papermc/paper/",
                         PACKAGE + ("velocity/" if platform == "paper" else "bukkit/"))
            for name in names:
                if name.startswith(forbidden) and name.endswith(".class"):
                    raise ValueError(f"{path}: bundled external API or opposite platform: {name}")
                if name.endswith(".class"):
                    header = jar.read(name)[:8]
                    if len(header) != 8 or header[:4] != bytes.fromhex("cafebabe") or int.from_bytes(header[6:8], "big") > 65:
                        raise ValueError(f"{path}: invalid class or bytecode beyond Java 21: {name}")
            if platform == "paper":
                raw = jar.read("plugin.yml")
                spans = version_sources.backend_version(raw)
                if [raw[a:b].decode() for a, b in spans] != [version]:
                    raise ValueError("Incorrect embedded backend version")
                for value in (b"name: ServerTransferScreen", b"permission: transferscreen.admin", b"default: op", b"author: GitEpildev"):
                    if value not in raw:
                        raise ValueError("Missing administrator permission or author metadata")
                if "velocity-plugin.json" in names:
                    raise ValueError("Backend contains a proxy descriptor")
            else:
                meta = json.loads(jar.read("velocity-plugin.json"))
                if (meta["version"] != version or meta["authors"] != ["GitEpildev"] or "plugin.yml" in names
                        or meta["name"] != "ServerTransferScreen" or meta["id"] != "servertransferscreen"):
                    raise ValueError("Incorrect proxy descriptor")
        print(f"Verified {path}")


def bundle():
    prepare(True)
    version, _ = changelog_release()
    verify_test_reports()
    verify_jars(version)
    for platform in PLATFORMS:
        shutil.copy2(Path("target") / filename(platform, version), DIST)
    (DIST / "SHA256SUMS").write_text(manifest(DIST, version))
    (DIST / "provenance.json").write_text(json.dumps({"version": version, "commit": git("rev-parse", "HEAD"),
        "repository": os.getenv("GITHUB_REPOSITORY", "gitEpildev/ServerTransferScreen"),
        "run_id": os.getenv("GITHUB_RUN_ID", "local")}, indent=2) + "\n")


def verify_bundle(directory, version):
    expected = {filename(p, version) for p in PLATFORMS} | {"SHA256SUMS", "notes.md", "provenance.json"}
    if expected != {p.name for p in directory.iterdir()}:
        raise ValueError("Unexpected or missing bundle files")
    if (directory / "SHA256SUMS").read_text() != manifest(directory, version):
        raise ValueError("Downloaded files differ from the build manifest")
    provenance = json.loads((directory / "provenance.json").read_text())
    if provenance["version"] != version or provenance["commit"] != git("rev-parse", "HEAD"):
        raise ValueError("Bundle provenance differs from the checked source")
    if provenance["repository"] != os.getenv("GITHUB_REPOSITORY", "gitEpildev/ServerTransferScreen"):
        raise ValueError("Bundle belongs to another repository")
    checked_notes(version, (directory / "notes.md").read_text())
    verify_jars(version, directory)


if __name__ == "__main__":
    try:
        command, *args = sys.argv[1:]
        if command == "version":
            print(changelog_release()[0])
        elif command == "sync-version":
            print("Synchronised:", *version_sources.apply(changelog_release()[0], write=True))
        elif command in ("check", "prepare"):
            prepare(command == "prepare")
        elif command == "bundle":
            bundle()
        elif command == "verify-bundle":
            verify_bundle(Path(args[0]), args[1])
        elif command == "verify":
            verify_jars(args[0])
        else:
            raise ValueError("Use version, sync-version, check, prepare, bundle, verify or verify-bundle")
    except (ValueError, OSError) as error:
        sys.exit(str(error))
