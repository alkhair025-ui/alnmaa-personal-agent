# Repository branch organization

Audit: 2026-12-08. Baseline V3.0.6 commit `ab1aa80197c02b3c0de2e36ae81b4f1e0424ba6b`.

## Keep

- `main`: default branch; Cloudflare production integration is configured for main. Do not merge experimental Android changes automatically.
- `server-production`: separate server branch; preserve until its deployment relationship is verified.
- `feature/v3-agent-core`: current signed QA build baseline (V3.0.6); preserve until device acceptance.
- `feature/v3-audio-refactor`: V3 audio QA work; preserve signed 3.0.8 candidate.
- `feature/v4-openphone-engine`: one isolated experimental screen-engine branch from signed 3.0.8 commit `f1d48f4bb2aa457cb9bfae56bf77371435886d9c`. No production merge. A signed, explicitly gated QA artifact is allowed only after the independent contracts and Android compile pass; real-device acceptance remains mandatory before promotion.
- `feature/v20-live`: signed 2.2.25 legacy fallback and existing workflow target.
- `feature/v10-agent-core`: old preview workflow target; retain until that workflow is deliberately retired.

Do not create one branch for each APK or patch. Work on the active branch, run CI, test the phone, then explicitly promote the verified revision. Do not change Cloudflare production or the signing key during branch cleanup.

## Historical refs eligible for cleanup after final recheck (35)

All listed tips were reachable from the V3.0.6 baseline in the complete 271-commit history returned by the repository; no open pull requests were found at the audit. Existing workflow branch references were reviewed. The GitHub connector cannot delete branch refs. Before manual deletion, confirm each branch tip still matches the recorded SHA, no open PR or external deployment/automation depends on it, and retain the V3 baseline branch. Removing these unchanged branch names does not remove their reachable commit history. This list is not authorization to delete a moved ref.

