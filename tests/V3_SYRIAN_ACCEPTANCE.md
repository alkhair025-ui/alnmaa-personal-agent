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
Only set completed=true when the model's turn was completely observed. Include all tool calls; a timeout or missing record is not measured. A no-mutation pass only means no mutation was observed, not that the reply was useful. Use the scorer with a local observation file:
`node worker/v3/evaluate.mjs observations.json`.
Report measured count, coverage, pass/fail by category, and separate transcript/device errors. 95% accuracy is an acceptance target, not an observed result. No real provider calls are made by CI.
