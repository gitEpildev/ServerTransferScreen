"""Negative tests for the release controls adapted from TeleHop."""
from contextlib import chdir
import json
import os
from pathlib import Path
import shutil
import tempfile
import unittest
from unittest.mock import patch

import artefacts
import candidate
import compatibility
import policy
import prepare
import publish
import select_run
import version_sources

ROOT = Path(__file__).resolve().parents[2]


class GateTests(unittest.TestCase):
    def test_release_tag_must_match_and_published_versions_are_immutable(self):
        from types import SimpleNamespace
        self.assertEqual("v1.0.0", artefacts.release_tag("1.0.0"))
        with patch.dict(os.environ, TAG_NAME="legacy-v1.0.0", REQUEST_VERSION="", CHANGE_BASE=""), \
             self.assertRaisesRegex(ValueError, "tag disagrees"):
            prepare.prepare(False)
        with patch.dict(os.environ, TAG_NAME="v1.0.0", REQUEST_VERSION="", CHANGE_BASE=""), \
             patch.object(prepare, "changelog_release", return_value=("1.0.0", "- Added presentation.")), \
             patch.object(prepare, "source_versions"), \
             patch.object(prepare.subprocess, "run", return_value=SimpleNamespace(returncode=0)) as refs, \
             patch.object(prepare, "git", return_value="modified product"), \
             self.assertRaisesRegex(ValueError, "already tagged"):
            prepare.prepare(False)
        self.assertEqual("refs/tags/v1.0.0", refs.call_args.args[0][-1])

    def test_enabled_security_scan_must_pass_for_the_same_commit(self):
        run = {"head_sha": "sha", "head_repository": {"full_name": "owner/repo"}, "head_branch": "main",
               "event": "push", "id": 1, "status": "completed", "conclusion": "success"}
        select_run.validate_security([run], "owner/repo", "sha")
        for changes in ({"conclusion": "failure"}, {"conclusion": "skipped"}, {"status": "in_progress"},
                        {"event": "pull_request"}, {"head_sha": "old"}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                select_run.validate_security([run | changes], "owner/repo", "sha")

    def test_every_non_success_result_blocks(self):
        for result in ("failure", "cancelled", "skipped", None, "queued"):
            with self.subTest(result=result), self.assertRaises(ValueError):
                policy.require_success({"build": {"result": "success"}, "runtime": {"result": result}})
        with self.assertRaises(ValueError):
            policy.require_success({})
        policy.require_success({"build": {"result": "success"}})

    def test_only_the_current_successful_main_push_can_publish(self):
        run = {"head_repository": {"full_name": "owner/ServerTransferScreen"}, "head_sha": "a" * 40,
               "head_branch": "main", "event": "push", "status": "completed", "conclusion": "success"}
        jobs = [{"name": "Release readiness", "conclusion": "success"}]
        select_run.validate(run, "owner/ServerTransferScreen", "a" * 40, jobs)
        for changes in ({"head_sha": "b" * 40}, {"event": "pull_request"}, {"head_branch": "feature"},
                        {"head_repository": {"full_name": "other/repo"}}, {"conclusion": "failure"},
                        {"conclusion": "cancelled"}, {"status": "in_progress"}):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                select_run.validate(run | changes, "owner/ServerTransferScreen", "a" * 40, jobs)
        for bad in ([], [{"name": "build", "conclusion": "success"}], jobs * 2,
                    jobs + [{"name": "runtime", "conclusion": "skipped"}]):
            with self.subTest(jobs=bad), self.assertRaises(ValueError):
                select_run.validate(run, "owner/ServerTransferScreen", "a" * 40, bad)

    def test_skipped_failed_missing_and_empty_junit_results_block(self):
        with tempfile.TemporaryDirectory() as tmp, chdir(tmp):
            report = Path("target/surefire-reports/TEST-example.xml")
            report.parent.mkdir(parents=True)
            with self.assertRaises(ValueError):
                prepare.verify_test_reports()
            for field in ("tests", "failures", "errors", "skipped"):
                attrs = {"tests": 1, "failures": 0, "errors": 0, "skipped": 0}
                attrs[field] = 0 if field == "tests" else 1
                report.write_text('<testsuite ' + ' '.join(f'{k}="{v}"' for k, v in attrs.items()) + '/>')
                with self.subTest(field=field), self.assertRaises(ValueError):
                    prepare.verify_test_reports()
            report.write_text('<testsuite tests="2" failures="0" errors="0" skipped="0"/>')
            prepare.verify_test_reports()

    def test_invalid_version_and_channel_are_rejected(self):
        for version, channel in (("1.00.0", ""), ("$(touch bad)", ""), ("1.0.0-beta.01", ""),
                                 ("1.0.0-beta.1", "release"), ("1.0.0", "alpha")):
            with self.subTest(version=version), self.assertRaises(ValueError):
                prepare.release_version(version, channel)
        self.assertEqual(("1.0.0-beta.1", "beta"), prepare.release_version("1.0.0-beta.1"))

    def test_all_published_game_versions_have_pinned_server_checks(self):
        self.assertEqual(set(compatibility.INVENTORY["buildtools"]), set(compatibility.game_versions("paper")))
        self.assertEqual(["paper", "bukkit", "spigot"], compatibility.platform_loaders("paper"))
        self.assertEqual(["velocity"], compatibility.platform_loaders("velocity"))


class VersionTests(unittest.TestCase):
    def fixture(self):
        tmp = self.enterContext(tempfile.TemporaryDirectory())
        paths = [Path("pom.xml"), version_sources.BACKEND, *version_sources.DISPLAY_FILES]
        for path in paths:
            (Path(tmp) / path).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / path, Path(tmp) / path)
        self.enterContext(chdir(tmp))
        return set(paths)

    def test_sync_updates_both_plugins_and_downloads_without_changing_dependencies(self):
        paths = self.fixture()
        old = {path: path.read_bytes() for path in paths}
        import xml.etree.ElementTree as ET
        baseline = ET.parse("pom.xml").getroot().findtext("{*}version")
        target = f"{int(baseline.split('.')[0]) + 1}.0.0-beta.1"
        with self.assertRaisesRegex(ValueError, "sync-version"):
            version_sources.apply(target)
        changed = version_sources.apply(target, write=True)
        self.assertEqual(paths, set(changed))
        self.assertIn(b'<version>3.13.0</version>', Path("pom.xml").read_bytes())
        self.assertIn(f'B-ServerTransferScreen-{target}.jar'.encode(), Path("README.md").read_bytes())
        version_sources.apply(target)
        self.assertEqual([], version_sources.apply(target, write=True))
        version_sources.apply(baseline, write=True)
        self.assertEqual(old, {path: path.read_bytes() for path in paths})

    def test_ambiguous_metadata_does_not_partially_change_any_file(self):
        paths = self.fixture()
        version_sources.BACKEND.write_text(version_sources.BACKEND.read_text() + '\nversion: bad\n')
        old = {path: path.read_bytes() for path in paths}
        with self.assertRaises(ValueError):
            version_sources.apply("1.1.0", write=True)
        self.assertEqual(old, {path: path.read_bytes() for path in paths})

    def test_failed_replace_restores_already_written_files(self):
        paths = self.fixture()
        old = {path: path.read_bytes() for path in paths}
        original = Path.replace
        fail = True

        def replace(path, target):
            nonlocal fail
            if target == version_sources.BACKEND and fail:
                fail = False
                raise OSError("simulated disk failure")
            return original(path, target)

        with patch.object(Path, "replace", replace), self.assertRaises(OSError):
            version_sources.apply("1.1.0", write=True)
        self.assertEqual(old, {path: path.read_bytes() for path in paths})
        self.assertFalse(list(Path('.').rglob('.transferscreen-version-*')))


