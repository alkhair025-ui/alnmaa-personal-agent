"""Read-only immediate supervisor handoff after V4 CI prerequisites."""
import json
import os
import re
from pathlib import Path
from urllib.request import Request, urlopen

STAGES = ("contracts", "v4_device_qa", "v4_qa_apk")
VALID = {"success", "failure", "cancelled", "skipped"}

def build_report(needs, jobs, identity):
    results = {}
    for stage in STAGES:
        result = needs.get(stage, {}).get("result")
        if result not in VALID:
            raise ValueError("Missing or invalid stage result: " + stage)
        results[stage] = result
    if any(results[s] in {"failure", "cancelled"} for s in STAGES):
        state = "needs_diagnosis"
    elif any(results[s] != "success" for s in STAGES[:2]):
        state = "inconclusive"
    elif results["v4_qa_apk"] == "success":
        state = "ci_passed_apk_job"
    else:
        state = "ci_passed_no_apk"
    failures = []
    for job in jobs:
        name = job.get("name")
        if name not in STAGES or results[name] not in {"failure", "cancelled"}:
            continue
        for step in job.get("steps", []):
            if step.get("conclusion") in {"failure", "cancelled", "timed_out"}:
                failures.append({"job": name, "job_id": job.get("id"), "step": step.get("name"), "conclusion": step.get("conclusion")})
    return {"schema": 1, **identity, "state": state, "trigger": "upstream_jobs_completed",
            "stages": results, "failed_steps": failures,
            "automatic_repair": "disabled", "signed_artifact_verified": False,
            "physical_device_verified": False}

def get_jobs(repo, run, attempt):
    if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", repo) or run <= 0 or attempt <= 0:
        raise ValueError("Invalid run identity")
    jobs = []
    page = 1
    while True:
        url = f"https://api.github.com/repos/{repo}/actions/runs/{run}/attempts/{attempt}/jobs?per_page=100&page={page}"
        headers = {"Accept": "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28", "Authorization": "Bearer " + os.environ["GH_TOKEN"], "User-Agent": "NAMA-Supervisor"}
        with urlopen(Request(url, headers=headers), timeout=30) as r:
            batch = json.load(r)["jobs"]
        jobs.extend(batch)
        if len(batch) < 100:
            return jobs
        page += 1

def main():
    repo = os.environ["GITHUB_REPOSITORY"]
    run = int(os.environ["GITHUB_RUN_ID"])
    attempt = int(os.environ["GITHUB_RUN_ATTEMPT"])
    needs = json.loads(os.environ["NAMA_CI_NEEDS_JSON"])
    identity = {"run_id": run, "run_attempt": attempt, "head_sha": os.environ["GITHUB_SHA"], "ref": os.environ["GITHUB_REF"]}
    report = build_report(needs, get_jobs(repo, run, attempt), identity)
    Path("supervisor-ci-report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("NAMA Supervisor:", report["state"])
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
        f.write("## NAMA Supervisor — completed prerequisite stages\n\n")
        f.write("State: **" + report["state"] + "**\n\n")
        for name, result in report["stages"].items():
            f.write("- " + name + ": " + result + "\n")
        f.write("\nAutomatic repair is disabled. Artifact and physical-device verification are not claimed.\n")

if __name__ == "__main__":
    main()
