"""Fast repository checks adapted from TeleHop's validation workflow."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from version_sources import JAVA_TOKENS


def require_success(results):
    if not results or any(job.get("result") != "success" for job in results.values()):
        raise ValueError(f"Every mandatory job must run and succeed: {results}")


def reports():
    suites = list(Path("target/surefire-reports").glob("TEST-*.xml"))
    if not suites:
        raise ValueError("Missing JUnit results")
    totals = {key: 0 for key in ("tests", "failures", "errors", "skipped")}
    for path in suites:
        root = ET.parse(path).getroot()
        for key in totals:
            totals[key] += int(root.attrib[key])
    if not totals["tests"] or any(totals[key] for key in ("failures", "errors", "skipped")):
        raise ValueError(f"Every test must execute and pass: {totals}")
    coverage = ET.parse("target/site/jacoco/jacoco.xml").getroot()
    lines = coverage.find("counter[@type='LINE']")
    covered, missed = int(lines.attrib["covered"]), int(lines.attrib["missed"])
    summary = f"### Test results\n\n{totals['tests']} tests passed, none skipped.\n\nUnit-test line coverage: {covered}/{covered + missed} ({covered / (covered + missed):.1%}). Runtime tests add separate integration coverage.\n"
    print(summary)
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as handle:
            handle.write(summary)


def repository():
    files = subprocess.check_output(["git", "ls-files", "-co", "--exclude-standard", "-z"], text=True).split("\0")
    for name in set(files) - {""}:
        path = Path(name)
        if not path.is_file():
            continue
        if path.suffix == ".jar" or any(part in ("target", "release-bundle", "dist") for part in path.parts):
            raise ValueError(f"Generated build output must not be committed: {name}")
        if path.suffix in (".java", ".md", ".yml", ".xml", ".properties"):
            if re.search(r"[\u2013\u2014]", path.read_text()):
                raise ValueError(f"Use regular hyphens: {name}")
        if name.startswith("src/main/") and path.suffix == ".java" and re.search(r"\b(?:TODO|FIXME)\b", path.read_text()):
            raise ValueError(f"Resolve unfinished source comments: {name}")
        if path.suffix == ".java" and any(token.group().startswith(b"/*")
                for token in JAVA_TOKENS.finditer(path.read_bytes())):
            raise ValueError(f"Use short // comments: {name}")
    readme = Path("README.md").read_text()
    descriptor = Path("src/main/resources/plugin.yml").read_text()
    for identifier in ("transferscreen.admin", "btransferscreen", "btscreen", "transferscreen", "vtransferscreen", "tscreen"):
        if identifier not in readme:
            raise ValueError(f"Undocumented command or permission: {identifier}")
    if "default: op" not in descriptor:
        raise ValueError("Backend administration must default to operators")
    print("Repository policy, source hygiene and command references passed")


if __name__ == "__main__":
    try:
        command = sys.argv[1]
        if command == "gate":
            require_success(json.loads(os.environ["RESULTS"]))
        elif command == "reports":
            reports()
        elif command == "title":
            if not re.fullmatch(r"(?:feat|fix|docs|style|refactor|perf|test|chore|ci|build|revert)(?:\([\w.-]+\))?!?: [A-Z].+", os.environ["PR_TITLE"]):
                raise ValueError("Use a conventional PR title, for example ci: Add verified release preparation")
        else:
            repository()
    except ValueError as error:
        sys.exit(str(error))
