# Changelog

Notable project changes are recorded here. Entries distinguish code changes from device verification.

## Unreleased — Architecture foundation

- Added the Android-independent `:core:common` module with typed operation results and safe error metadata.
- Added Hilt application initialization and a central coroutine-dispatcher dependency.
- Enabled Jetpack Compose Material 3 and introduced the shared Jarvis Compose theme and panel surface.
- Extended CI to execute and upload reports for the new core module tests as well as Android unit tests.
- Existing Android screens remain on the legacy View toolkit until each screen is migrated and verified.
- Physical-device verification remains pending.
