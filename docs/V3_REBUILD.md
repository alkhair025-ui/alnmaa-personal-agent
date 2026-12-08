# V3 rebuild — Gemini Live is the conversational interface

Baseline: 2.2.25 (ebafc5522395d55bf285172ac1ff832657d58527). Keep the signed preview branch and deployed Worker unchanged.

Gemini Live receives voice or typed input, understands natural Syrian Arabic and conversational context, and speaks the conversational reply. For a requested phone action it submits a structured ordered plan with the single tool submit_phone_task_v3. The phone validates the whole plan, binds it to an independently identified current user turn, executes only supported authorized steps, observes each outcome and returns a structured receipt and verified context to Gemini. The plan itself never grants permission. No automatic repetition of uncertain effects.

Phase 1: pure plan and execution state machine plus Gemini JSON wire adapter, with a Java contract test. No new live service hookup, provider deployment, signed APK or physical phone test in this commit. Existing audio capture and API connection remain the baseline for later replacement/integration. The production adapter must establish actual current user authorization, exact target and foreground verification, timeouts, and independent verification; a model-provided success flag is not evidence. Send is represented semantically but gated independently before any implementation; no generic click may substitute for protected actions.

Gates before an APK: written Syrian Arabic semantic corpus with genuine provider evaluation; audio capture and transcription benchmark; fake-device integration tests with cancellation and ambiguous targets; real supported Android app verification; compare latency and long sessions. CI alone is not proof of successful phone automation. Do not merge V3 until the acceptance gates are met.