| Branch | Audited tip |
|---|---|
| `feature/v08-semantic-router` | `e5bfb7d0aad22d605ed405e42b575359d3ca62eb` |
| `feature/v09-app-aliases-sequences` | `cc59af37c37e6c056864b91166ef05f69c023a52` |
| `feature/v204-task-notification` | `675ad4f48fe471b990a90b84d2f36716b394ce21` |
| `feature/v205-live-intents` | `d6f31b90fcb40260df5dcb77023ca280c466d1fa` |
| `feature/v206-floating-live` | `365c26fafb18cf9fe8e09d8646ba99ca67a92426` |
| `feature/v207-live-action-history` | `a6500ff27eaeb113fe6e45858e3ba68628775fd2` |
| `feature/v211-live-screen` | `6a74d2942205ce726bf22e248b66ac8260401efd` |
| `feature/v213-live-controls` | `291b0100228e57cf91c8cd3cf4ae9207f0368b7f` |
| `feature/v214-chat-interface` | `55dc640192662c28b7f92a803ce29029fc56b928` |
| `feature/v215-ordered-commands` | `13b2f28a067639e8f11dc0d9a260515f3ed46f88` |
| `feature/v223-sharing` | `b7d914b7b5f324670b6801dd278aaf29c28b84c2` |
| `fix/stable-apk-signing` | `871175d86643c4bff69b544e2d6c2184e6d94a6d` |
| `fix/v07-voice-repair` | `eefcd6c5a9287c5415c543886f612d76788c8fd9` |
| `fix/v208-live-token-diagnostics` | `f794bd7fef2d69e25fb9cb706cde4ccacdaa1351` |
| `fix/v209-live-audio-stability` | `0b738d524f4225aa9fa597122d0d247055efa135` |
| `fix/v210-live-turn-stability` | `eaa50ae124e839490206a375729c475e41917ce4` |
| `fix/v212-screen-audio` | `29c2e9fb2c005e6ffb7c4b17a2e4e7d5b9bdf72a` |
| `fix/v216-text-chat` | `64d049204885b14b593388b537d80048c7ad17f3` |
| `fix/v217-chat-scroll` | `82209ce5ca49ef7c940f2431478e85189334f1c4` |
| `fix/v218-contact-reconnect` | `996988bcf38e50adf74425d43650b8ebbc4efaea` |
| `fix/v219-voice-stability` | `af7609dabfc7d2eb8d76d2684d3af3c30635a6fa` |
| `fix/v220-explicit-audio-turns` | `83fca0669d70e71ef73c9f9ef00ce3d02621c7ad` |
| `fix/v221-audio-recovery` | `b893b2940e2c0abf62ad49632f81bc7e98f354c8` |
| `fix/v222-live-navigation` | `9ecd0a9fceda613014de11119246b8bb779fce5e` |
| `fix/v224-contact-review` | `abae1fce332bc10c24ebc4d6726fb4b6782c40e2` |
| `fix/v225-current-app` | `3892f00e0b5dcb38549e4d7c7c422245596ab9f4` |
| `fix/v226-version-diagnostics` | `8f214c5d4facd3b04fdc55b4b822fb7806c11876` |
| `fix/v227-recipient-lifecycle` | `f4b7427b2d75cfabf1c4ac402e17f94cc6814c54` |
| `fix/v2218-chat-navigation` | `07701aa283849671781a6c587b6831bf18fe104c` |
| `fix/v2220-user-selected-chats` | `8072d67868870ee0c01d134ce103ecc1a9e405e3` |
| `fix/v2221-silent-send` | `4f7b010195fe5cbbc257330c58d86541abea6a9c` |
| `fix/v2222-fast-attachments` | `f5a5bafaf1d79c6b1c03fa5b34d9e131321582eb` |
| `fix/v2223-direct-navigation` | `d9701b3c8863ec939d368b6999a14250b2fd5eeb` |
| `fix/v2224-gemini-semantic-routing` | `cdaa6901a38e2d29087cfd0c5549586dd1bfc9b8` |
| `fix/v2225-linked-context` | `5f199f00b30aeb4b6fb947cd46ccb40669c47f65` |

## Preserve pending archival review (12)

The following tips were not in the V3.0.6 ancestry; do not delete without checking their content and preserving exact refs in archive tags or other backups. They may contain old or alternate implementations; ancestry alone cannot establish that they are unnecessary.

| Branch | Audited tip |
|---|---|
| `feature/v2217-screen-feedback` | `22d3db3cfe1770869d1ac645306e9f2c09b6f6c3` |
| `fix/v228-conversation-title` | `13c84bf99b71d36a19106400918830c212046360` |
| `fix/v229-live-followups` | `ffcfffff0316a785ab2415ab0d9aa7465ff7551f` |
| `fix/v2210-contact-selection` | `34324e3453743ae6ffafed0f05739668de7c4005` |
| `fix/v2211-chat-open-draft-correction` | `b9c74a02afa5bc8df4fe1c24784a2f60219fa90f` |
| `fix/v2211-draft-field` | `781839b0468239db1ddbc629f82e5510d93f13ab` |
| `fix/v2212-local-chat-open` | `cb0cdb8687a541a4ea265eca71ec26fb474288c3` |
| `fix/v2213-local-send-navigation` | `7148d19d086732d2fc12126d298768e050d70cfa` |
| `fix/v2214-live-draft-send` | `230fb4ddd3ae99bd336710f03958bea08575b451` |
| `fix/v2215-conversation-grounding` | `71077817c0ae18dab9059155c2823a01251718bf` |
| `fix/v2216-live-command-routing` | `d9fd63dc569da922fbd2fefaa61af0cc2d3da155` |
| `fix/v2223-direct-navigation-qa` | `79adb1d12f0e8bf4013940c693aaf3aac5627cbd` |

No branch was deleted in this change. No application source, server configuration, signing configuration, or production ref was modified.
