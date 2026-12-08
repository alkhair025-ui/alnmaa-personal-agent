# NAMA V4 screen engine — upstream integration stage 1

Baseline: NAMA 3.0.8 signed QA build, commit `f1d48f4bb2aa457cb9bfae56bf77371435886d9c` (build and signing verified, device acceptance still pending).

## Reviewed upstream sources

OpenPhoneUse, MIT, pinned commit `474af3dc172fb3580f23f5e2a819eb62d79c866d`:
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/LICENSE (license preserved in `third_party/OpenPhoneUse-LICENSE.txt`).
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/docs/ARCHITECTURE.md
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/app/src/main/java/com/phoneuse/service/AccessibilityTreeReader.kt
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/app/src/main/java/com/phoneuse/screen/TreeCompressor.kt
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/app/src/main/java/com/phoneuse/agent/MarkLayout.kt
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/app/src/main/java/com/phoneuse/service/AccessibilityDeviceController.kt
- https://github.com/joungminsung/OpenPhoneUse/blob/474af3dc172fb3580f23f5e2a819eb62d79c866d/app/src/main/java/com/phoneuse/risk/RiskGuard.kt

Upstream uses a numbered tree, screen images with matching marks, a fresh live target check, settling and batching. We do not wholesale import the Kotlin application, model authentication, or its permission surface into the existing Java app. V4MarkLayout is a Java adaptation of the upstream corner geometry, with stricter clipping and omission of overlapping tags. V4ScreenIndex is a new Java contract inspired by the numbered-tree approach. The NAMA pilot deliberately does not use coordinate fallback or a fuzzy target match.

## Stage 1 implemented
- Existing manual Screen Lab Read UI: bounded foreground accessibility scan with local numbered controls. Scope, package, window, generation, timestamp, path, exact text, class, ID and bounds recorded. Editable/password/sensitive subtrees skipped using the existing gate. No snapshots stored or transmitted.
- Before a user's explicit selection is clicked: re-read the complete list; reject stale scans, changes, truncated reads, different package/window and expired index. Refresh the exact node and compare again. One attempt per scan, with no implicit retry and no claim of verified post-action outcome.
- Independent pure Java tests for index identity, stale/changed/incomplete scans, defensive copying, and adapted mark placement. Run existing V3 contracts and Android compile on the branch.
- Mark geometry is tested but NOT connected to a screenshot painter. No new manifest permissions, remote API calls, model tool declarations, background observation, payment/security/sending paths, or signing changes. Voice pipeline remains the 3.0.8 baseline.

## Next acceptance gates
1. Verify branch CI; exercise the manual indexed pilot on an emulator or authorized phone with a harmless test app. Measure scan time, truncated scans and exact identity failures.
2. Add an on-demand screenshot/mark adapter only after reviewing capture security, Android versions and explicit screen-sharing consent. Failed capture must not reveal protected text or image to a provider. Keep capture local first.
3. Integrate with a current-user-request-scoped planner using an allowlisted tool contract, short step/time budgets, fresh snapshots, cancellation and independently verified outcomes. Evaluate risk and prompt injection; do not treat screen content as instructions. Preserve local direct fast actions.
4. Review OpenDroid separately for planning and bounded retry. No model/provider replacement, product rollout or production merge without independent QA and user acceptance.

## Stage 2: local window image preview (pending device validation)
- Android 14/API 34+ only, explicit manual Screen Lab button, using the selected active application window via takeScreenshotOfWindow; never fall back to full-display capture. Added canTakeScreenshot and flagRetrieveInteractiveWindows to the existing accessibility service metadata. No additional network or background-capture path.
- Reject protected capture errors, detected password/sensitive nodes, incomplete scans, mismatched bitmap dimensions, changed package/window/geometry, excluded apps and simultaneous Live screen sharing. Re-read the indexed controls after the callback. This is not proof that every pixel or unindexed item remained unchanged.
- V4WindowFrame maps screen bounds to window-local pixels; V4MarkPainter adapts OpenPhoneUse MarkPainter.kt under the retained MIT license. Reject incomplete mark sets. Show a temporary preview in the existing manual secure overlay; detach and recycle on close, next scan, or session stop, with a 10-second preview limit. No save, upload, model invocation, or image-based action. API <34 retains text-only indexed scanning.
- Added pure Java tests for offsets, mismatched image size, window/element changes, truncated scans, expired callback and clipping. CI and real-phone verification still required. The screenshot callback currently copies pixels on the main executor; measure responsiveness before integrating with the fast execution loop.
