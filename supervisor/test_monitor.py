import unittest
from monitor import make_report, classify

REPO = "alkhair025-ui/alnmaa-personal-agent"
RUN = {"id": 48302240859, "run_attempt": 1, "head_sha": "example", "status": "completed", "conclusion": "failure"}
JOB = {"id": 148297984205, "name": "v4_device_qa", "status": "completed", "conclusion": "failure", "steps": [{"name": "Run Android accessibility scroll regression", "conclusion": "failure"}]}

class SupervisorTests(unittest.TestCase):
    def test_real_failure_shape(self):
        r = make_report(REPO, RUN, [JOB])
        self.assertEqual(r["state"], "needs_diagnosis")
        self.assertEqual(r["failures"][0]["category"], "android_accessibility_regression")
        self.assertEqual(r["repair"], "disabled")
        self.assertFalse(r["device_verified"])
    def test_pending_is_not_success(self):
        self.assertEqual(make_report(REPO, {**RUN, "status": "in_progress"}, [])["state"], "pending")
    def test_success_is_not_device_verification(self):
        r = make_report(REPO, {**RUN, "conclusion": "success"}, [])
        self.assertEqual(r["state"], "ci_passed")
        self.assertFalse(r["device_verified"])
    def test_skipped_is_not_failure(self):
        r = make_report(REPO, RUN, [{"id": 1, "name": "v4_qa_apk", "status": "completed", "conclusion": "skipped"}])
        self.assertEqual(r["failures"], [])
    def test_no_run(self):
        self.assertEqual(make_report(REPO, None, [])["state"], "no_run")
    def test_signing(self):
        self.assertEqual(classify("v4_qa_apk", "Require stable signing configuration"), "signing_or_configuration")
    def test_unknown_is_not_success(self):
        self.assertEqual(make_report(REPO, {**RUN, "conclusion": "neutral"}, [])["state"], "inconclusive")

if __name__ == "__main__":
    unittest.main()
