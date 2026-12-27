# Jarvis — a personal AI assistant for Android

Jarvis is an Android (Kotlin) voice assistant that runs **local-first**: phone commands, memory,
documents and the activity log stay on the device, and cloud AI is used only after you explicitly
enable it and add your own provider key.

The app is built as a single debug-installable APK (see [Build](#build)).

> Status: functional prototype. Everything below exists in code, and CI builds a debug APK and runs the
> unit tests (latest verified run is recorded in the roadmap; 308 unit tests). Device behaviour — voice, notifications, accessibility, reboot recovery,
> live provider calls — still needs testing on a real phone. The roadmap documents the honest state of
> each feature.

---

## What it does

### Voice
- Push-to-talk via Android `SpeechRecognizer`, with **Hindi / English / Hinglish** modes.
- Hinglish mode: recognition uses `hi-IN` (best effort for romanised Hindi) and spoken replies are
  split sentence by sentence, each read with the matching Hindi or English engine.
- Spoken replies can use **any installed TTS voice**: male/female preference (guessed from the voice
  name, Android exposes no gender field), a custom voice picker, pitch control and a preview button.
- Voice dictation also **fills the chat box**, so the recognised sentence can be edited before sending.
- Emotion-aware tone: words/capitalisation/punctuation are classified (happy, sad, angry, stressed)
  and only the reply *tone* changes. Voice pitch is never analysed — the recogniser returns text only.
- Optional **background listening** foreground service: say “Jarvis …” followed by a command.
  Wake variants include `hey/ok jarvis` and `जार्विस`.
- Battery-aware listening: full speed while charging, slower below 20%, stopped at 10%, and the main
  screen refuses to start always-listening on a critical battery (toggleable in Settings).
- Interruption words: `ruko`, `रुको`, `stop`.
- Free-form questions are answered by the selected cloud AI — from the chat box **and** from the
  background voice service.
- Text-to-speech with Hindi/English locale and a Normal / Slow / Fast speaking rate.

### Personal AI brain
- Three providers: **Claude**, **Gemini**, **OpenRouter**.
- Model IDs are centralised and **user-overridable** per provider, because providers retire models.
- Optional encrypted chat history, response styles (short / balanced / detailed), and a
  **connection test** button.
- Long-term memory is user-entered only: add / edit / delete / import / export, with a retention limit.
- Every prompt carries a shared safety instruction from `AssistantPersona`, which marks user text,
  web pages, documents and screen text as untrusted data.

### Phone commands (work offline)
- Torch, media volume, battery level, time/date.
- Alarms, timers, timed reminders (survive reboot; respect quiet hours and notification permission).
- Dialer with contact lookup (requests Contacts permission when needed), SMS/WhatsApp/email drafts,
  calendar drafts — all opened for **you** to review and send.
- Launch installed apps, YouTube / Maps / Google search, Google News, weather, Wi-Fi/Bluetooth settings.
- Calculator: “25 plus 17”, “10 percent of 250”, “50 guna 2”.
- Help: “kya kar sakte ho”.

### Accessibility (opt-in)
Back / Home / Recents, scroll, read visible screen text, and tapping an **exact visible label** after a
one-time approval. The system registration is fixed (see [Safety](#safety-model)).

### Routines and advanced tools
- Custom routines (alarm list, news, calendar) created by UI or by voice, with preview before saving.
- Autonomous Agent: visible plan, only reversible allow-listed app navigation runs, Stop cancels,
  kill switch aborts.
- Digital Twin budget what-if arithmetic, Deep Research (Wikipedia + Crossref + optional cited AI report),
  Meeting Copilot notes, Scam/Phishing guard, Multi-Agent brief.
- Encrypted Personal Document Vault (AES-GCM key in the Android Keystore, 2 MB text limit).
- Self-healing diagnostics, local privacy centre with export, quiet hours, activity log, kill switch.

### Dashboard, analysis, simulation and settings (2026-12-19 pass)
- **Control Deck** (`DashboardActivity`) — hologram radar hero, live Jarvis state (listening / idle /
  stopped), greeting, dark/light theme, and ten dashboard widgets: today's reminders, today's calendar
  events (with permission), email, weather, system status (battery / network / storage), Jarvis state,
  voice settings, quick actions, feedback and recent activity.
- **Customizable widgets** — hide/show and move any widget up or down from the WIDGETS dialog; the
  layout is stored locally (`DashboardWidgets`), and every widget keeps at least one item visible.
- **Voice-controlled dashboard** — "dashboard kholo", "aaj ke tasks dikhao", "calendar dikhao",
  "gmail kholo", "weather kholo", "system status batao", "theme badlo", "analysis kholo" and Hindi
  equivalents open the right section or screen and speak a confirmation (`DashboardVoice`).
- **Honest gaps on the dashboard:** the email card says Gmail needs OAuth (module 5) and the weather card
  opens a weather page instead of showing invented numbers. Calendar events are real device data.
- **AI Analysis & Predictions** (`AnalysisActivity`) — statistics, least-squares trend with the next
  three values, volatility, and text insight (sentiment, keywords, action items). Runs on-device.
- **Simulation System** (`SimulatorActivity`) — savings goal, loan EMI, monthly-investment growth and
  a sampled ideal projectile trajectory. Every result prints the assumptions it used.
- **Engineering Assistance** (`EngineeringActivity`) — Ohm's law, DC power, voltage divider, RC time
  constant, gear pair, projectile formulae and temperature/measure conversion, each with its formula.
- **Feedback learning** (`FeedbackPolicy` / `FeedbackStore`) — 👍/👎 after an answer is aggregated
  locally; only a coarse style preference (never the questions) can reach the prompt, and it can be
  switched off or cleared.
- **Natural conversation** (`ConversationManager`) — small talk is answered offline and short
  follow-ups in the voice path are rewritten with the previous question as context.
- **Personality** (`Personality`) — Professional / Friendly / Witty / Mentor profiles change the
  prompt tone plus greeting and acknowledgement lines.
- **Feature settings** (`SettingsActivity`) — one searchable screen for every module, driven by the
  `SettingsCatalog` data list: theme, dashboard widgets, per-module on/off switches, language, voice,
  pitch, TTS, battery saver, personality, context, emotion, feedback, AI status and privacy actions.
  Every change applies instantly (no restart). Cloud-AI consent and the kill switch deliberately stay
  on the main screen.
- **Settings backup** (`SettingsBackup`) — export/import a JSON backup of an allow-listed set of
  preferences, plus "reset to defaults". API keys, chat history, memory facts, reminders, feedback
  events and vault data are never exported, and import can only write allow-listed keys.
- **"3D" UI honesty:** the buttons (`Jarvis3DButton`) and the radar hero (`JarvisRadarView`) are
  Canvas-drawn 2D vector graphics with depth shading, press physics and glow animation. There is no
  3D engine, model file, texture or GPU shader anywhere in the project.

---

## Build

Requirements: **JDK 17**, **Android SDK 34**, Gradle **8.9+** (or Android Studio Ladybug or newer).

```bash
gradle testDebugUnitTest     # JVM unit tests
gradle assembleDebug         # debug APK
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

This repository intentionally has no committed Gradle wrapper binary; use your local Gradle 8.9+
installation, Android Studio, or the CI workflow below. Install the APK on a device with
`adb install -r app-debug.apk`.

### Continuous integration
`.github/workflows/main.yml` runs `testDebugUnitTest` and `assembleDebug` on every push and pull
request to `main`, then uploads the **Jarvis-APK** artifact (and the test report).

---

## First run checklist

1. **Microphone** — allowed when you first tap the mic.
2. **AI provider** — pick Claude / Gemini / OpenRouter, paste your own API key, press *Key save karo*.
   Keys are stored in `EncryptedSharedPreferences`, never in source control.
3. **Model ID** — *AI model* lets you override the default; press *Default* to reset.
4. **Cloud AI consent** — off by default. Without it, no question ever leaves the phone.
5. **Connection test** — verifies key, model and network.
6. **Notifications** (Android 13+) — needed for reminders.
7. **Accessibility** — optional; enable “Jarvis screen control” manually in Android Settings.

---

## Security features (2026-12-19 pass)

- **App lock** (`AppLockPolicy`, `AppLockManager`, `LockActivity`) — 4–8 digit PIN stored only as a
  salted PBKDF2 hash, 5-attempt lockout with a 30 second cooldown, 5 minute unlock session, and the
  phone's own lock (PIN / pattern / password / attached fingerprint or face) as an alternative via
  `KeyguardManager`. The chat UI is never built before a successful unlock, and Back does not bypass it.
- **Voice authentication** (`VoiceAuthPolicy`, `VoiceAuthStore`) — an optional secret passphrase
  (3–12 words) whose hash is stored locally. Sensitive actions (send / call / delete / pay …) are
  refused by `SafetyCenter.evaluate` until the owner speaks the passphrase for a 3 minute session.
  **Honest limit:** this checks *what was said*, not a voiceprint — a stranger reading the same
  phrase would pass. The UI and roadmap say so.
- **Permission manager** (`PermissionManagerActivity`) — real status of microphone, contacts,
  notifications, calendar, accessibility service, overlay and battery optimization, each opening the
  correct Android screen. Nothing is requested without a tap.
- **Per-app control list** (`AppControlPolicy`, `AppControlStore`, `AppControlActivity`) — choose all
  apps, or only a ticked list. Banking / UPI / wallet packages are blocked from automated control in
  every mode, and `CommandEngine.openApp` refuses blocked apps with a spoken reason.
- **Data controls** — export the activity log to the clipboard, and clear local memory + chat history
  + feedback ratings from Settings without touching API keys.

## Gmail (2026-12-19 pass)

- **Your own Google Cloud project** — `GmailPolicy` builds an OAuth 2.0 + PKCE consent URL from a
  client ID you paste in (Android/Desktop public client, no client secret). Redirect URI:
  `com.jarvis.app://oauth2redirect` (must be registered in that project).
- **Scopes are minimal** — `gmail.readonly` for the inbox and `gmail.compose` for sending. Nothing
  about attachments, labels editing or mailbox management is requested.
- **Tokens stay on the phone** — EncryptedSharedPreferences; access tokens refresh automatically
  with a 60 second safety margin, and only one retry happens on a 401.
- **Sending needs a human** — compose → review dialog (To/Subject/body) → one-time approval token →
  send. Emergency stop, missing consent or an unsolved voice-auth gate all block the send.
- **Voice + dashboard** — "inbox check" reports the cached unread count and latest subjects,
  "gmail kholo" opens the Gmail screen, and the dashboard email widget shows real unread numbers
  once connected (never a fake list).

Honest limits: this module cannot be verified without your own client ID — the OAuth round trip,
token refresh and send call are untested against Google. Inbox preview shows the latest messages
only (no attachments, labels or search UI), and the redirect URI must match the one registered in
your Google Cloud project, otherwise Google returns `redirect_uri_mismatch`.

---

## AI model settings (2026-12-19 pass)

- **A model per task** — chat, analysis, engineering, simulation and research each get their own
  provider, model ID, temperature (0.0–1.0) and max tokens (64–2000). `AiRouter` resolves it per
  request; `AiModelPolicy` clamps every stored value so a hand-edited or imported value can never
  reach a network call.
- **Real call sites** — chat/voice uses the chat task, "AI se samjhao" buttons on the analysis,
  engineering and simulation screens use their own task, and deep research reports use the research
  task with a larger token budget.
- **Fallback provider** — if the primary provider fails (network, quota, retired model) the shared
  client retries the fallback provider, but only when that provider has a saved key. Consent and
  the kill switch are still checked first.
- **Usage & cost, locally** — token counts come from the provider's own `usage` block when it sends
  one, otherwise a 4-characters-per-token estimate. Cost uses editable example prices in
  micro-dollars and is always labelled an estimate. Counters live on the phone and can be reset.

Honest limits: example prices are not your provider bill, the estimate is not exact, and a model ID
is only as valid as the provider's current catalogue.

---

## Safety model

- **Deny-by-default action policy.** `SafetyCenter` allow-lists reversible navigation actions; unknown
  actions are denied; sensitive ones require a fresh, exact-action one-time approval token.
- **Nothing is silently sent.** Messages, email and calendar events open as drafts for you to confirm.
  Calls open the dialer — Jarvis never places a call itself.
- **Accessibility taps** are limited to an exact visible label you approved, through a short-lived token.
- **Prompt-injection shield.** Screen text, documents, research sources and saved facts are quoted as
  untrusted data and never treated as instructions.
- **Kill switch.** Stops the voice service, blocks commands and cloud requests, and clears approvals
  until you turn it back on.
- **Activity log.** Encrypted, local, bounded to 100 event labels; never contains message bodies or keys.
- **Encrypted storage caveat:** encrypted preferences and the Keystore protect data at rest, but a
  rooted or compromised device can still extract a key from a running app.

---

## Project layout

| Path | Purpose |
|---|---|
| `MainActivity.kt` | Chat UI, settings, provider/model/key management, TTS |
| `JarvisService.kt` | Foreground wake-phrase listener and voice AI answers |
| `CommandEngine.kt` | Offline phone commands, routines, reminders, calculator routing |
| `AiClient.kt` / `AiProviders.kt` | Provider request bodies, HTTP requests, reply parsing, model IDs |
| `AssistantPersona.kt` | Shared system instruction (safety wording + memory + style) |
| `Calculator.kt` | Small spoken-arithmetic parser |
| `SafetyCenter.kt` | Action policy, approvals, activity log, kill switch, cloud consent |
| `JarvisAccessibilityService.kt` | Screen reading, navigation, approved taps |
| `AdvancedToolsActivity.kt` | All tools: memory, vault, research, agent, digital twin, privacy |
| `AdvancedFeatureEngine.kt` | Pure planner, scam checks, simulations, offline capability list |
| `LongTermMemory*.kt`, `DocumentVault.kt`, `QuietHours.kt`, `ReminderReceiver.kt` | Local user data |
| `PromptInjectionShield.kt`, `ResearchRepository.kt`, `Jarvis3DStyle.kt` | Untrusted-content handling, research, styling |
| `DashboardActivity.kt`, `JarvisRadarView.kt`, `Jarvis3DButton.kt`, `JarvisUi.kt` | Control deck, animated hero, Canvas 3D-styled buttons, shared screen kit (dark + light palettes) |
| `DashboardWidgets.kt`, `DashboardVoice.kt`, `SystemStatus.kt`, `CalendarReader.kt` | Widget order/visibility model, voice → dashboard actions, battery/network/storage reader, CalendarContract reader |
| `AppLockPolicy.kt`, `AppLockManager.kt`, `LockActivity.kt` | PIN hashing/lockout rules, encrypted lock storage, lock screen |
| `VoiceAuthPolicy.kt`, `VoiceAuthStore.kt` | Voice passphrase rules + hashed storage and session gate |
| `AppControlPolicy.kt`, `AppControlStore.kt`, `AppControlActivity.kt`, `PermissionManagerActivity.kt` | Per-app allow-list (banking blocked) and permission manager |
| `AiTaskPolicy.kt`, `AiModelPolicy.kt`, `AiModelStore.kt`, `AiRouter.kt` | Per-task model/temperature/token rules, storage and provider routing with fallback |
| `AiUsage.kt`, `AiUsageParser.kt`, `AiPricing.kt`, `AiExplain.kt`, `AiSettingsActivity.kt` | Token/cost maths, provider usage parsing, example prices, "explain with AI" block, settings screen |
| `GmailPolicy.kt`, `GmailParser.kt`, `GmailAuth.kt`, `GmailClient.kt`, `GmailActivity.kt` | OAuth/PKCE rules, Gmail JSON + RFC 822 building, encrypted token storage, REST client, connect/inbox/send screen |
| `AnalysisEngine.kt`, `EngineeringAssistant.kt`, `ScenarioSimulator.kt`, `InputParsing.kt` | Pure analysis/prediction, engineering formulae, what-if simulations, input validation |
| `ConversationManager.kt`, `Personality.kt` | Small talk + follow-up context, personality profiles |
| `LanguagePolicy.kt`, `EmotionEngine.kt`, `VoicePicker.kt`, `BatteryGuard.kt`, `WakePhrase.kt` | Hindi/English/Hinglish routing, text emotion → tone, TTS voice selection, battery-aware listening, wake-phrase parsing |
| `FeedbackPolicy.kt`, `FeedbackStore.kt`, `AppSettings.kt` | Local thumbs feedback learning and typed feature settings |

---

## Tests

```bash
gradle testDebugUnitTest
```

308 unit tests cover the pure safety/planning logic (`AdvancedFeatureEngineTest`, `ResearchRepositoryTest`),
the calculator, the shared persona prompt, provider model validation and request/response handling
(`AiClientTest` uses a real `org.json` implementation on the JVM), plus the new engines:
`AnalysisEngineTest`, `EngineeringAssistantTest`, `ScenarioSimulatorTest`, `ConversationManagerTest`,
`PersonalityTest`, `FeedbackPolicyTest`, `InputParsingTest`, `LanguagePolicyTest`, `EmotionEngineTest`,
`VoicePickerTest`, `BatteryGuardTest`, `WakePhraseTest`, `DashboardWidgetsTest` and
`DashboardVoiceTest`, `SettingsCatalogTest`, `SettingsBackupTest`, `AppLockPolicyTest`, `VoiceAuthPolicyTest`, `AppControlPolicyTest`, `AiTaskPolicyTest`,
`AiModelPolicyTest`, `AiPricingTest`, `AiUsageTest`, `AiUsageParserTest`, `AiRouterTest`,
`GmailPolicyTest` and `GmailParserTest`.

Not covered by automated tests: anything that needs a device — speech recognition, TTS, notifications,
reboot recovery, accessibility behaviour, and real provider calls.

---

## Known limitations

- Speech recognition quality depends on the device's recognition service; continuous listening costs battery.
- There is no dedicated low-power wake-word model and no on-device LLM; without cloud consent Jarvis
  answers only the built-in offline commands.
- Free/hosted providers rate-limit and retire models; override the model ID or switch provider.
- Smart-home, vehicle and PC-companion integrations are **not** implemented; there is no fake support.
- Predictions are straight-line extrapolations over the numbers you type, and the text analysis is
  keyword/sentiment counting — not a trained model. Both screens say so on-screen.
- The "3D" look is Canvas rendering with depth shading, not a 3D engine.
- Release signing is not configured and R8 is off, so the project currently ships debug builds.
- No instrumented/device test results are recorded in this repository yet.

## Privacy

No telemetry, no analytics and no bundled API keys. The only network calls are the AI provider you
configure, Wikipedia/Crossref for Deep Research, and pages you explicitly open. See
[FEATURES_ROADMAP.md](FEATURES_ROADMAP.md) for per-feature status and
[ADVANCED_FEATURES_SPEC.md](ADVANCED_FEATURES_SPEC.md) for the safety acceptance criteria.


## Architecture and development

The repository is being migrated incrementally from its original single Android application module
to a layered, testable architecture. The first foundation change introduces:

- `:core:common`: Android-independent result and safe error contracts.
- Hilt application component and a central injectable coroutine-dispatcher contract.
- Jetpack Compose Material 3, a shared Jarvis theme and reusable panel surface.
- CI execution for both Android unit tests and the independent core module tests.

Existing screens and services are intentionally kept working during this foundation phase. They are
not yet fully migrated to Compose or feature modules. New feature work should put business rules in
domain code, persistence and network access behind repositories, and Android framework integration
inside platform adapters.

### Build in GitHub Actions

Every push and pull request targeting `main` runs unit tests, assembles the debug APK and uploads
the APK plus test reports as workflow artifacts. No local PC or Android Studio is required for CI.
The debug APK can be downloaded from the successful workflow run's **Artifacts** section and installed
on an Android phone after enabling installation for the browser or file manager used to open it.

A green CI run verifies compilation, automated tests and APK assembly only. It does not verify
microphone, accessibility, overlay, notification, battery or OEM-specific behaviour on a physical phone.
