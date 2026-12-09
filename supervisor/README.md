# NAMA Supervisor — phase 1
A separate, read-only monitor for V4 Android CI. It reads the latest run of workflow 445653169 on feature/v4-openphone-engine and classifies failed jobs/steps. It produces structured evidence, not a claim that the user's physical phone was tested.

The initial workflow runs on changes to this branch. Scheduled and manual GitHub runs require the workflow to exist on the default branch; no merge is performed by this phase. CI uses the existing GitHub token with read-only permissions. No external AI API, paid calls, phone data, signing secrets, or raw logs are used.

## Next phase: bounded repair
A separately authorized coding agent (Codex or equivalent) can consume the report and inspect relevant failure evidence as untrusted data. Use a dedicated repair branch, at most three attempts per incident, full regression tests, and an explicit stop on repeated or ambiguous failures. Never alter signing, authentication, permissions, or test gates to make a failure disappear. Do not merge or deploy automatically until a separate reviewed policy permits it. No external AI calls until credentials and budget are configured. Successful CI does not replace necessary physical-device QA.

Run the tests locally: python3 -m unittest discover -s supervisor -p 'test_*.py'.
