# JARVIS — Personal AI Assistant

This file records the requested product scope. It is a roadmap, not a claim that every feature is implemented.

## 1. Voice brain
- Wake phrase: "Jarvis"; background listening with a battery-conscious mode.
- Natural text-to-speech with configurable voice, speaking rate and language where supported by the device.
- Hindi, English and Hinglish speech input and replies.
- Stop/interruption command (for example, "ruko").
- Context-aware follow-up commands.
- Push-to-talk fallback when background listening is unavailable.

## 2. Personal AI brain
- Conversation context and user-controlled memory/preferences.
- Problem solving, explanations, comparisons and decision support.
- Response styles: concise, serious or humorous.
- Feedback controls and clear handling when the AI provider is unavailable.
- Configurable AI provider abstraction (Claude, Gemini, OpenRouter or other supported providers).

## 3. Phone assistance and controls
- Launch installed apps.
- Open Wi-Fi/Bluetooth/system settings; control supported volume and torch actions.
- Calls via the dialer and contact lookup with explicit user permission.
- Alarms, timers and reminders through Android-supported intents.
- Accessibility-based back/home/recents, scrolling, reading visible screen text and tapping explicitly requested visible controls, only after the user enables Accessibility.
- SMS/WhatsApp assistance with user review before sending.

## 4. Multi-step routines
- User-defined routines such as "morning setup".
- Routines may combine alarms, calendar/news shortcuts and other supported actions.
- Confirm before consequential actions such as sending messages, placing calls or controlling access devices.

## 5. Camera and information tools
- Camera-based object/text recognition with permission and a clear capture action.
- News, weather, web research and calculations using suitable online services.
- Meeting, email, calendar and booking assistance through supported integrations.

## 6. Device and smart-home integrations
- Optional laptop/PC companion integration.
- Smart-home devices (lights, AC and other compatible devices) through documented, authenticated integrations.
- Vehicle integrations only through supported manufacturer or platform APIs.

## 7. Learning and advanced tools
- Coding/programming learning and assistance.
- Trading education and market information; no autonomous trading or financial transactions by default.
- Technical analysis, simulations and forecasts with assumptions and uncertainty clearly stated.

## 8. Reliability, privacy and delivery
- Secure local storage for settings; never commit API keys or secrets.
- User-controlled data deletion/export and clear permission explanations.
- Offline fallback for basic commands where feasible.
- Network/battery-aware operation and graceful recovery from errors.
- Automated debug build and CI checks; test on a real Android device before release.

## 9. Unified Jarvis feature set — 20 requested capabilities included in the main roadmap

The full requirements, safety boundaries, phased plan and acceptance checks for these 20 requested features are tracked in [ADVANCED_FEATURES_SPEC.md](ADVANCED_FEATURES_SPEC.md). Initial foundation code for several areas is present on the integration branch, but the 20-feature suite is **not complete or device-verified**. The numbered list is the full target scope:
1. Autonomous Agent Mode
2. Long-Term Memory
3. Safety Approval Gate
4. Digital Twin Mode
5. Self-Healing Jarvis
6. Screen Understanding + Computer Control
7. Local-First Privacy
8. Prompt-Injection Shield
9. Deep Research Mode
10. Meeting Copilot
11. Personal Document Vault
12. Multi-Agent Team
13. Hinglish Real-Time Voice
14. Voice-Print Security (convenience signal only; never sole authentication)
15. GitHub Auto Developer
16. Scam & Phishing Guard
17. Proactive Alerts
18. Voice Workflow Builder
19. Offline Mode
20. Activity Log + Kill Switch

Implementation order starts with the trust foundation: approval gate, audit log, kill switch, prompt-injection boundaries and local-first privacy. See the specification for phase-by-phase acceptance criteria.

## Implementation status (updated 2026-12-08)

Status key: **Implemented in code** means a code path exists; it does not mean verified on every phone. **Partial** means the feature needs more work. **Planned** means it is not implemented yet.

