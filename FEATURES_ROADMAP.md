# JARVIS — Personal AI Assistant

This file records the requested product scope. It is a roadmap, not a claim that every feature is implemented.

## 1. Voice brain
- Voice-controlled dashboard navigation for every supported dashboard section, with spoken feedback and matching on-screen action text; expose listening, thinking and acting states.
- Wake phrase configurable as "Hey Jarvis" (or another supported phrase), with an explicit always-listening toggle and a visible foreground-service notification; offline basic commands remain available.
- Automatic Hindi, English and Hinglish language detection where supported, plus configurable speech pitch/rate and voice preview/selection.
- Wake phrase: "Jarvis"; background listening with a battery-conscious mode.
- Natural text-to-speech with configurable voice, speaking rate and language where supported by the device.
- Hindi, English and Hinglish speech input and replies.
- Stop/interruption command (for example, "ruko").
- Context-aware follow-up commands.
- Push-to-talk fallback when background listening is unavailable.
- Hinglish real-time voice, optional voice-print convenience signal, spoken proactive alerts and voice workflow creation.

## 2. Personal AI brain
- Configurable cloud and on-device model/provider choices where supported; choose a default model per task (chat, coding, summarising and screen understanding), configure fallback order, temperature, token limits and system prompt, and view estimated usage/cost.
- Memory controls to view, edit, export and delete saved preferences; optional routine learning and user-approved suggestions.
- Conversation context and user-controlled memory/preferences.
- Problem solving, explanations, comparisons and decision support.
- Response styles: concise, serious or humorous.
- Feedback controls and clear handling when the AI provider is unavailable.
- Configurable AI provider abstraction (Claude, Gemini, OpenRouter or other supported providers).
- Long-term user-controlled memory, Digital Twin what-if planning, Deep Research, Meeting Copilot and scoped Multi-Agent collaboration.

## 3. Phone assistance and controls
- Android-only device control: open supported installed apps, switch between supported screens, and use accessibility actions such as back/home/recents, tap, long-press, swipe, scroll and text entry only when the user enables the service and the target UI exposes an accessible control.
- Read the visible screen aloud, summarise it, and capture a screenshot only after user permission; re-check the current UI before retrying a failed action and report failures clearly. Do not use fixed screen coordinates as the default control method.
- Call assistance may open the dialer or supported call UI; answering/ending calls and speakerphone changes require Android permissions, device support and explicit confirmation where consequential.
- System controls (Wi-Fi, Bluetooth, brightness, volume, torch and Do Not Disturb) are limited to Android-supported APIs/settings panels and user-granted permissions; do not promise unrestricted OS control.
- Lock-screen actions remain disabled until the device is authenticated/unlocked; never bypass Android lock-screen security.
- Launch installed apps.
- Open Wi-Fi/Bluetooth/system settings; control supported volume and torch actions.
- Calls via the dialer and contact lookup with explicit user permission.
- Alarms, timers and reminders through Android-supported intents.
- Accessibility-based back/home/recents, scrolling, reading visible screen text and tapping explicitly requested visible controls, only after the user enables Accessibility.
- SMS/WhatsApp assistance with user review before sending.
- Autonomous Agent Mode for bounded reversible actions; screen understanding and accessibility computer control with approval for consequential actions.

## 4. Multi-step routines
- Trigger → action workflows, user-defined shortcuts (for example, "Good morning"), scheduled tasks and reminders, with preview, cancellation and logs.
- Smart notification filtering and user-configurable notification rules, subject to Android notification access permission.
- User-defined routines such as "morning setup".
- Routines may combine alarms, calendar/news shortcuts and other supported actions.
- Confirm before consequential actions such as sending messages, placing calls or controlling access devices.
- Voice Workflow Builder, visible agent plans, cancellation and safe recovery.

## 5. Camera and information tools
- Gmail-assisted email reading, search, summaries, priority sorting and reply drafting are part of the email integration; sending remains behind explicit confirmation.
- Dashboard weather and calendar/email/task widgets show live data only when their corresponding service/account permission is connected; otherwise show a clear unavailable state.
- Camera-based object/text recognition with permission and a clear capture action.
- News, weather, web research and calculations using suitable online services.
- Meeting, email, calendar and booking assistance through supported integrations.
- Scam/phishing checks and an encrypted Personal Document Vault for user-selected documents.

## 6. Device and smart-home integrations
- Plugin/integration architecture for supported Calendar, Google Drive, WhatsApp, music apps and compatible smart-home services; each integration is independently enabled, permission-scoped and disconnectable.
- Smart-home devices (lights, AC and other compatible devices) through documented, authenticated integrations.
- Vehicle integrations only through supported manufacturer or platform APIs.
- Local-first privacy and offline operation with clear disclosure of unavailable online capabilities.

