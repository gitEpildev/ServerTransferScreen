# Release preparation and automation

ServerTransferScreen keeps one release version for its Bukkit and Velocity distributions. The newest dated entry in `CHANGELOG.md` is the version source. The first release is **1.0.0**.

## Preparing a change

1. Add a concrete entry headed `## [X.Y.Z] - YYYY-MM-DD` to `CHANGELOG.md`. Keep existing history. Use `-alpha.N` or `-beta.N` for a prerelease.
2. Run the commands below. Version synchronisation updates the Maven project, both plugin descriptors, startup messages, default configuration header and current download references. It preserves dependency versions, comments and historical guides.
3. Review and commit the changes on the active version branch. For the first release this is `v1.0.0`. Open a pull request with a conventional title, such as `feat: Add destination aliases for 1.1.0`.
4. Merge only after **Release readiness** and the pull request checks pass for the current revision.
5. The merged main commit runs the full checks again. **Verified release** then publishes its tested files automatically if that version is new.

```sh
npm ci --prefix .github/release --ignore-scripts --no-audit --no-fund
python3 .github/release/prepare.py sync-version
python3 .github/release/prepare.py check
python3 -m unittest discover -v -s .github/release
mvn -B -ntp clean verify
python3 .github/release/prepare.py bundle
```

The **Prepare release** Actions workflow provides the same version patch and validated notes as downloadable artefacts. It exports a patch for review with read-only repository permissions. Apply its patch to the release branch and review it before merging.

## Required checks

| Check | What it establishes |
| --- | --- |
| Repository validation | Dated changelog, consistent versions, UK spelling in release prose, no long dashes, documentation links, command references and no generated build files |
| Workflow validation | Pinned Actionlint validates workflow syntax, expressions and shell steps |
| Java 21 and Java 25 | Compilation, Checkstyle, every JUnit test, JaCoCo reports and at least 75% unit-test line coverage |
| Configuration preservation | Custom settings survive loading in proxy and standalone modes; missing optional settings retain defaults; invalid existing files are preserved for recovery |
| Distribution checks | Downloaded Bukkit and Velocity JARs have matching checksums, source commit, metadata, Java 21 bytecode, defaults and administrator permissions |
| Runtime matrix | Pinned Paper and Velocity builds, plus the supported CraftBukkit and Spigot releases |
| Network fixture | Two proxies, shared backends, Multiverse, destination/failure text, ordinary-player command denial and reconnection handling |
| Release-policy regression tests | Failed, skipped or missing checks block publication; wrong tags, changed downloads and partial upload retries are exercised |

The aggregate gate runs even when a dependency fails. A failed, skipped or cancelled mandatory job cannot produce a successful **Release readiness** result. Builds and pull requests have read-only repository access. Only the final trusted publication job receives permission to create tags and releases.

The original runtime qualification limits still apply, particularly graphical client checks and the unavailable headless client schemas for some newer versions. See [verification](verification.md).

## Publication and retries

The release workflow accepts only the current `main` commit from a successful push run of this repository's build workflow. It checks every job and the aggregate gate, downloads that run's original `verified-build` bundle and verifies its provenance. The Java 21 job produces the release JARs and their checksum manifest. Java 25 also compiles and tests both platforms. Its compiler and JAR metadata can produce different bytes. Use the Java 21 release bundle to verify a download.

A GitHub release is staged as a draft, its two files and `SHA256SUMS` are uploaded, and downloaded bytes are compared with the tested bundle before publication. The tag, title, version and notes must agree. Existing published bytes are never overwritten. Incomplete draft uploads can be resumed by rerunning the original workflow. A tag pointing elsewhere or changed bytes stop the release.

Documentation-only and workflow-only changes may retain the current published version and do not replace its release. Product or packaging changes under a published version are rejected and require a new version. Do not move a published tag. Correct a bad release with a new version.

To retry publication after a temporary service failure, dispatch **Verified release** from `main`. It selects the latest successful push build of that exact commit. Keep that main revision available until an incomplete publication has been resolved. If another commit has superseded it, review the existing draft and prepare a new release rather than moving its tag.

## Branches and tags

The upstream branches are `main` and the active version branch, currently `v1.0.0`. Maintainers update the version branch and open its pull request into `main`. External contributors work in a fork. Review dependency updates on the active version branch. Keep automatic deletion of merged branches off so the version branch survives a merge.

The release tag also uses `v1.0.0`. For scripts, use `refs/heads/v1.0.0` for the working branch and `refs/tags/v1.0.0` for the published snapshot. The publisher creates the tag only after the required checks succeed.

## Optional integrations

Set `CODEQL_ENABLED=true` when code scanning is available. Publication then requires a successful scan for the exact main commit.

To enable Modrinth publication, set the repository variables `MODRINTH_PROJECT_ID` and `MODRINTH_ENABLED=true`, and store `MODRINTH_TOKEN` as an Actions secret. The publisher verifies the project and versions before publication and uploads one entry for each platform. Use the [project listing](modrinth.md) for the description.
