"""Check the selected bundle; never recreate an existing published version."""
import os
import sys
from ci_status import api
from prepare import DIST, changelog_release, git, release_version, source_versions, verify_bundle
from publish import release
from artefacts import release_tag


def candidate():
    repo = os.environ["GITHUB_REPOSITORY"]
    sha = git("rev-parse", "HEAD")
    if api(f"repos/{repo}/commits/main")["sha"] != sha:
        raise ValueError("Main changed after selecting the build; the newer commit must pass first")
    version, _ = changelog_release()
    _, channel = release_version(version)
    source_versions(version)
    verify_bundle(DIST, version)
    existing = release(release_tag(version))
    publish = True
    if existing and not existing["isDraft"]:
        tag_ref = "refs/tags/" + release_tag(version)
        if git("rev-parse", tag_ref + "^{commit}") != sha:
            if git("diff", tag_ref, "HEAD", "--", "src/main", "pom.xml"):
                raise ValueError("Product changed under a published version; prepare a new version")
            publish = False
            print(f"Version {version} is already published. Documentation and workflow changes do not replace release assets")
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"version={version}\nchannel={channel}\npublish={str(publish).lower()}", file=output)


if __name__ == "__main__":
    try:
        candidate()
    except ValueError as error:
        sys.exit(str(error))
