# WhatsApp Business device acceptance — 2.2.20 QA

Choose two test conversations yourself in WhatsApp Business. No fixed names, new contacts, or renaming are required. Verify the intended recipients before explicitly requesting a send. Use only conversations suitable for test messages. Keep both chats visible in WhatsApp Business. Enable Live and global navigation. Test one spoken request at a time: open first chat, verify recipient, write "هذه تجربة داخلية", append "الجملة الثانية" and verify preservation. Only on explicit standalone tester command "ابعتها" send one test message; verify it on the phone. Back out, open second chat and repeat. No automatic retries of Send. If final speech transcription is missing, do not send and record failure.

Before stopping Live, capture the diagnostics QA history. Last high-energy PCM to dispatch is an estimate, not exact speech end. Voice energy without transcript: investigate audio/recognition. Transcript without execution: investigate intent/routing if a command was expected. Dispatch: inspect result and actual screen. Stop at first failure. Do not progress to Telegram until both chats pass on-device.

JVM/CI: pending; phone test: pending. Composer cleared after send is not proof of delivery.
