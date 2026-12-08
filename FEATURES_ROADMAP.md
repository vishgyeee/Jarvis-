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

## Current repository baseline (reviewed)
The existing Android project has a basic activity, a command engine, an accessibility service, a foreground speech service, provider API calls, and a GitHub Actions debug-APK workflow. Several roadmap items are not implemented yet. Do not describe them as completed until code and device tests verify them.
