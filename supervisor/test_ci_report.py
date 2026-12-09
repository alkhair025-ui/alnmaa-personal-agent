import unittest
from ci_report import build_report

def needs(a, b, c):
    return {k: {"result": v} for k, v in zip(("contracts", "v4_device_qa", "v4_qa_apk"), (a,b,c))}

class ReportTest(unittest.TestCase):
    def test_failure_is_reported_even_if_apk_skipped(self):
        jobs = [{"name": "v4_device_qa", "id": 7, "steps": [{"name": "Regression", "conclusion": "failure"}]}]
        r = build_report(needs("success","failure","skipped"), jobs, {"run_id": 42, "run_attempt": 2})
        self.assertEqual(r["state"], "needs_diagnosis")
        self.assertEqual(r["failed_steps"][0]["step"], "Regression")
        self.assertEqual(r["run_attempt"], 2)
        self.assertFalse(r["physical_device_verified"])
    def test_experimental_success_is_not_an_apk(self):
        r=build_report(needs("success","success","skipped"), [], {})
        self.assertEqual(r["state"], "ci_passed_no_apk")
        self.assertFalse(r["signed_artifact_verified"])
    def test_signed_job_is_not_artifact_verification(self):
        r=build_report(needs("success","success","success"), [], {})
        self.assertEqual(r["state"], "ci_passed_apk_job")
        self.assertFalse(r["signed_artifact_verified"])
        self.assertEqual(r["automatic_repair"], "disabled")
    def test_skipped_prerequisite_is_inconclusive(self):
        self.assertEqual(build_report(needs("success","skipped","skipped"), [], {})["state"], "inconclusive")
    def test_cancelled_is_not_success(self):
        self.assertEqual(build_report(needs("cancelled","skipped","skipped"), [], {})["state"], "needs_diagnosis")
    def test_missing_stage(self):
        with self.assertRaises(ValueError):
            build_report({}, [], {})
