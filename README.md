# Jarvis — a personal AI assistant for Android

Jarvis is an Android (Kotlin) voice assistant that runs **local-first**: phone commands, memory,
documents and the activity log stay on the device, and cloud AI is used only after you explicitly
enable it and add your own provider key.

The app is built as a single debug-installable APK (see [Build](#build)).

> Status: functional prototype. Everything below exists in code, and CI builds a debug APK and runs the
> unit tests (run 50488256697). Device behaviour — voice, notifications, accessibility, reboot recovery,
> live provider calls — still needs testing on a real phone. The roadmap documents the honest state of
> each feature.

---

## What it does

### Voice
- Push-to-talk via Android `SpeechRecognizer`, with Hindi / English selection.
- Optional **background listening** foreground service: say “Jarvis …” followed by a command.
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

---

## Tests

```bash
gradle testDebugUnitTest
```

Covers the pure safety/planning logic (`AdvancedFeatureEngineTest`, `ResearchRepositoryTest`), the
calculator, the shared persona prompt, provider model validation, and provider request/response
handling (`AiClientTest` uses a real `org.json` implementation on the JVM).

Not covered by automated tests: anything that needs a device — speech recognition, TTS, notifications,
reboot recovery, accessibility behaviour, and real provider calls.

---

## Known limitations

- Speech recognition quality depends on the device's recognition service; continuous listening costs battery.
- There is no dedicated low-power wake-word model and no on-device LLM; without cloud consent Jarvis
  answers only the built-in offline commands.
- Free/hosted providers rate-limit and retire models; override the model ID or switch provider.
- Smart-home, vehicle and PC-companion integrations are **not** implemented; there is no fake support.
- Release signing is not configured and R8 is off, so the project currently ships debug builds.
- No instrumented/device test results are recorded in this repository yet.

## Privacy

No telemetry, no analytics and no bundled API keys. The only network calls are the AI provider you
configure, Wikipedia/Crossref for Deep Research, and pages you explicitly open. See
[FEATURES_ROADMAP.md](FEATURES_ROADMAP.md) for per-feature status and
[ADVANCED_FEATURES_SPEC.md](ADVANCED_FEATURES_SPEC.md) for the safety acceptance criteria.
