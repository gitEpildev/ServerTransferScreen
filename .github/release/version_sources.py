"""Read and synchronise ServerTransferScreen's release fields without serialising unrelated source text."""
from dataclasses import dataclass
import os
from pathlib import Path
import re
import stat
import tempfile
import xml.etree.ElementTree as ET
from xml.parsers import expat

from changelog import VERSION

BACKEND = Path("src/main/resources/plugin.yml")
PROXY = Path("src/main/java/gitepildev/uk/epildevconnect/transferscreen/velocity/VelocityTransferScreen.java")
BUKKIT = Path("src/main/java/gitepildev/uk/epildevconnect/transferscreen/bukkit/BukkitTransferScreen.java")
DISPLAY_FILES = [PROXY, BUKKIT, Path("src/main/resources/defaults/config.yml"), Path("README.md"), Path("docs/verification.md"), Path("docs/setup.md"), Path("docs/modrinth.md"), Path("docs/README.md")]



@dataclass
class Source:
    path: Path
    original: bytes
    spans: list[tuple[int, int]]

    def updated(self, version):
        result = self.original
        for start, end in sorted(self.spans, reverse=True):
            value = self.original[start:end].decode()
            if not VERSION.fullmatch(value):
                raise ValueError(f"{self.path}: expected a literal ServerTransferScreen version, found {value!r}")
            result = result[:start] + version.encode("ascii") + result[end:]
        return result


def read(path):
    if path.is_symlink() or not path.resolve().is_relative_to(Path.cwd().resolve()):
        raise ValueError(f"Expected a repository file, found {path}")
    return path.read_bytes()


def pom_versions(path, contents):
    # Byte offsets preserve the original XML formatting.
    parser = expat.ParserCreate(namespace_separator="}")
    stack, opened, fields = [], [], {}
    targets = {("project", "version"), ("project", "parent", "version")}

    def start(name, attributes):
        stack.append(name.rsplit("}", 1)[-1])
        opened.append(parser.CurrentByteIndex)

    def end(name):
        location = tuple(stack)
        opening = opened.pop()
        stack.pop()
        if location not in targets:
            return
        scalar = re.fullmatch(rb"<(?:[\w.-]+:)?version\s*>\s*([^\s<>]+)\s*", contents[opening:parser.CurrentByteIndex])
        if not scalar or location in fields:
            raise ValueError(f"{path}: ambiguous value for {'/'.join(location)}")
        fields[location] = (opening + scalar.start(1), opening + scalar.end(1))

    parser.StartElementHandler, parser.EndElementHandler = start, end
    parser.Parse(contents, True)
    required = ("project", "version") if path == Path("pom.xml") else ("project", "parent", "version")
    if required not in fields:
        raise ValueError(f"{path}: missing {'/'.join(required)}")
    return list(fields.values())


def backend_version(contents):
    # Change only the top-level version; preserve formatting.
    declarations = list(re.finditer(rb"(?m)^(?:version|'version'|\"version\")[ \t]*:[^\r\n]*", contents))
    if len(declarations) != 1:
        raise ValueError(f"{BACKEND}: expected exactly one top-level version")
    line = declarations[0]
    scalar = re.fullmatch(rb"""[^:]+:[ \t]*(?P<q>['"]?)(?P<v>[^'"#\s]+)(?P=q)(?:[ \t]+\#.*)?[ \t]*""", line.group())
    if not scalar:
        raise ValueError(f"{BACKEND}: expected a scalar version")
    return [(line.start() + scalar.start("v"), line.start() + scalar.end("v"))]


JAVA_TOKENS = re.compile(rb'''//[^\r\n]*|/\*.*?\*/|"""(?:\\.|(?!""").)*"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|[\w$]+|[^\s]''', re.S)