| Area | Current status | Notes |
|---|---|---|
| Push-to-talk speech | Partial | Android SpeechRecognizer; device language/service support affects results. |
| Background wake phrase | Partial | Foreground microphone service; not a dedicated always-on low-power wake-word engine. |
| Stop voice command | Implemented in code | "Ruko", "रुको" and "stop" are handled in the background service; interruption timing still needs device testing. |
| Hindi/English selection | Partial | Selectable speech language; robust Hinglish and automatic language switching remain. |
| Text-to-speech | Partial | Android TTS with Hindi locale and selectable Normal / Slow / Fast speech rate in the main screen; voice selection, emotion and service-wide rate sync remain. |
| Basic phone commands | Implemented in code | Torch, volume, timer, alarm list, time/date, dialer, app launch, YouTube/search/Maps and selected system settings. |
| Accessibility commands | Partial | Back/home/recents, scroll, read screen and tap visible text; requires user-enabled Accessibility and device testing. |
| Message / WhatsApp draft | Added in code | Opens a draft/composer only; user reviews and sends manually. |
| Email draft | Added in code | Opens an email draft; user reviews and sends manually. |
| Calendar event draft | Added in code | Opens a calendar insertion screen; user confirms date/time and saves. |
| News / weather shortcuts | Added in code | Opens online information pages; no in-app live data integration yet. |
| Camera / gallery shortcuts | Added in code | Opens installed apps; object/text recognition is still planned. |
| AI provider chat | Partial | Provider API calls exist; model IDs, provider errors, quotas, privacy and backend key protection need review. |
| Persistent conversation memory | Partial | Optional encrypted local chat history; preference learning and memory controls need more work. |
| Routines / multi-step actions | Basic custom routine management plus voice-to-routine preview/save added in code | Users can create, list, edit, delete and invoke named routines with alarm-list, Google News and calendar-draft steps. The voice builder previews recognized supported steps before saving. Arbitrary app/action steps, reliable step orchestration and device testing remain planned. |
| Smart-home / car / PC integration | Planned | Requires compatible authenticated services and companion software. |
| Reminders, meetings and booking integrations | Local voice reminders with reboot recovery added in code | Relative-time reminders are stored in encrypted preferences and restored after BOOT_COMPLETED; a visible control requests Android 13+ notification permission. Android battery restrictions may delay inexact alarms; force-stop can defer boot broadcasts. Calendar/meeting drafts and external booking integrations remain partial/planned. |
| Offline AI / low-battery mode | Planned | Basic offline commands and a real low-power wake-word engine are not yet implemented. |
| CI debug APK | Implemented in CI | Latest workflow run for commit `ef6ce5b` succeeded; newer commits must pass their own run. |
| Real-device release testing | Not verified | Must be tested on the target phone before calling the app release-ready. |

### Safety and confirmation rules
- Never silently send SMS, WhatsApp messages or emails; show a draft and let the user review/send.
- Do not place calls, make purchases, execute trades, unlock doors or control a vehicle without a clear confirmation and a supported integration.
- Keep API keys out of source control. Encrypted local preferences help protect stored values but do not make keys impossible to extract from a running/decompiled app.

### Phase A trust foundation — initial code added (2026-12-08)

| Control | Status | Current boundary |
|---|---|---|
| Central safety policy | Foundation added | Classifies sensitive actions as requiring approval, including generic accessibility-tap requests; exact-action one-use tokens exist for the screen preview flow. This is not yet a complete interactive approval workflow for every executor. |
| Activity log | Added in code | Encrypted local event labels, bounded to the latest 100 entries; message bodies and API keys are not logged. |
| Emergency kill switch | Added in code | Main screen and Advanced Tools provide stop controls; activation stops foreground voice service and blocks command handling, microphone restart and cloud AI requests until re-enabled. Device verification pending. |
| Local-first cloud consent | Added in code | Cloud AI sending is OFF by default; user must opt in before a provider request is sent. Offline local AI is not included. |
| Prompt-injection shield | Initial prompt boundary added | System instructions treat user text and external content as untrusted; robust structured isolation and adversarial testing remain. |
| Accessibility tap gate | Partial | Generic voice tap commands are denied unless an exact action is approved; screen preview uses exact-action one-use tokens. Fresh-node checks and broader device testing remain. |

The Phase A foundation and reminder reboot-recovery integration are present in code on the integration branch. Automated CI has passed for earlier commits; every new commit must pass its own run. CI build success alone does not verify reboot behavior. Continue tracking each feature as partial until its acceptance criteria and device checks are met.