## 7. Learning and advanced tools
- Coding/programming learning and assistance.
- Trading education and market information; no autonomous trading or financial transactions by default.
- Technical analysis, simulations and forecasts with assumptions and uncertainty clearly stated.
- GitHub-assisted development with reviewed patches and CI; no automatic merge or publishing.

## 8. Reliability, privacy and delivery
- Centralised settings include module sections, settings search, per-feature toggles/options, immediate application where supported, allow-listed settings export/import and a confirmed reset-to-defaults action.
- Security settings include app lock using Android device credentials/biometrics where available, encrypted local tokens/API keys, per-app allow/deny controls, permission status/deep links, exportable activity history, and user-controlled data/memory deletion.
- Voice identity/voiceprint is a separate future capability and must not be represented by a spoken passphrase; sensitive actions must continue to require secure device/app authentication and explicit confirmation.
- A visible floating status/stop control may be offered only with the user's overlay permission; the foreground service must show a persistent notification and provide a reliable stop action. "Stop Jarvis" must stop listening and block further actions.
- Never operate banking, UPI or payment apps; never perform payments, password changes, message sending, calls or deletion without explicit authentication and confirmation. Screen contents remain local unless the user explicitly consents to a specific cloud request.
- Battery optimisation guidance must explain Android/OEM settings rather than silently changing them. Add crash/error diagnostics with privacy-safe logs; updates must be user-visible and verifiable, not silently installed.
- Secure local storage for settings; never commit API keys or secrets.
- User-controlled data deletion/export and clear permission explanations.
- Offline fallback for basic commands where feasible.
- Network/battery-aware operation and graceful recovery from errors.
- Automated debug build and CI checks; test on a real Android device before release.
- Safety Approval Gate, Prompt-Injection Shield, Activity Log, emergency Kill Switch and user-controlled data export/deletion.

## Integrated capabilities across the original Jarvis feature areas

The additional advanced capabilities are part of the original Jarvis product scope, not a separate product or a second feature list. They are grouped into the original areas below; detailed engineering acceptance checks remain in [ADVANCED_FEATURES_SPEC.md](ADVANCED_FEATURES_SPEC.md).

- **Voice brain:** Hinglish real-time voice, interruption, optional voice-print convenience signal, voice workflow creation and proactive spoken alerts.
- **Personal AI brain:** Long-term user-controlled memory, Digital Twin what-if planning, Deep Research, Meeting Copilot and scoped Multi-Agent collaboration.
- **Phone assistance and controls:** Autonomous Agent Mode, screen understanding and accessibility computer control, with explicit approval for consequential actions.
- **Multi-step routines:** Voice Workflow Builder, safe agent orchestration, cancellation and recovery.
- **Camera and information tools:** Scam/phishing checks, document understanding and research source collection.
- **Device and smart-home integrations:** Local-first privacy, offline operation and explicit permission boundaries for connected systems.
- **Learning and advanced tools:** Digital Twin simulations, research synthesis and GitHub-assisted development with patch review.
- **Reliability, privacy and delivery:** Safety Approval Gate, Prompt-Injection Shield, Self-Healing, encrypted Personal Document Vault, Activity Log, Kill Switch and user-controlled data export/deletion.

The 3D Jarvis visual design is a shared interface requirement across all feature areas, not a separate feature. The additional Android-only dashboard, settings, Gmail, security, AI-model, automation, accessibility, plugin and reliability requirements supplied on 2026-12-27 have been merged into these same original areas; they are not a separate feature list. Repeated items refine existing scope rather than being counted twice.

## Implementation status (updated 2026-12-08)

Status key: **Implemented in code** means a code path exists; it does not mean verified on every phone. **Partial** means the feature needs more work. **Planned** means it is not implemented yet.

