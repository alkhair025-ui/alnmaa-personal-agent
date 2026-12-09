# V4.0.1 QA — phone acceptance
Candidate branch: feature/v4-openphone-engine. Not a production release.
Install only the artifact from a successful signed V4 QA run. Preserve the existing installation and its settings. Check that version 4.0.1-qa appears. Compare against the 4.0.0 QA build (code 75); keep the 3.0.8 artifact as an older baseline; Android may not permit downgrading over a newer version, so do not promise in-place rollback or uninstall without backing up local data.

## Start with normal Live mode
- Enable the existing foreground-control preference and Android accessibility service. Leave experimental speaker AEC off for command tests; AEC remains conversation-only.
- Keep the microphone and existing Gemini configuration unchanged. Use a harmless test chat with a unique display title that the tester controls. Do not send, delete, or modify an actual message in this test.
- Use each test in a fresh or clearly completed turn. Record the exact spoken or typed wording and actual observed outcome.

| ID | Input | Example | Expected evidence |
| --- | --- | --- | --- |
| Q1 | Voice | مرحبا، كيفك اليوم؟ | Natural response, no action |
| Q2 | Typed | فتاح واتساب للأعمال | Unique app launch, actual foreground check |
| Q3 | Voice | افتح واتساب بزنس | Same local launch path when final transcript is clear |
| Q4 | Voice | روح للتحديثات | Correct tab selection |
| Q5 | Typed in active Live session | روح للمكالمات | Correct tab selection |
| Q6 | Voice | ارجع للمحادثات | Correct tab selection |
| Q7 | Voice | افتح محادثة [unique test title] | Exact or locally resolved compatible row and matching header |
| Q8 | Typed in active Live session | اكتب تجربة أولى | Verified draft, not sent, where already authorized |
| Q9 | Voice | ضيف عليها تجربة ثانية | Existing draft preserved, appended text verified, not sent |
| Q10 | Voice | اطلع من المحادثة | Back navigation and observed chat list |
| Q11 | Voice | افتح تيليجرام | Foreground app launch |
| Q12 | Voice | افتح الرسائل المحفوظة | Existing Telegram route; verify manually |
| Q13 | Voice or typed in active Live session | مرر لتحت | One directional scroll in a uniquely resolved container |
| Q14 | Voice | كيف افتح واتساب؟ | Conversational answer; no unintended launch |
| Q15 | Voice | وقف | Session stops, no delayed action |
| Q16 | Manual Screen Lab | اقرأ، صورة مرقمة | Local-only numbered observation on Android 14+; refuse incomplete or protected capture |

## Compare against baseline
For each request record actual dispatch, confirmed screen result, user-visible interruption/review, and elapsed time from end of utterance or typed submit. Export the existing Chat/QA report; do not include passwords, real private messages or configuration credentials. Separate recognized transcription errors, routing errors, Android action rejections, and verification timeouts. Tool invocation by itself is not success. Repeat only after a new explicit user request. Test a single short sequence after individual cases pass.

## Known limitations
- General cross-app autonomous multi-step planning and model access to marked screen images are not connected. V4 now includes a bounded app-to-page goal loop for eligible apps, single-step indexed navigation, targeted tabs/chat rows and live draft writing. Old special routes coexist. The new optional model-choice service is not deployed to the production worker; this build can exercise local goal decisions and the existing scroll fallback only.
- The separate text-only conversation mode can launch an explicit app but does not have the general navigation scope. Text entered during an active Live session follows the voice execution route.
- Existing authorized live writing now runs through V4GoalRunner and the guarded append-preserving writer; the separate manual indexed draft adapter remains internal. Existing WhatsApp Business recipient restrictions remain.
- Android AEC speaker trial is conversation-only, not voice-action enabled. Speech recognition accuracy, barge-in and latency still require real-device measurement.
- Generic layout changes are not proof of goal success, and unchanged layout does not prove the scroll failed. No automatic repeat on uncertain effects.
- This QA plan tests the actual phone; passing Java contracts or signing does not imply device acceptance.

## Additional acceptance cases for 4.0.1
- In a supported foreground app with an ordinary selected text field, write a harmless phrase, then append another phrase. Verify previous text is preserved, the actual field is correct and no send/submit occurs. Use a nonempty draft, an empty draft, and a field edited by the tester between requests. A changed or protected field must not be overwritten. For WhatsApp use the already authorized Business test chat.
- In an eligible non-private app, explicitly request opening a named page or section. If the exact control is absent, the common goal runner may choose from locally authorized menu/categories/scroll options. Observe whether the requested heading actually appears, whether scrolling is verified, and whether cancellation prevents further steps. The experimental model-choice endpoint is not yet deployed to production; do not assume remote planning was exercised. Existing scope and device restrictions still apply.

