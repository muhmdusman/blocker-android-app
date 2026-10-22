# Focus Blocker

A personal Android blocker for a Pixel 7a. Pick apps, sites and keywords to block. Opening one
shows a full-screen block screen with a quote. Unlocking it for 10 minutes, or removing it
from the block list, means typing 120 random characters in 90 seconds. A failed attempt
starts a 5-minute cooldown. While anything is blocked, Focus Blocker's uninstall dialog,
App info page and Accessibility switch are blocked too.

- Expo SDK 58 (React Native 0.88, TypeScript, Expo Router, dev client)
- Blocking is done by a Kotlin accessibility service in a local Expo module
  (`modules/blocker`). It works when the app is closed.
- Rules are stored on the phone in SharedPreferences. No backend, analytics or network calls.
- Android only. Not for the Play Store.

## Quick start

```sh
npm install
npm run typecheck && npm run doctor
npx eas-cli@latest build --platform android --profile development
```

Then install the APK and turn on the service. See [docs/setup.md](docs/setup.md).

## Docs

- [Setup](docs/setup.md): install, build, install the APK, enable the service
- [Architecture](docs/architecture.md): folders and how React Native talks to Kotlin
- [Testing](docs/testing.md): manual checklist and adb commands
- [Roadmap](docs/roadmap.md): Reels/Shorts, more tamper protection
# blocker-android-app