| Area | Current status | Notes |
|---|---|---|
| Push-to-talk speech | Partial | Android SpeechRecognizer; device language/service support affects results. |
| Background wake phrase | Partial | Foreground microphone service; not a dedicated always-on low-power wake-word engine. Since the 2026-12-19 completion pass, unmatched wake-phrase requests are answered by the consented cloud AI (not only fixed commands). |
| Stop voice command | Implemented in code | "Ruko", "रुको" and "stop" are handled in the background service; interruption timing still needs device testing. |
| Hindi/English selection | Partial | Selectable speech language; robust Hinglish and automatic language switching remain. |
| Text-to-speech | Partial | Android TTS with Hindi locale and selectable Normal / Slow / Fast speech rate; background service reads the same saved rate. Voice selection and emotion remain. Device playback still needs testing. |
| Basic phone commands | Implemented in code | Torch, volume, battery level, timer, alarm list, time/date, dialer, app launch, YouTube/search/Maps and selected system settings. Offline calculator ("25 plus 17", "10 percent of 250") and a spoken help command were added on 2026-12-19. |
| Accessibility commands | Partial | Back/home/recents, scroll, read screen and tap visible text. Registration was fixed on 2026-12-19 (service exported, correct `android.accessibilityservice` meta-data name); still requires user-enabled Accessibility and device testing. |
| Message / WhatsApp draft | Added in code | Opens a draft/composer only; user reviews and sends manually. |
| Email draft | Added in code | Opens an email draft; user reviews and sends manually. |
| Calendar event draft | Added in code | Opens a calendar insertion screen; user confirms date/time and saves. |
| News / weather shortcuts | Added in code | Opens online information pages; no in-app live data integration yet. |
| Camera / gallery shortcuts | Added in code | Opens installed apps; object/text recognition is still planned. |
| AI provider chat | Partial | One shared client (`AiClient`) and one prompt source (`AssistantPersona`). The Gemini path now uses `systemInstruction` and a supported model instead of a shut-down `gemini-2.0-flash` ID and a prefilled model turn. Model IDs are centralised and can be overridden per provider from the UI, with an AI connection test. Provider quotas and key protection still need review. |
| Persistent conversation memory | Partial | Optional encrypted local chat history shared by chat and voice; long-term facts are user-entered with add/edit/delete/import/export and retention limits. Automatic preference learning remains planned. |
| Routines / multi-step actions | Basic custom routine management plus voice-to-routine preview/save added in code | Users can create, list, edit, delete and invoke named routines with alarm-list, Google News and calendar-draft steps. The voice builder previews recognized supported steps before saving. Arbitrary app/action steps, reliable step orchestration and device testing remain planned. |
| Smart-home / vehicle integration | Planned | Requires compatible authenticated services and supported APIs. |
| Reminders, meetings and booking integrations | Local voice reminders with reboot recovery added in code | Relative-time reminders are stored in encrypted preferences and restored after BOOT_COMPLETED; a visible control requests Android 13+ notification permission. Android battery restrictions may delay inexact alarms; force-stop can defer boot broadcasts. Calendar/meeting drafts and external booking integrations remain partial/planned. |
| Offline AI / low-battery mode | Partial | Offline command set now includes calculator, battery, time/date, help, torch/volume, alarms/timers/reminders, drafts and routines. No on-device LLM or low-power wake-word engine is included. |
| CI debug APK | Verified in CI | Workflow run [50488256697](https://github.com/vishgyeee/Jarvis-/actions/runs/50488256697) passed `testDebugUnitTest` and `assembleDebug` and uploaded both the debug APK and the unit-test report. |
| Real-device release testing | Not verified | Must be tested on the target phone before calling the app release-ready. |

### Safety and confirmation rules
- Never silently send SMS, WhatsApp messages or emails; show a draft and let the user review/send.
- Do not place calls, make purchases, execute trades, unlock doors or control a vehicle without a clear confirmation and a supported integration.
- Keep API keys out of source control. Encrypted local preferences help protect stored values but do not make keys impossible to extract from a running/decompiled app.

### Phase A trust foundation — initial code added (2026-12-08)

| Control | Status | Current boundary |
|---|---|---|
| Central safety policy | Deny-by-default classification added | Explicit safe action keys are allowlisted; sensitive actions require approval; unknown actions are denied. Exact-action one-use approval remains limited to the visible screen-label confirmation flow. Unsupported external actions stay blocked or open only user-reviewed drafts. |
| Activity log | Added in code | Encrypted local event labels, bounded to the latest 100 entries; message bodies and API keys are not logged. |
| Emergency kill switch | Added in code | Main screen and Advanced Tools provide stop controls; activation stops foreground voice service and blocks command handling, microphone restart and cloud AI requests until re-enabled. Device verification pending. |
| Local-first cloud consent | Added in code | Cloud AI sending is OFF by default; user must opt in before a provider request is sent. Offline local AI is not included. |
| Prompt-injection shield | Initial prompt boundary added | System instructions treat user text and external content as untrusted; robust structured isolation and adversarial testing remain. |
| Accessibility tap gate | Partial | Generic voice tap commands are denied unless an exact action is approved; screen preview uses exact-action one-use tokens. Fresh-node checks and broader device testing remain. |

The Phase A foundation and reminder reboot-recovery integration are present in code on the integration branch. Automated CI has passed for earlier commits; every new commit must pass its own run. CI build success alone does not verify reboot behavior. Continue tracking each feature as partial until its acceptance criteria and device checks are met.

## Current repository baseline (reviewed)
The existing Android project has a basic activity, a command engine, an accessibility service, a foreground speech service, provider API calls, and a GitHub Actions debug-APK workflow. Several roadmap items are not implemented yet. Do not describe them as completed until code and device tests verify them.

## Integrated implementation progress by original Jarvis area

Advanced capabilities are tracked under the original product areas rather than as a second user-facing feature list. The engineering acceptance checklist remains in ADVANCED_FEATURES_SPEC.md. Long-Term Memory now has configurable retention limits (25, 50 or 100 items), duplicate-safe import, and clean export. Automated validation is pending for this change.

### Multi-Agent Team integration — 2026-12-27

- Added a user-confirmed, bounded Planner/Researcher/Checker workflow using public Wikipedia and Crossref records.
- Source excerpts are treated as untrusted evidence; the report warns that sources are not independently verified.
- No phone or external action is executed by this workflow. It is one in-app orchestrator, not three independent AI models.
- Multi-Agent results are combined with source links in one review screen. Unit tests cover source inclusion, empty results and approval boundaries.

### Completion pass — 2026-12-19

What changed in this pass (code complete, device verification still pending):

- Added `AiProviders` (single source of provider names, model IDs, key/model storage with validation),
  `AiClient` (shared request bodies, HTTP requests and reply parsing), `AssistantPersona` (one system
  instruction for chat, voice and research) and `Calculator` (offline spoken arithmetic).
- Fixed the broken Gemini integration: `systemInstruction` instead of a fake prefilled model turn, and a
  supported model instead of the shut-down `gemini-2.0-flash`. Model IDs can be changed in-app.
- Background voice listening now answers free-form questions through the same consented provider path
  instead of replying "command nahi aata".
- `CommandEngine.handle` now reports whether a built-in command matched, so chat and voice fall back to
  AI consistently; added battery, help and calculator commands and a Contacts-permission request flow.
- Fixed accessibility registration in the manifest (exported service, correct meta-data name) and added
  an app theme, launcher icon, `.gitignore` and an explicit release build type (R8 off).
- CI now runs unit tests and uploads the test report alongside the APK.
- Unit tests grew from 66 to 90 (calculator, persona prompt, provider model validation and provider
  request/response parsing).

Verification for this pass: the GitHub Actions build (run 50488256697) passed `testDebugUnitTest` and
`assembleDebug` on the real Android toolchain and uploaded the debug APK. The 90 unit tests cover the
pure safety/planning logic, calculator, persona prompt, model validation and provider request/response
handling. Device behaviour — voice recognition, TTS, notifications, reboot recovery, accessibility and
live provider calls — is still unverified and must be tested on a real phone before a release is claimed.

### Integrated verification status

- Builds #78–#85 passed on earlier advanced-feature commits.
- Builds #86–#90 exposed a regression in the hardened action-name policy and its new tests. The policy normalization was simplified and corrected.
- Builds #91–#94 passed after the correction; the latest run includes the privacy center, custom quiet-hours UI and roadmap updates.
- Latest CI run #94 completed successfully, including `testDebugUnitTest`, `assembleDebug` and APK artifact upload.
- No target-phone installation, reboot, notification, accessibility or voice test has yet been recorded. CI success is not a substitute for device testing.
### Round-2 feature pass — 2026-12-19 (code complete, device verification pending)

The eleven items requested in this pass, with the honest boundary of each:

| Requested feature | Status | What exists | Boundary |
|---|---|---|---|
| AI Analysis & Predictions | Implemented in code | `AnalysisEngine` (statistics, least-squares projection, volatility, text insight) + `AnalysisActivity` | Straight-line extrapolation and keyword counting only; no trained model, no external data. 9 unit tests. |
| Engineering Assistance | Implemented in code | `EngineeringAssistant` + `EngineeringActivity` (Ohm, power, divider, RC, gears, projectile, temperature/measure conversion) | Textbook ideal formulae with assumptions shown; no component library, tolerance or loss modelling. 8 unit tests. |
| Simulation System | Implemented in code | `ScenarioSimulator` + `SimulatorActivity` (savings goal, EMI, investment growth, sampled projectile trajectory) | Deterministic maths; no tax, fees, inflation or market scenarios; not financial advice. 10 unit tests. |
| Feedback Learning System | Implemented in code | `FeedbackPolicy`, encrypted `FeedbackStore`, 👍/👎 in chat, dashboard/settings summary | Local aggregate statistics only; a single coarse style hint may enter the prompt; no model training, no upload, can be disabled or cleared. 8 unit tests. |
| Natural Conversation System | Implemented in code | `ConversationManager` (offline small talk, follow-up rewrite, bounded history) + wiring in chat and voice service | Rule-based follow-up detection, not a dialogue model. Hindi/Hinglish/English small talk only. 9 unit tests. |
| Personality / human-like behaviour | Implemented in code | `Personality` profiles injected into `AssistantPersona`, greeting/acknowledgement lines, settings toggle | Tone and phrasing only; safety rules are shared by every profile. 6 unit tests. |
| Settings Menu | Implemented in code | `SettingsActivity` with personality, TTS, conversation context, animations, feedback learning, privacy actions | Cloud-AI consent and kill switch intentionally remain on the main screen. |
| Complete Feature Settings | Implemented in code | `AppSettings` typed accessors + summary/reset + privacy export line | Preferences are local encrypted storage only; no cloud sync. |
| 3D futuristic UI design | Implemented in code (honest) | `JarvisRadarView` hero, neon panels, `JarvisUi` screen kit | Canvas/vector rendering with depth shading — **not** a 3D engine or shader pipeline. Animations can be switched off. |
| 3D buttons & animations | Implemented in code (honest) | `Jarvis3DButton`: gradient face, rim light, ground shadow, press-depth and pulse animation | 2D vector drawing; no physics engine. `Jarvis3DStyle` still styles framework widgets. |
| Modern Jarvis dashboard | Implemented in code | `DashboardActivity`: radar hero, 4 status cards, quick actions, feedback summary, recent activity | Data shown is real local state (memory count, feedback %, consent, kill switch, activity log); no fake metrics. |

Verification for this pass: `187` JVM unit tests pass locally (0 failures, 0 compile errors) using the
same Kotlin/Android stub harness, and the GitHub Actions run for the push records the CI result below.
Device verification (touch animation feel, radar frame rate, TTS/voice small talk, real provider calls)
is still pending and must be done on a phone before calling any of this release-ready.

CI for this pass: run [50489921870](https://github.com/vishgyeee/Jarvis-/actions/runs/50489921870) passed
`testDebugUnitTest`, `assembleDebug` and both artifact uploads. The first run of the same app code
(run 50489718941) failed in the unit-test step; its raw log could not be downloaded from the runner
network, so the workflow now prints failures as an annotation, and the unchanged code passed on the
next push. CI green still says nothing about device behaviour.


### Voice feature pass — 2026-12-19 (13 requested items)

All 13 items requested for the voice assistant, with the honest boundary of each:

| Requested item | Status | What exists in code | Boundary / honest limit |
|---|---|---|---|
| Voice Assistant (voice control) | Implemented in code | Push-to-talk chat mic + background wake-phrase service, both routed through `CommandEngine` then the AI | Device microphone/recogniser behaviour still unverified |
| Hindi Voice Support | Implemented in code | `hi-IN` recognition + Hindi TTS language, Hindi greeting/small talk | Hinglish words inside Hindi recognition vary by phone |
| English Voice Support | Implemented in code | `en-IN` recognition + English TTS language | — |
| Hinglish Voice Support | Implemented in code | `LanguagePolicy` Hinglish mode: `hi-IN` recognition, sentence-wise Hindi/English TTS (`script()`) | Recognition engines do not have a true Hinglish model; tone may switch between engines |
| Voice se Chat aur Typing | Implemented in code | Recognised speech fills the chat box (`chatInputRef`) and runs the same command/AI route; typed input unchanged | — |
| Natural Human Voice Reply | Implemented in code | Device TTS voices, speech rate, pitch and a preview button | "Natural" is as good as the installed TTS voice; `VoicePicker` cannot add voices |
| Male / Female Voice Selection | Implemented in code (guessed) | `VoicePicker.guessGender` from voice names + offline/quality scoring | Android exposes **no** gender field, so this is a heuristic; custom picker always wins |
| Custom Voice Selection | Implemented in code | Full installed voice list in Settings → tap to select, saved encrypted, preview | Engines with opaque names give no gender hint |
| Jarvis Wake Word Activation | Implemented in code | `WakePhrase` variants (`jarvis`, `hey/ok jarvis`, `जार्विस`, `ओके जार्विस`) | It is a speech-recognition wake phrase, not a low-power wake-word chip |
| Always Listening Mode | Implemented in code | Toggle starts the foreground listening service; auto-restarts after errors | Costs battery; Android may limit background mic on some builds |
| Background Operation | Implemented in code | Foreground service + notification with Stop, resumes after boot only when started manually | Force-stop by the OS/user stops it |
| Low Battery Background Optimization | Implemented in code | `BatteryGuard`: charging = full speed, ≤20% = 2× delay, ≤10% = service stops itself and the main screen refuses to start listening; toggle in Settings | Thresholds are fixed constants, not per-phone tuned |
| Human Emotion Detection | Implemented in code (text only) | `EmotionEngine` classifies happy/excited/sad/angry/stressed from words, caps and punctuation and adds a tone instruction to the prompt + an empathetic opener | **Voice tone, loudness and face are not analysed** — the recogniser returns text only. No medical inference |

New pure units are covered by `LanguagePolicyTest`, `EmotionEngineTest`, `VoicePickerTest`,
`BatteryGuardTest` and `WakePhraseTest` (37 tests), bringing the suite to **187 passing tests** locally.
CI for this pass: run [50491657063](https://github.com/vishgyeee/Jarvis-/actions/runs/50491657063) passed
`testDebugUnitTest`, `assembleDebug` and both artifact uploads. Device checks that are still missing:
Hindi/Hinglish recognition quality, TTS voice switching and preview, wake-phrase accuracy in a real
room, battery-saver behaviour over a day, and emotion tone on a real conversation.


### Step 1 of the new build order — dashboard + voice engine (2026-12-19)

The user supplied a 13-module product spec with a build order. Work is done module by module; this
entry covers **build-order step 1 (dashboard + voice engine)** only.

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| One home screen with today's tasks | Implemented in code | `DashboardActivity` tasks widget reads local scheduled reminders from encrypted prefs | Shows reminders created by Jarvis; no third-party task sync |
| Calendar | Implemented in code | `CalendarReader` queries `CalendarContract.Instances` for today | Needs the READ_CALENDAR runtime permission; read-only |
| Important unread emails | **Not implemented** | Email widget explains it needs Gmail OAuth (module 5) and offers "Gmail kholo" | No invented unread counts |
| Weather | **Partial** | Weather widget opens a weather page | No weather API/provider integrated yet, so no temperature is shown |
| System status (battery, network, storage) | Implemented in code | `SystemStatus` reads BatteryManager, ConnectivityManager/NetworkCapabilities, StatFs | Values are device readings; unknown readings are labelled unknown |
| Quick-action buttons | Implemented in code | Actions widget: Ask Jarvis, Analysis, Simulation, Engineering, Settings, All tools | — |
| Customizable widgets (add/remove/rearrange) | Implemented in code | Show/hide checkbox + ↑/↓ reorder, stored via `AppSettings`, reset to default | Fixed widget set; no drag-and-drop or user-created widgets |
| Dark and light theme | Implemented in code | `JarvisUi.applyTheme`, dashboard toggle, palette in every JarvisUi-based screen | Canvas 3D buttons and dialogs keep the dark glass style; main chat screen is still dark |
| Live Jarvis status (listening / thinking / acting) | Partial | Dashboard shows LISTENING / IDLE / STOPPED from the service and kill switch | No global "thinking/acting" state yet; those exist only inside the chat screen |
| Every dashboard feature operable by voice | Implemented in code | `DashboardVoice` + `CommandEngine.runDashboardVoice` for 12 actions incl. Hindi phrases | Voice opens sections/screens; it does not navigate inside a widget |
| Voice feedback plus on-screen text for every action | Implemented in code | Each match has a spoken reply and the target screen scrolls to the section | — |

New tests: `DashboardWidgetsTest` (10) and `DashboardVoiceTest` (8), taking the suite to **207**.

CI for this step: run [50497475045](https://github.com/vishgyeee/Jarvis-/actions/runs/50497475045)
passed `testDebugUnitTest`, `assembleDebug` and both artifact uploads. Device checks still open:
widget layout feel, theme switching, calendar permission dialog and voice navigation timing.
Still to build from the spec (next steps): central settings search/backup/reset (step 2), app lock and
voice authentication (step 3), provider/model routing with usage tracking (step 4), Gmail OAuth (step 5),
overlay bubble + broad accessibility control (step 6), memory/automation/plugins (step 7), plus the
computer-grade items that need external services (weather API, email, smart home).


### Step 2 of the new build order — central settings, search, backup, reset (2026-12-19)

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| One main Settings page with a section for every module | Implemented in code | `SettingsActivity` renders `SettingsCatalog` groups: Dashboard, Voice, Conversation, Learning, AI, Privacy, About | Modules that are not built yet (Gmail, phone control) are not listed as if they were |
| Search bar inside settings | Implemented in code | Live search over title, summary and keywords (`SettingsCatalog.search`), multi-token matches, section-ordered results | Simple substring matching, no fuzzy scoring |
| Export settings backup | Implemented in code | JSON from an allow-list (`SettingsBackup.export`) + copy to clipboard | Preferences only; secrets excluded by design |
| Import settings backup | Implemented in code | Paste JSON → `SettingsBackup.parse` validates version/types/ranges → `SettingsBridge.writeValues` | Unknown or out-of-range keys are rejected and reported |
| Reset to defaults | Implemented in code | Confirm dialog → defaults written + dashboard layout reset | Does not delete API keys, memory, reminders, chat history or feedback |
| Every feature has its own on/off toggle | Implemented in code | Catalog toggles for theme, greeting, animations, analysis/simulation/engineering/tools modules, TTS, battery saver, context, emotion, feedback | Modules without a real implementation are absent instead of fake toggles |
| Per-feature permissions and options | Partial | Calendar permission prompt on the dashboard, voice/pitch/widget options, module switches | A dedicated per-feature permission page is still pending (module 6/step 3 work) |
| Changes apply instantly without restart | Implemented in code | All writes go through `AppSettings`; theme uses an activity rebuild only to repaint colours | — |

New tests: `SettingsCatalogTest` (9) and `SettingsBackupTest` (10), taking the suite to **224**.
CI for this step: run [50498035422](https://github.com/vishgyeee/Jarvis-/actions/runs/50498035422)
passed `testDebugUnitTest`, `assembleDebug` and both artifact uploads. Device checks still open:
search keyboard behaviour, backup copy/paste on a real phone, and theme repaint timing.

Remaining from the 13-module spec: app lock + voice authentication (step 3), AI provider/model per task with
fallback and usage tracking (step 4), Gmail OAuth (step 5), overlay bubble + broad accessibility phone
control (step 6), memory/automation/plugins (step 7), plus service-backed integrations.


### Step 3 of the new build order — security & privacy (2026-12-19)

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| App lock (PIN / fingerprint / face) | Implemented in code | `AppLockPolicy` + `AppLockManager` + `LockActivity`: salted PBKDF2 PIN, 5-attempt/30s lockout, 5-minute session, `KeyguardManager` device-credential unlock | Uses the phone's own biometric/credential through Keyguard; no separate in-app fingerprint SDK |
| Voice authentication for sensitive commands | Implemented in code (passphrase gate) | `VoiceAuthPolicy` + `VoiceAuthStore` + `SafetyCenter.evaluate` deny sensitive actions without a fresh session; 3 attempts then 1-minute lockout | **Not a voiceprint**: an identical phrase from another person also passes. Clearly labelled everywhere |
| Encrypted storage for tokens and API keys | Implemented in code | EncryptedSharedPreferences (AES-256) for keys, PIN hash, passphrase hash, approvals, log | A rooted/compromised device can still extract data from a running app |
| Confirmation for sensitive actions | Implemented in code | `SafetyCenter` approval tokens + voice-auth session requirement | Coverage grows as new actions are added |
| Full activity log, viewable and exportable | Implemented in code | Settings → Activity log (view) and Export activity log (clipboard) | Bounded to 100 event labels; no message bodies |
| Clear data / delete memory | Implemented in code | Settings → Clear data removes memory facts, chat history and feedback ratings | Reminders and the document vault are cleared from their own screens |
| Permission manager | Implemented in code | `PermissionManagerActivity` with real grant status for mic, contacts, notifications, calendar, accessibility, overlay, battery optimization | Reports and deep-links only; Android still asks the user |
| Per-app control list | Implemented in code | `AppControlActivity` + `AppControlStore`; `CommandEngine.openApp` enforces it; banking/UPI/wallet packages always blocked | Enforcement is on Jarvis-driven opens now; accessibility-driven taps will use the same store in step 6 |

New tests: `AppLockPolicyTest` (9), `VoiceAuthPolicyTest` (9), `AppControlPolicyTest` (7) → suite **249**.
Also: settings backup still exports none of these security keys (a test enforces that).
Remaining from the 13-module spec: AI provider/model routing + usage (step 4), Gmail OAuth (step 5),
overlay bubble + broad accessibility control (step 6), memory/automation/plugins (step 7).


### Step 4 of the new build order — AI model settings (2026-12-19)

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| Per-task model selection | Implemented in code | `AiTaskPolicy` (chat, analysis, engineering, simulation, research) + `AiModelPolicy` + `AiRouter`; stored per task in `AiModelStore` and applied in `AiClient.ask` | A task with provider AUTO follows the main screen selection |
| Real call sites for every task | Implemented in code | Chat/voice = chat task; `AiExplain` "AI se samjhao" on Analysis, Engineering and Simulator screens; deep research = research task | Explain buttons need cloud-AI consent + key, and never send anything automatically |
| Temperature & max tokens | Implemented in code | Clamped 0.0–1.0 and 64–2000, sent in all three provider request bodies | No streaming/top-p controls yet |
| Fallback model/provider | Implemented in code | Ordered plan in `AiRouter.plan`; the shared client retries only providers with a saved key | The main-screen chat path retries through `AiClient.ask`; research retries are not wired |
| Token usage & cost | Implemented in code | `AiUsageParser` reads provider `usage`, `AiUsage` estimates otherwise; micro-dollar cost from editable example prices, per-task and total counters in `AiSettingsActivity` | Estimate, not the provider bill |
| Model settings screen | Implemented in code | `AiSettingsActivity`: per-task provider/model/temperature/tokens/reset, fallback, prices, usage | Model IDs are validated but not verified against the provider catalogue |

New tests: `AiTaskPolicyTest` (4), `AiModelPolicyTest` (10), `AiPricingTest` (3), `AiUsageTest` (8),
`AiUsageParserTest` (6), `AiRouterTest` (6) → suite **286**.
Remaining: Gmail OAuth (step 5, needs the user's Google Cloud client ID), overlay bubble + broad
accessibility phone control (step 6), memory/automation/plugins (step 7).


### Step 5 of the new build order — Gmail (2026-12-19)

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| Gmail OAuth connect | Implemented in code | `GmailPolicy` (auth URL, PKCE S256, state, token parsing), `GmailAuth` (encrypted client ID/verifier/state/tokens), `GmailActivity` connect + redirect handling | Needs **your** Google Cloud OAuth client ID; live round trip unverified |
| Inbox read / unread count | Implemented in code | `GmailParser` (message list, headers, text body, unread flag), `GmailClient.inbox/unreadCount`, dashboard widget + inbox preview | Latest messages only; no attachments, labels or search UI |
| Send mail | Implemented in code | Compose → review dialog → `SafetyCenter.issueOneTimeApproval` + `consumeOneTimeApproval` → `messages/send` with RFC 822 built locally (header-injection safe, RFC 2047 subjects) | Blocked by kill switch, missing consent or an unsolved voice-auth gate |
| Voice + status | Implemented in code | "inbox check" (cached, with sync age), "gmail kholo", Settings Gmail section (connect/status/sync/disconnect) | Voice never sends mail directly — sending stays on the confirmed screen |
| Token security | Implemented in code | EncryptedSharedPreferences, refresh with 60 s skew, single 401 retry, tokens redacted in display | A rooted device with a running app can still read them |

New tests: `GmailPolicyTest` (11), `GmailParserTest` (10) → suite **308**.
Remaining: overlay bubble + broad accessibility control (step 6), memory/automation/plugins (step 7),
plus unbuilt items (smart-home, vehicle, camera OCR, voiceprint, on-device LLM,
release signing, weather API).


### Step 6 — Android accessibility and floating emergency control (2026-12-27)

| Spec item | Status | What exists | Boundary |
|---|---|---|---|
| Optional floating status bubble | Implemented in code | FloatingControlService starts only from Permission Manager after the user grants Android overlay access; shows Jarvis state and a visible one-tap STOP control | It is a user-started ordinary service, not guaranteed to survive Android/OEM process reclamation; no silent startup |
| One-tap emergency stop | Implemented in code | STOP activates the global Kill Switch and stops the voice service; bubble can be closed separately | Device/OEM verification still required |
| Accessibility screen access | Partial | Service now explicitly requests window-content access, bounds traversal, reads text/content descriptions, and performs exact-label taps | Requires manual Accessibility enablement; UI elements without accessible labels cannot be controlled |
| Per-app control enforcement | Implemented in code | Screen read, scroll and tap check the active app against AppControlStore; protected banking/UPI/wallet packages remain blocked by the existing policy | Does not guarantee every third-party app exposes a complete accessibility tree |
| Honest action results | Implemented in code | Back/home/recents and scroll commands now report the actual Android action result rather than assuming success | Long-press, gesture swipe, general text entry, screenshot capture and full app coverage remain unimplemented |
| Lock-screen control | Not implemented | No lock-screen bypass or hidden interaction | Device must be unlocked; Android authentication remains authoritative |

No automated test count is claimed for this pass yet. The PR's GitHub Actions run must pass unit tests and debug APK assembly before merge. Physical testing is still required for overlay permission, one-tap stop, service lifecycle, accessibility binding and app allow-list behaviour on the target Android phone.