class PublishTests(unittest.TestCase):
    def test_modrinth_retry_resumes_the_missing_platform_without_duplicates(self):
        import hashlib
        records, uploads = [], []
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            for platform in artefacts.PLATFORMS:
                (directory / artefacts.filename(platform, "1.0.0")).write_bytes(platform.encode())
            (directory / "notes.md").write_text("Checked notes")

            def api(route, *args):
                if route != "version":
                    return list(records)
                metadata = json.loads(args[1].removeprefix("data="))
                platform = "velocity" if "velocity" in metadata["loaders"] else "paper"
                uploads.append(platform)
                if uploads == ["paper", "velocity"]:
                    raise RuntimeError("temporary upload error")
                name = artefacts.filename(platform, "1.0.0")
                record = metadata | {"id": platform, "files": [{"filename": name, "primary": True,
                    "hashes": {"sha512": hashlib.sha512((directory / name).read_bytes()).hexdigest()}}]}
                records.append(record)
                return record

            with patch.dict(os.environ, MODRINTH_PROJECT_ID="example"), patch.object(publish, "CANONICAL", directory), \
                 patch.object(publish, "mod_api", api):
                with self.assertRaisesRegex(RuntimeError, "temporary"):
                    publish.modrinth("1.0.0", "release")
                publish.modrinth("1.0.0", "release")
                publish.modrinth("1.0.0", "release")
                self.assertEqual(["paper", "velocity", "velocity"], uploads)
                records[0]["loaders"] = ["fabric"]
                with self.assertRaisesRegex(ValueError, "loaders"):
                    publish.modrinth("1.0.0", "release")

    def test_existing_release_uses_tag_when_a_version_branch_has_the_same_name(self):
        version = "1.0.0"
        ref = "refs/tags/v1.0.0"
        with tempfile.TemporaryDirectory() as tmp:
            output = Path(tmp) / "outputs"
            with patch.dict(os.environ, GITHUB_OUTPUT=str(output), GITHUB_REPOSITORY="owner/plugin"), \
                 patch.object(candidate, "git", side_effect=["new", "published", ""]) as git, \
                 patch.object(candidate, "api", return_value={"sha": "new"}), \
                 patch.object(candidate, "changelog_release", return_value=(version, "")), \
                 patch.object(candidate, "source_versions"), patch.object(candidate, "verify_bundle"), \
                 patch.object(candidate, "release", return_value={"isDraft": False}):
                candidate.candidate()
            self.assertEqual([args.args for args in git.call_args_list], [
                ("rev-parse", "HEAD"), ("rev-parse", ref + "^{commit}"),
                ("diff", ref, "HEAD", "--", "src/main", "pom.xml")])
            self.assertIn("publish=false", output.read_text())

    def test_changed_main_stops_before_any_publication(self):
        with patch.dict(os.environ, GITHUB_REPOSITORY="owner/ServerTransferScreen"), \
             patch.object(candidate, "git", return_value="old"), \
             patch.object(candidate, "api", return_value={"sha": "new"}), \
             patch.object(candidate, "release") as remote:
            with self.assertRaisesRegex(ValueError, "Main changed"):
                candidate.candidate()
            remote.assert_not_called()

    def test_bundle_provenance_and_corruption_are_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            for platform in artefacts.PLATFORMS:
                (directory / artefacts.filename(platform, "1.0.0")).write_bytes(platform.encode())
            (directory / "notes.md").write_text("- Added configurable transfer messages.")
            (directory / "SHA256SUMS").write_text(publish.manifest(directory, "1.0.0"))
            provenance = {"version": "1.0.0", "commit": "sha", "repository": "owner/ServerTransferScreen"}
            path = directory / "provenance.json"
            path.write_text(json.dumps(provenance))
            with patch.dict(os.environ, GITHUB_REPOSITORY="owner/ServerTransferScreen"), \
                 patch.object(prepare, "git", return_value="sha"), patch.object(prepare, "verify_jars"):
                prepare.verify_bundle(directory, "1.0.0")
                for field in ("version", "commit", "repository"):
                    path.write_text(json.dumps(provenance | {field: "wrong"}))
                    with self.subTest(field=field), self.assertRaises(ValueError):
                        prepare.verify_bundle(directory, "1.0.0")
                path.write_text(json.dumps(provenance))
                (directory / artefacts.filename("paper", "1.0.0")).write_bytes(b"changed")
                with self.assertRaisesRegex(ValueError, "manifest"):
                    prepare.verify_bundle(directory, "1.0.0")

    def test_partial_draft_resumes_and_published_bytes_are_never_replaced(self):
        for draft in (True, False):
            with self.subTest(draft=draft), tempfile.TemporaryDirectory() as tmp:
                dist = Path(tmp)
                canonical = dist / "github"
                names = [artefacts.filename(p, "1.0.0") for p in artefacts.PLATFORMS]
                for name in names:
                    (dist / name).write_bytes(name.encode())
                (dist / "notes.md").write_text("Notes")
                (dist / "SHA256SUMS").write_text(publish.manifest(dist, "1.0.0"))
                existing = {"name": "ServerTransferScreen 1.0.0", "isDraft": draft, "isPrerelease": False,
                    "body": "Notes", "assets": [{"name": n, "state": "uploaded"} for n in ([names[0]] if draft else names + ["SHA256SUMS"])]}

                def run(args, check):
                    if args[2] == "download":
                        name = args[args.index("-p") + 1]
                        shutil.copy2(dist / name, canonical / name)

                with patch.dict(os.environ, GITHUB_REPOSITORY="owner/ServerTransferScreen"), \
                     patch.object(publish, "DIST", dist), patch.object(publish, "CANONICAL", canonical), \
                     patch.object(publish, "git", return_value="sha"), \
                     patch.object(publish, "gh_json", return_value={"object": {"type": "commit", "sha": "sha"}}), \
                     patch.object(publish, "release", return_value=existing), patch.object(publish, "verify_jars"), \
                     patch.object(publish.subprocess, "run", side_effect=run) as calls:
                    publish.github("1.0.0", "release")
                    actions = [call.args[0][2] for call in calls.call_args_list]
                    self.assertEqual(2 if draft else 0, actions.count("upload"))
                    self.assertEqual(1 if draft else 0, actions.count("edit"))
                    with patch.object(publish, "git", return_value="wrong"), self.assertRaisesRegex(ValueError, "different commit"):
                        publish.github("1.0.0", "release")
                    (dist / names[0]).write_bytes(b"changed build")
                    def wrong_download(args, check):
                        run(args, check)
                        if args[2] == "download" and args[args.index("-p") + 1] == names[0]:
                            (canonical / names[0]).write_bytes(b"published original")
                    with patch.object(publish.subprocess, "run", side_effect=wrong_download), self.assertRaisesRegex(ValueError, "differs"):
                        publish.github("1.0.0", "release")

    def test_modified_manifest_cannot_publish(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            for platform in artefacts.PLATFORMS:
                (directory / artefacts.filename(platform, "1.0.0")).write_bytes(platform.encode())
            (directory / "SHA256SUMS").write_text("wrong")
            with patch.object(publish, "DIST", directory), patch.object(publish, "CANONICAL", directory), \
                 patch.object(publish.subprocess, "run") as calls:
                with self.assertRaisesRegex(ValueError, "Build manifest"):
                    publish.github_checksums("1.0.0", "v1.0.0", True, {})
                calls.assert_not_called()
