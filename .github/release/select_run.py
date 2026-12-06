"""Select only a successful, current main push for privileged publication."""
import json
import os
from pathlib import Path
import sys
from ci_status import api


def validate(run, repo, main_sha, jobs):
    if (run.get("head_repository", {}).get("full_name") != repo or run.get("event") != "push"
            or run.get("head_branch") != "main" or run.get("head_sha") != main_sha
            or run.get("status") != "completed" or run.get("conclusion") != "success"):
        raise ValueError("Publication requires the successful push run for the current main commit")
    if not jobs or any(job.get("conclusion") != "success" for job in jobs):
        raise ValueError("Every CI job must complete successfully; missing, skipped and cancelled jobs block publication")
    if sum(job.get("name") == "Release readiness" for job in jobs) != 1:
        raise ValueError("Missing unique Release readiness gate")


def validate_security(runs, repo, sha):
    matches = [run for run in runs if run.get("head_sha") == sha and run.get("event") == "push"
               and run.get("head_repository", {}).get("full_name") == repo and run.get("head_branch") == "main"]
    if not matches:
        raise ValueError("CodeQL is enabled but no matching main push scan exists")
    latest = max(matches, key=lambda run: run["id"])
    if latest.get("status") != "completed" or latest.get("conclusion") != "success":
        raise ValueError("Enabled CodeQL scan must pass before publication; retry after it succeeds")


def select():
    repo = os.environ["GITHUB_REPOSITORY"]
    root = f"repos/{repo}"
    event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())
    main_sha = api(root + "/commits/main")["sha"]
    if os.environ["GITHUB_EVENT_NAME"] == "workflow_run":
        candidate = event["workflow_run"]
    else:
        if os.environ["GITHUB_REF"] != "refs/heads/main":
            raise ValueError("Dispatch release from main only")
        runs = api(root + f"/actions/workflows/ci.yml/runs?branch=main&event=push&head_sha={main_sha}&per_page=100")["workflow_runs"]
        if not runs:
            raise ValueError("No main push build exists")
        candidate = max(runs, key=lambda run: run["id"])
    run = api(root + f"/actions/runs/{candidate['id']}")
    workflow = api(root + "/actions/workflows/ci.yml")
    if run["workflow_id"] != workflow["id"]:
        raise ValueError("Unexpected workflow identity")
    jobs = []
    for page in range(1, 20):
        batch = api(root + f"/actions/runs/{run['id']}/jobs?filter=latest&per_page=100&page={page}")["jobs"]
        jobs.extend(batch)
        if len(batch) < 100:
            break
    else:
        raise ValueError("Too many jobs to verify safely")
    validate(run, repo, main_sha, jobs)
    if os.getenv("CODEQL_ENABLED") == "true":
        scans = api(root + f"/actions/workflows/codeql.yml/runs?branch=main&event=push&head_sha={main_sha}&per_page=100")["workflow_runs"]
        validate_security(scans, repo, main_sha)
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"sha={main_sha}\nrun_id={run['id']}", file=output)
    print(f"Selected {main_sha} from {run['html_url']}")


if __name__ == "__main__":
    try:
        select()
    except ValueError as error:
        sys.exit(str(error))