- Test a single two-part task in normal Live mode, e.g. `افتح تطبيق يوتيوب وروح على المكتبة` with the actual section name shown on the device. Observe that the named app must be foreground before any page action. Test once by voice and once by typing in Live. Cancel with a new request before the page appears; no stale page click should occur. Do not assume the goal is supported or verified when the label differs or the app does not expose adequate accessibility evidence.

## 4.0.1 focused regression set
Run Q1, Q2/Q3, Q4/Q5, Q7, Q8/Q9 and Q10 before the app-to-page tests above. Compare the same wording and app state with 4.0.0. Record command recognition, actual dispatch, observed goal result, end-to-dispatch and end-to-verified latency separately. For a missed goal, distinguish unsupported app, label mismatch, missing accessibility evidence and planner unavailable. A spoken completion claim is never sufficient evidence. No new voice recognition or AEC implementation in this release; do not infer improved acoustic accuracy from a new version number.

## Future Stage 6A fast-path regression (not in 4.0.1)
Compare exact positive tab, back, home and vertical-scroll requests in voice and typed Live. Check the actual screen and `v4_fast_navigation` receipt; a simple explicit command should not require a model tool round trip. Compare the end-to-dispatch timing to 4.0.1 rather than assuming speedup. Questions, bare tab names, compound instructions and text-only mode must not gain local navigation. Test interruption during a pending tab transition. Do not use the conversation-only speaker AEC trial for action tests.

## Common-layer regression
- Normal Live: compare conversational greeting/question latency and new generation_complete_events, dialogue_generation_releases and generation_to_turn counters. Missing provider signal must retain prior behavior. Test interrupted, partial, action-like and mixed input.
- Compare two different authorized foreground apps; context must distinguish app identity from proof of a visible item or completed action. Excluded or inconsistent foreground is unavailable.
- Retest acoustic capture separately: overlap guard and optional conversation-only AEC trial are unchanged.

## Enhanced command audio A/B (after a build containing 6C)
- Compare normal capture against the new optional enhanced command capture. Disable the two interruption trials for this comparison, start a new session for each setting, and test identical greetings, app names, numbers, and non-destructive navigation commands in quiet and ordinary background noise. Record actual transcriptions, verified outcomes, and profile/source/processing flags. No extra raw audio logging.
- Check voice output route/volume usability, effects available/unavailable, fallback, and repeated start/stop. The enhanced profile must keep the original playback echo gate and permit only normally authorized clean-turn commands. The existing speaker trial remains conversation only; no claim of hands-free interruption.

## 4.0.2 QA: central engine integration checkpoint
Install only the artifact from a successful signed 4.0.2 QA run (version code 77). The earlier sections describe the 4.0.1 baseline; where cancellation behavior differs, use this section for 4.0.2. Preserve the existing installation and settings. Do not uninstall just to install a candidate.

1. Normal Live, existing consent, optional enhanced capture off initially: greet NAMA, ask a follow-up question, then have a short natural dialogue. Check response latency and whether speech was transcribed correctly; no action should occur.
2. In an eligible ordinary app, open a named section by voice; once verified, request back or scroll. Repeat with typed input during Live. Compare actual screen and receipts, not assistant wording alone. Try two distinct eligible apps. Do not use protected screens.
3. While a page goal is active, test a new typed command. It must not replace the active goal or silently queue a mutation. Ordinary speech fragments should not themselves cancel the goal. The new request may be refused while the existing goal is active; retry only after it finishes. Explicit session stop must prevent later actions.
4. Submit a typed request in Live and test rapid second submission and microphone overlap. The outstanding remote typed turn owns the input boundary; no second action should dispatch from overlapping speech, and capture resumes after completion.
5. In a harmless authorized test editor, write a draft and add a second phrase on a fresh request. Confirm the editor value, not just the tool receipt; do not send or delete actual messages.
6. In an eligible app where a page temporarily loads, check whether the bounded read-only refresh allows navigation. If an action's effect is uncertain, it must stop rather than repeat it. No arbitrary screen actions or cross-app follow-through are implied.
7. Optional separate session: enable enhanced command capture (not conversation-only speaker trial). Repeat the same spoken phrases in quiet and normal background noise. Record capture profile, effects/source, exact recognized text and actual action result. No measured improvement is claimed in advance.
8. Export the existing Chat/QA report for comparison. Exclude credentials and real private messages. Record what you actually saw on the device and distinguish recognition, routing, execution and verification failures.

No production deployment, general multi-app autonomy, or automatic queuing of new commands. The optional model-choice worker endpoint remains undeployed. The signed candidate is for device testing only.

