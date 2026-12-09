"""Read-only CI supervisor. Never executes logs or modifies repository code."""
import json
import os
import re
import sys
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

TARGET_BRANCH = "feature/v4-openphone-engine"
TARGET_WORKFLOW = 445653169
API = "https://api.github.com"
TERMINAL = {"failure", "timed_out", "action_required", "startup_failure", "cancelled", "stale"}

def get_json(repo, path, params=None):
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo):
        raise ValueError("Invalid repository")
    url = f"{API}/repos/{repo}/{path}"
    if params:
        url += "?" + urlencode(params)
    headers = {"Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "NAMA-Supervisor"}
    if os.environ.get("GH_TOKEN"):
        headers["Authorization"] = "Bearer " + os.environ["GH_TOKEN"]
    with urlopen(Request(url, headers=headers), timeout=30) as response:
        return json.load(response)

def classify(job, step):
    if job == "v4_device_qa":
        if step == "Run Android accessibility scroll regression":
            return "android_accessibility_regression"
        return "android_emulator_or_fixture"
    if job == "contracts":
        if "Compile Android" in step:
            return "android_compilation"
        return "engine_contracts"
    if job in {"v4_qa_apk", "audio_qa_apk"}:
        if "Sign" in step or "signing" in step:
            return "signing_or_configuration"
        return "apk_build"
    return "unclassified_ci_failure"

def make_report(repo, run, jobs):
    if not run:
        return {"schema": 1, "state": "no_run", "branch": TARGET_BRANCH, "repair": "disabled"}
    failures = []
    for job in jobs:
        if job.get("conclusion") not in TERMINAL:
            continue
        failed_steps = [s["name"] for s in job.get("steps", []) if s.get("conclusion") in TERMINAL]
        for step in failed_steps or ["(no failed step reported)"]:
            failures.append({"job_id": job["id"], "job": job["name"], "step": step, "category": classify(job["name"], step)})
    if run.get("status") != "completed":
        state = "pending"
    elif run.get("conclusion") == "success":
        state = "ci_passed"
    elif run.get("conclusion") in TERMINAL:
        state = "needs_diagnosis"
    else:
        state = "inconclusive"
    return {"schema": 1, "state": state, "branch": TARGET_BRANCH, "run_id": run["id"],
            "run_attempt": run.get("run_attempt"), "head_sha": run.get("head_sha"),
            "run_url": f"https://github.com/{repo}/actions/runs/{run['id']}",
            "conclusion": run.get("conclusion"), "failures": failures,
            "jobs": [{"name": j["name"], "conclusion": j.get("conclusion"), "status": j.get("status")} for j in jobs],
            "repair": "disabled", "device_verified": False}

def inspect(repo):
    runs = get_json(repo, f"actions/workflows/{TARGET_WORKFLOW}/runs", {"branch": TARGET_BRANCH, "per_page": 1})["workflow_runs"]
    if not runs:
        return make_report(repo, None, [])
    run = runs[0]
    if run["head_branch"] != TARGET_BRANCH or run["head_repository"]["full_name"].lower() != repo.lower():
        raise ValueError("Unexpected workflow run source")
    jobs = []
    page = 1
    while True:
        data = get_json(repo, f"actions/runs/{run['id']}/jobs", {"filter": "latest", "per_page": 100, "page": page})
        batch = data["jobs"]
        jobs.extend(batch)
        if len(batch) < 100:
            break
        page += 1
    return make_report(repo, run, jobs)

def main():
    repo = os.environ["GITHUB_REPOSITORY"]
    report = inspect(repo)
    output = Path("supervisor-report.json")
    output.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print("Supervisor state:", report["state"])
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            summary.write("## NAMA Supervisor\n\n")
            summary.write(f"State: **{report['state']}**\n\n")
            summary.write("Automatic repair is disabled. CI success is not proof of success on the user's phone.\n\n")
            if "run_id" in report:
                summary.write(f"Monitored run: {report['run_id']}\n\n")
            for category in sorted({f["category"] for f in report.get("failures", [])}):
                summary.write(f"- {category}\n")

if __name__ == "__main__":
    main()
