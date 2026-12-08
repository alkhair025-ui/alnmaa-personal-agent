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

## Stage 3A: indexed click and scroll actions
The indexed observation now records advertised capabilities (click, scroll forward/backward). Capabilities are part of exact identity and are preserved when mapping bounds into a window image. The local manual pilot exposes indexed click and scroll choices; no coordinate fallback, no arbitrary gesture, no generic send/delete/permission action, and no automatic retry. Click labels use the existing LiveVisibleTargets filter and checkable controls are excluded. The label filter is not comprehensive semantic authorization; do not expose this pilot to the model as an unrestricted click tool. Scroll uses only the matching Android accessibility action on the refreshed, visible, enabled node. Each action checks the selected package, active manual session, exclusions, no concurrent Live screen sharing, complete scene and exact node identity. After one attempt, consume the index. A short bounded observation distinguishes an accepted action with a changed index, unchanged index, or unavailable evidence; none proves the requested task's success. Pure Java tests cover capability changes, invalid/unsupported actions, scene comparison and coordinate mapping. Writing remains in the existing guarded append-only LiveDraftInput until a current-request-bound V4 writing adapter is integrated. No change to Gemini or signing in this commit.

## Stage 3B: indexed draft append adapter
- Eligible ordinary editable controls now receive an append-only capability and synthetic Text field label. No field contents enter the indexed description. A per-screen-session keyed local fingerprint binds the exact raw value and hint state; it is kept private in the element and compared during revalidation, never logged or transmitted. Password/sensitive fields and non-ordinary input types remain excluded by the existing writer. Window-local conversion preserves this identity.
- Extracted the existing append merge/length logic to the pure V4DraftText contract used by LiveDraftInput. Preserves every existing character, adds a separator where appropriate, rejects blank additions and over-limit results. Existing V3 write routes still use the same guarded Android writer and recipient checks.
- Added internal appendIndexedDraft adapter: require an active direct scope and exact current indexed scene, resolve the numbered field, reselect the same eligible editor, preserve WhatsApp Business recipient verification, refresh and compare the field, consume the index, and invoke writeAndRemember, which rechecks the editor and reads the result. This does not send, clear, overwrite, submit, or broaden WhatsApp Personal write support. No retries. No Gemini tool or public entry point yet; the manual numbered list only identifies editable fields, does not edit them. Current-request intent authorization must be added at the planner boundary before exposure. The actual V4 adapter is not exercised on a device yet; its pure contracts and Android compile are covered by CI.
