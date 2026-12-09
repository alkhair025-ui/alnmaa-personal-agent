#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-scroll-results
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell input keyevent 82
adb shell am instrument -w -r com.alnmaa.agent.test/com.alnmaa.agent.QaScrollInstrumentation | tee qa-scroll-results/instrumentation.txt
grep -q 'NAMA_SCROLL_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'NAMA_NAVIGATION_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'NAMA_DRAFT_QA_PASS:' qa-scroll-results/instrumentation.txt
grep -q 'INSTRUMENTATION_CODE: -1' qa-scroll-results/instrumentation.txt
! grep -q 'NAMA_SCROLL_QA_FAIL:' qa-scroll-results/instrumentation.txt
