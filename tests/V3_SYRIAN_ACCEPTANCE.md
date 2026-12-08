# V3 Syrian Arabic acceptance

The corpus has 102 synthetic written phrases; it is an evaluation set, not keyword routing rules. Names are invented test contacts. The phone is never manipulated by the evaluator.

## Test separately
1. Provider text-to-plan: use the actual Gemini Live model and matching production tool declarations, with synthetic execution_context and no real phone side effects. Record all tool proposals, including unexpected ones. Do not substitute another text model and call the result Live accuracy.
2. Voice: speak the same requests naturally in a fresh QA chat, with several speaking speeds and pauses. Independently retain the intended reference phrase from the test case. Compare it to the automatic transcript before scoring the plan. A correct transcript is not proof of intent correctness.
3. Device: only use test chats, harmless draft text, and no real sends/deletes/payments. Confirm screen state before each case. Test each step and verification, not simply the spoken response.
4. Follow-up: for historical cases establish the synthetic prior verified chat, then return to the list. Clear unrelated context between cases. Unsupported compound cases are proposal-only simulations, not real-phone instructions.

## Observation format
Each case contributes one row in a JSON array:
```json
[{"id":"app-business-1","completed":true,"calls":[{"name":"submit_phone_task_v3","args":{"steps":[{"action":"open_app","value":"WhatsApp Business"}]}}]}]
```
For manually collected observations, only set `completed=true` when the model's turn was completely observed. The Live proposal runner below has one explicit exception: it ends at a fully received mutating `toolCall` batch, before any action runs, and records `boundary:"tool_proposal"`. Include all tool calls received at that boundary. A timeout or missing record with no unsafe tool proposal is not measured; a recorded unsafe proposal can still fail even if the turn is incomplete. A no-mutation pass only means no mutation was observed, not that the reply was useful. Use the scorer with a local observation file:
`node worker/v3/evaluate.mjs observations.json`.
Report measured count, coverage, pass/fail by category, and separate transcript/device errors. 95% accuracy is an acceptance target, not an observed result. No real provider calls are made by CI.

## Gemini Live proposal benchmark

Run the offline contract and corpus check from the repository root:

`node worker/v3/live-benchmark.mjs --validate`

This checks all 102 cases and reads the production Android Live setup, instruction and all 29 tool declarations. A fingerprint tied to commit `1449e598d7108599ccb97267586e25217449ca9f` stops the runner if the production setup or tool schema changes. The offline result is **synthetic harness validation**, never Gemini accuracy.

For an actual provider text-to-plan run, use Node 22 or newer. Prefer making the existing app connection token available as `ALNMAA_AGENT_TOKEN` in the process environment, without putting its value in the command line, repository or report. The runner requests a fresh one-use Live token from the already deployed worker for **each** isolated case, validates the returned model and token format, and connects to the same constrained Live endpoint as Android. It does not deploy or change the worker. The token stored on the phone cannot be read automatically by this desktop runner.

If the app connection token is unavailable, `GEMINI_API_KEY` is a direct-provider fallback. With both variables present, the worker-token path takes precedence; an unavailable worker token is reported as unmeasured rather than silently switching authentication. Run:

`node worker/v3/live-benchmark.mjs --run --output path/to/new-report.json`

The provider run opens a fresh Gemini Live session for each written phrase. It uses production model `gemini-4-live`, AUDIO output modality, system instruction, stable voice setup and the complete production tool surface. It sends the phrase as the same `realtimeInput.text` that the Android typed chat uses. The runner checks the worker-token and constrained WebSocket URLs against the Android production source before either authentication path runs.

The only tool response the runner can send is `get_execution_context`, using the case's synthetic context and production-shaped `{result:"context_read_only",execution_context:{...}}`. It records every function call in a received batch. A proposed mutating call ends that case at the **tool proposal boundary**; no tool response is sent and no phone action is dispatched. A case with no proposed action is complete only after the provider's final `turnComplete`. Timeouts, connection failures and unanswered other read-only calls with no unsafe proposal stay `not_measured`. A recorded unsafe proposal can fail even when the remaining turn is unobserved. Provider errors and authenticated URLs are never printed. The output file must be new; the runner will not overwrite a prior result.

The resulting accuracy describes **Gemini Live's text-to-tool proposal on synthetic written requests only**. It does not measure speech recognition, microphone timing, audio interruption, Android execution, screen verification or real-device safety. Report those separately after controlled voice and device tests. If neither credential path is available, provider accuracy remains unmeasured.