## Current repository baseline (reviewed)
The existing Android project has a basic activity, a command engine, an accessibility service, a foreground speech service, provider API calls, and a GitHub Actions debug-APK workflow. Several roadmap items are not implemented yet. Do not describe them as completed until code and device tests verify them.

## Unified feature implementation progress — 20 requested capabilities

This status is code-level only. No row is considered device-verified until it is tested on the target phone.

| # | Feature | Current implementation | Remaining work |
|---|---|---|---|
| 1 | Autonomous Agent Mode | Bounded visible task-plan preview; sensitive steps flagged | Safe reversible-action executor, cancellation and approval wiring |
| 2 | Long-Term Memory | Encrypted user-controlled add/view/delete/clear/export; 100-item cap | retention controls and restore/export validation |
| 3 | Safety Approval Gate | Central policy normalizes spaces/hyphens and classifies sensitive action prefixes; blank actions deny; screen tap uses exact-action one-use tokens | Wire every consequential executor to token consumption and add adversarial tests |
| 4 | Digital Twin Mode | Encrypted profile and labelled what-if worksheet | Real scenario model, assumptions and comparison outputs |
| 5 | Self-Healing Jarvis | Bounded voice-recognition retries (max 5) and local diagnostics | Crash persistence, recovery queue and device-specific recovery tests |
| 6 | Screen Understanding + Computer Control | User-initiated screen preview; accessibility tap requires exact visible-label approval | More UI actions, node freshness checks and accessibility device tests |
| 7 | Local-First Privacy | Encrypted memory, vault, profile, log; cloud AI consent defaults OFF; new local privacy dashboard, consent toggle and explicit memory/vault-index export | Full data export/delete audit, privacy dashboard coverage and network inspection |
| 8 | Prompt-Injection Shield | Screens and vault text are labelled untrusted; common injection phrases flagged | Apply structured boundaries to every provider, web and tool input; adversarial tests |
| 9 | Deep Research Mode | User-initiated web search entry point | Source collection, evidence synthesis, citations and uncertainty labels |
| 10 | Meeting Copilot | User-pasted notes -> action-item extraction; no covert recording | Agenda templates, consent-first recording/transcription and reminder linking |
| 11 | Personal Document Vault | User-selected text import, AES-GCM Keystore encryption, local search/open/delete | More formats, export, index integrity and large-file/device tests |
| 12 | Multi-Agent Team | Planner/researcher/checker role preview | Actual isolated agents, scoped tools, shared approval gate and orchestration tests |
| 13 | Hinglish Real-Time Voice | Hindi/English selection, stop command and TTS speed control | Reliable mixed-language recognition, streaming and wake-word engine |
| 14 | Voice-Print Security | Explicitly reports not enabled; voice alone never authenticates | Optional on-device speaker signal plus spoof testing; device auth remains mandatory |
| 15 | GitHub Auto Developer | Opens repository read-only | Authenticated issue/file review, patch preview and CI integration; no silent merge |
| 16 | Scam & Phishing Guard | Local heuristic checks for pressure, OTP/password and shortened-link indicators | Reputation/source checks, file analysis and false-positive evaluation |
| 17 | Proactive Alerts | Local reminders, reboot recovery, notification permission, default 22:00–07:00 quiet hours and custom start/end time pickers | Reminder categories and device delivery tests |
| 18 | Voice Workflow Builder | Custom routine create/list/edit/delete/invoke controls | Voice-to-routine creation, arbitrary safe steps, preview and undo |
| 19 | Offline Mode | Basic local commands and explicit capability disclosure | Cached knowledge and offline speech/model integration |
| 20 | Activity Log + Kill Switch | Encrypted bounded event log, clear control, emergency stop and approval invalidation | Verify every background job/listener is cancelled and test on device |

### Integrated verification status

- Builds #78–#85 passed on earlier advanced-feature commits.
- Builds #86–#90 exposed a regression in the hardened action-name policy and its new tests. The policy normalization was simplified and corrected.
- Builds #91–#94 passed after the correction; the latest run includes the privacy center, custom quiet-hours UI and roadmap updates.
- Latest CI run #94 completed successfully, including `testDebugUnitTest`, `assembleDebug` and APK artifact upload.
- No target-phone installation, reboot, notification, accessibility or voice test has yet been recorded. CI success is not a substitute for device testing.