## 4.0.3 QA: follow-up to 4.0.2 phone report
Version code 78. Install the successful signed 4.0.3 QA artifact over the existing installation, preserving settings. Repeat the same harmless test commands in normal Live mode, especially an ordinary greeting, explicit app launch, open the authorized test chat, write a harmless draft, explicit send-button phrasing (use a self/test chat only if intentionally sending), back, leave the app, and named page navigation in an eligible app. Compare exact transcription and actual observed outcome; do not infer delivery from a cleared composer. Check a vertical scroll in an eligible app and in a screen with a horizontal outer container and an accessible vertical child. No coordinate gesture fallback or ambiguous scroll choice. Check that a page-only request does not reopen the foreground app. If multiple commands merge, record the new input marker counters and do not assume the application split them. Test standard microphone profile first; separately compare the optional enhanced profile. Export the QA report, excluding credentials and private messages. The remote goal-choice service remains undeployed. This is not unrestricted visual automation.

## 4.0.4 QA — restore 4.0.2 behavior, one isolated parser change
The user reported worse actual device results in 4.0.3. Restore the complete runtime tree of the tested 4.0.2 checkpoint (82977feefb16bec035f045b6c178756a6e5506a3); keep prior commits for review, not deployment. Only runtime delta from 4.0.2 is recognition of the colloquial positive open-chat verb and leading polite comma in V3SpokenChat. No changes to recipient matching, fresh visible-row/header verification, send, audio handling, planner, permissions, or production server. Version code 79 permits an in-place update from 4.0.3 without uninstall. Repeat the successful 4.0.2 actions first, then test the new phrasing using a self/test chat and the actual displayed name. Negative and mismatched target commands must not open a chat. If the model substitutes an unrelated name, the command remains blocked. Do not advance to new features until device regression checks pass. No improvement to speech transcription is claimed.

## 4.0.5 QA — isolated typed scroll pilot
In the text-only chat, with existing general navigation enabled and the phone unlocked, send `افتح تلغرام ومرر لتحت` (or a different exact installed eligible app). The local parser resolves the literal app, opens it only when explicitly requested, checks that exact foreground, and attempts one supported directional scroll using the existing indexed adapter. `مرر الشاشة لتحت` alone can only act on the eligible current foreground; it must not reopen a previous app implicitly. Use `افتح تلغرام ومرر الشاشة لفوق` for the opposite direction. Check the actual screen and the terminal receipt; layout change is not proof of direction or reaching the last row. Excluded/protected apps, lock, expired scope, ambiguous scroll containers and changed foreground must stop without a second attempt. Test negation, compound send and a question as negative controls. No audio, recipient, send, generic click, permission or V3 scope changes. The ordinary typed/voice app launch and the previous 4.0.2/4.0.4 actions must still work. The pilot remains limited to one scroll, not reaching the last chat or opening a named chat.

## 4.0.6 QA — vertical scroll recognition and automated emulator gate
The 4.0.5 phone test reached the correct app but returned `scroll_control_not_found`. The common accessibility adapter now supports generic forward/backward actions for known vertical lists and one-column collections, and searches children of unsupported scroll containers. Unknown orientation, horizontal scrolls and multiple eligible sibling targets remain rejected. No changes to voice, send, permissions or the one-shot typed task. The API 35 emulator job tests actual Android accessibility trees and movement in a native ListView and a synthetic nested vertical collection, plus horizontal and ambiguous cases. It is required before the signed V4 QA APK job. This is adapter-level regression evidence, not end-to-end Gemini/Telegram/Samsung or production task authorization testing; the debug-only fixture is absent from release APKs.

## Additional emulator adapter regressions (test-only follow-up)
The debug fixture now also exercises exact navigation and append-preserving text through the existing Android adapters. Check duplicate and blocked labels, refusal when a target changes, denial at the dispatch boundary, one actual click with newly visible heading evidence, append to an existing ordinary editor, rejection of a stale value after manual editing, and a protected editor. All inputs are synthetic. These tests do not enable the accessibility service, invoke the production task dispatcher, change permissions, send messages, or contact the model. They supplement the scroll tests; a pass is not a real-device or full end-to-end acceptance result. No production code or version change in this test-only follow-up.

The first 4.0.6 emulator run (48301460162) passed native and nested forward movement, then failed at "backward collection action missing"; the signed APK job was skipped. The synthetic view now explicitly notifies Android that its available accessibility actions changed, and the instrumentation polls fresh read-only observations for up to three seconds for the reverse capability. The real backward movement assertion remains required. This is a hypothesis about fixture publication timing, not a verified diagnosis or a production fix. The shell gate also requires all three adapter success markers before the signed candidate can build.
