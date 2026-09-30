# Architecture

## Folders

```
app.json                  Expo config: name, package, scheme, dark UI, blocked permissions
eas.json                  EAS Build profiles (development and preview, both APK)
src/
  app/                    Expo Router screens
    _layout.tsx           Stack without headers, light status bar
    index.tsx             Home: app list with block toggles
    onboarding.tsx        Service status and the button to Accessibility settings
  components/Button.tsx   The only shared component
  hooks/useOnActive.ts    Re-run a check when the app returns to the foreground
  theme/colors.ts         The only colour file
modules/blocker/          Local Expo module (Android only)
  index.ts                JS entry
  src/BlockerModule.ts    Typed wrapper around the native module
  expo-module.config.json Registers BlockerModule with autolinking
  android/src/main/
    AndroidManifest.xml   Service, challenge activity, package-visibility queries
    res/xml/blocker_service_config.xml   Accessibility service settings
    res/values/strings.xml               Service name and description
    java/expo/modules/blocker/
      BlockerModule.kt    Functions React Native calls
      Rules.kt            SharedPreferences: block list, unlock times, cooldown, protected apps
      BlockerService.kt   Accessibility service: detects the foreground app, shows the overlay
      BlockOverlay.kt     Full-screen block screen (Go home / Unlock)
      ChallengeActivity.kt  The 120-character typing challenge
      Ui.kt               Colours (same as colors.ts) and small view helpers
docs/                     These documents
```

The `android/` folder is not in git. EAS generates it with `expo prebuild` on every build,
and Gradle merges the module's `AndroidManifest.xml` into the app. No config plugin is needed.

## Where the logic lives

All blocking logic is Kotlin and doesn't depend on React Native. Once the service is on,
blocking works with the app closed, and in a development build it works without the laptop.

```
React Native screens ──calls──▶ BlockerModule ──reads/writes──▶ Rules (SharedPreferences)
                                     │                               ▲
                                     └─opens──▶ ChallengeActivity ───┤
                                                                      │
Android ──window events──▶ BlockerService ──reads─────────────────────┘
                               │
                               └─shows──▶ BlockOverlay ──Unlock──▶ ChallengeActivity
```

### React Native → Kotlin

`modules/blocker/src/BlockerModule.ts` calls `requireNativeModule('Blocker')`. The native
side is `BlockerModule.kt`:

| JS call | Kotlin does |
| --- | --- |
| `isServiceEnabled()` | Reads `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES` |
| `openAccessibilitySettings()` | Starts `Settings.ACTION_ACCESSIBILITY_SETTINGS` |
| `getApps()` | Lists launcher activities, drops protected apps, adds `blocked` |
| `blockApp(pkg)` | Adds the package to the block list (refuses protected apps) |
| `requestUnblock(pkg)` | Returns the cooldown if one is running, otherwise opens `ChallengeActivity` in "remove" mode |

### Kotlin → React Native

There are no events. When the challenge screen or Settings closes, the React Native activity
resumes, `AppState` becomes `active`, and `useOnActive` reloads the status and the list.

## How blocking works

1. `BlockerService` receives only `TYPE_WINDOW_STATE_CHANGED` events. It can't read window
   content (`canRetrieveWindowContent="false"`) and logs nothing.
2. An event counts as an app switch when its class name is a real activity of that package,
   or when the package is a locked app. Keyboard, dialogs, notification shade and the
   service's own overlay are ignored.
3. If the foreground app is locked, `BlockOverlay` adds a `TYPE_ACCESSIBILITY_OVERLAY` window
   that covers the whole screen and takes all touches. Accessibility overlays don't need the
   "display over other apps" permission.
4. **Go home** hides the overlay and runs the Home global action.
5. **Unlock** opens `ChallengeActivity`. The challenge is a normal activity because the
   keyboard is drawn below accessibility overlays, so typing into the overlay itself would not
   work.
6. On success the app is unlocked for 10 minutes and reopened. The service re-checks at least
   every 15 seconds while an unlocked app is open, so the block returns on time even if it is
   still open, including after the phone slept.
7. The overlay is hidden when the screen turns off and while the lock screen shows, and comes
   back after you unlock the phone.

## Rules (SharedPreferences `focus_blocker_rules`)

| Key | Value |
| --- | --- |
| `blocked_packages` | String set of blocked package names |
| `unlock_until:<package>` | Wall-clock time (ms) until which that app is unlocked |
| `cooldown_until` | Wall-clock time (ms) until which no challenge can start |

The cooldown is global: one failed challenge blocks all challenges for 5 minutes.

Protected apps are never shown in the list and never blocked: this app, `com.android.settings`,
`com.android.systemui`, every app that handles the Home intent (launchers) and every app
that handles the Dial intent, plus the default dialer.

## The challenge

- 120 random characters from `abcdefghjkmnpqrstuvwxyz23456789` (no `0 o 1 l i`), from
  `SecureRandom`.
- 90 seconds, measured with `SystemClock.elapsedRealtime()`.
- The field uses `VISIBLE_PASSWORD` and `NO_SUGGESTIONS` (no autocorrect, suggestions or swipe
  typing), asks the keyboard not to learn, opts out of autofill and hides the cut/copy/paste
  menus.
- An `InputFilter` rejects any edit that adds more than one character at once (paste from the
  keyboard clipboard, voice typing, swipe).
- `FLAG_SECURE` keeps the code out of screenshots and the recents preview.
- Failure means: time runs out, **Give up**, or leaving the screen (Back, Home, Recents,
  screen off). Without the last rule you could back out before the timer ends and skip the
  cooldown.
- Rotation doesn't restart the timer (`configChanges` in the manifest).

## Colours

`src/theme/colors.ts` and `Palette` in `Ui.kt` hold the same seven values. Change both
together.