def proxy_version(contents):
    tokens = [match for match in JAVA_TOKENS.finditer(contents) if not match.group().startswith((b"//", b"/*"))]
    values = [token.group() for token in tokens]
    annotations = [i for i in range(len(tokens) - 2) if values[i:i+3] == [b"@", b"Plugin", b"("]]
    if len(annotations) != 1:
        raise ValueError(f"{PROXY}: expected exactly one @Plugin annotation")
    start = annotations[0] + 3
    end = next((i for i in range(start, len(tokens)) if values[i] == b")"), None)
    if end is None:
        raise ValueError(f"{PROXY}: incomplete @Plugin annotation")
    versions = [i for i in range(start, end) if values[i] == b"version" and values[i-1] in (b"(", b",")]
    if len(versions) != 1:
        raise ValueError(f"{PROXY}: expected one version in the @Plugin annotation")
    i = versions[0]
    if i+2 >= end or values[i+1] != b"=" or not re.fullmatch(rb'"[^"\\]*"', values[i+2]) or values[i+3] not in (b",", b")"):
        raise ValueError(f"{PROXY}: expected a literal @Plugin version")
    return [(tokens[i+2].start()+1, tokens[i+2].end()-1)]


def sources():
    path = Path("pom.xml")
    data = read(path)
    root = ET.fromstring(data)
    if (root.findtext("{*}groupId") != "gitepildev.uk.epildevconnect"
            or root.findtext("{*}artifactId") != "servertransferscreen" or root.find("{*}modules") is not None):
        raise ValueError("Expected the single ServerTransferScreen Maven project")
    result = [Source(path, data, pom_versions(path, data))]
    for path, locate in ((BACKEND, backend_version), (PROXY, proxy_version)):
        data = read(path)
        result.append(Source(path, data, locate(data)))
    # Keep dependency versions and historical guides unchanged.
    for path in DISPLAY_FILES:
        data = read(path)
        pattern = rb"(?:ServerTransferScreen[ -]|Version |version-|version `)([0-9]+\.[0-9]+\.[0-9]+(?:-(?:alpha|beta)(?:\.[0-9]+)?)?)"
        spans = [(match.start(1), match.end(1)) for match in re.finditer(pattern, data)]
        if not spans:
            raise ValueError(f"{path}: missing labelled release version")
        existing = next((source for source in result if source.path == path), None)
        if existing:
            existing.spans.extend(spans)
        else:
            result.append(Source(path, data, spans))
    return result


def replacement(path, contents):
    with tempfile.NamedTemporaryFile(dir=path.parent, prefix=".transferscreen-version-", delete=False) as handle:
        temp = Path(handle.name)
        try:
            handle.write(contents)
            handle.flush()
            os.chmod(temp, stat.S_IMODE(path.stat().st_mode))
        except BaseException:
            temp.unlink(missing_ok=True)
            raise
    return temp


def apply(version, *, write=False):
    fields = sources()
    edits = [(source, source.updated(version)) for source in fields]
    changes = [(source, updated) for source, updated in edits if source.original != updated]
    if not write:
        if changes:
            errors = [f"{s.path}: found {', '.join(s.original[a:b].decode() for a, b in s.spans)}, expected {version}." for s, _ in changes]
            raise ValueError("\n".join(errors) + "\nRun python3 .github/release/prepare.py sync-version and review the changes.")
        return []
    staged, applied = {}, []
    try:
        for source, updated in changes:
            staged[source.path] = replacement(source.path, updated)
        for source in fields:
            if read(source.path) != source.original:
                raise ValueError(f"{source.path} changed while preparing the version update")
        for source, updated in changes:
            if read(source.path) != source.original:
                raise ValueError(f"{source.path} changed during the version update")
            staged[source.path].replace(source.path)
            applied.append((source, updated))
    except BaseException:
        for source, updated in reversed(applied):
            if source.path.read_bytes() == updated:
                replacement(source.path, source.original).replace(source.path)
        raise
    finally:
        for temp in staged.values():
            temp.unlink(missing_ok=True)
    return [source.path for source, _ in changes]
