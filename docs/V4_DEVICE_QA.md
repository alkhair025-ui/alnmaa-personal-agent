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
