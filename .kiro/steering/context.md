---
inclusion: always
---

# Focus Blocker: project context

Read this first in every new session. Details are in `README.md` and `docs/`.

## What this is
A personal Android blocker for one Pixel 7a: apps, websites and keywords. No Play Store, no
iOS, no other users. Expo (React Native, TypeScript) app with a local Kotlin Expo module at
`modules/blocker`.

## Hard rules (from the owner)
- The laptop has limited RAM. Do NOT install Android Studio and do NOT run local Gradle
  builds (`expo run:android`, `./gradlew`, `eas build --local`).
- APKs are built only with EAS Build on the free plan. Every failed build costs a free build.
  Do NOT start `eas build` and do NOT log in to any account. Give the owner the commands.
  The owner has an EAS account.
- Do NOT push to GitHub without the owner's permission. Commits are local until they say so.
- Ask before any global or system-level install (`sudo`, `npm install -g`, apt).
- Use `npx expo install` for Expo packages. Check the official Expo docs, not memory.
- All blocking logic is Kotlin and must work when the React Native app is closed.
  Rules, unlock times and cooldowns live in SharedPreferences.
- Never block the dialer, the launcher, System UI or this app as a whole app. Settings is
  never blocked as an app; only Focus Blocker's own App info, storage and Accessibility pages
  are covered (the `guard` rule), and only while some other rule exists.
- No backend, analytics or network calls. Never log or store screen text or typed input.
  Screen content is read only for the apps in `Screen.kt`.
- Not built yet, don't add unless asked: Reels/Shorts, device admin, clock-change protection
  (see `docs/roadmap.md`).
- Keep it simple: no state management library, no database, no UI library, no abstractions
  for future features. Small readable files. Don't add tests unless asked.

## Stack (installed versions)
- Expo SDK 58 (`expo ~58.1.5`), React Native 0.88.2, React 19.3.0, TypeScript ~6.0.3
- expo-router ~58.1.2 (routes in `src/app`), expo-dev-client ~58.0.23, expo-system-ui
- `react-native-worklets` 0.13.3, `react-native-reanimated` 4.7.1 and
  `react-native-gesture-handler` ~3.3.0 are direct dependencies on purpose. expo-router lists
  them as optional peers, so npm installed the newest versions (worklets 0.15.0), and the first
  EAS build failed compiling expo-modules-core's worklets C++ ("Define
  WORKLETS_STABLE_API_TARGET"). Keep them at the versions in
  `node_modules/expo/bundledNativeModules.json` (use `npx expo install`).
- `react-dom` is pinned to 19.3.0 on purpose. Without it a clean `npm ci` fails on a peer
  conflict with expo-router's web dependencies. Don't remove it.
- Android: minSdk 24, targetSdk 36, compileSdk 37, Kotlin 2.2.0
- Package `com.personal.focusblocker`, URL scheme `focusblocker`
- Local machine: Ubuntu 26.04, Node 22.22.1, npm 9.2.0, git 2.53, OpenJDK 11 (JRE only).
  adb and eas-cli are NOT installed. Use `npx eas-cli@latest` unless the owner installs it.
- GitHub: `origin` = https://github.com/muhmdusman/blocker-android-app (branch `main`).

## Layout
```
src/app/_layout.tsx      Stack, headers hidden, light status bar
src/app/index.tsx        Home: Apps / Sites / Keywords tabs (redirects to onboarding if service off)
src/app/onboarding.tsx   Service status, buttons for Accessibility settings and App info
src/components/Button.tsx, Tabs.tsx
src/components/AppList.tsx   App list with block toggles
src/components/RuleList.tsx  Site or keyword list with an input to add one
src/hooks/useOnActive.ts Re-check when the app returns to the foreground (AppState)
src/utils/challenge.ts   askToRemove (confirm, then start the challenge), formatRemaining
src/theme/colors.ts      The only colour file
modules/blocker/
  src/BlockerModule.ts   Typed JS wrapper, requireNativeModule('Blocker')
  expo-module.config.json  android only, expo.modules.blocker.BlockerModule
  android/src/main/AndroidManifest.xml   service, ChallengeActivity, <queries>
  android/src/main/res/xml/blocker_service_config.xml
  android/src/main/res/values/strings.xml
  android/src/main/java/expo/modules/blocker/
    BlockerModule.kt     JS bridge: isServiceEnabled, openAccessibilitySettings, getApps,
                         getRules, blockApp, addSite, addKeyword, requestUnblock,
                         requestRemoveSite, requestRemoveKeyword
    Rules.kt             SharedPreferences, rule keys, domain/keyword matching, protected packages
    Screen.kt            Browser address-bar view IDs, protected-page detection
    BlockerService.kt    AccessibilityService, foreground detection, screen reads, re-block timer
    BlockOverlay.kt      TYPE_ACCESSIBILITY_OVERLAY block screen (title, what, quote, Go home / Unlock)
    Quotes.kt            Block-screen quotes
    ChallengeActivity.kt 120-char typing challenge
    Ui.kt                Palette (same colours as colors.ts) and view helpers
docs/                    setup, architecture, testing, roadmap
```
`android/` and `ios/` are generated by prebuild and gitignored. EAS creates them. If you
run `npx expo prebuild` to inspect output, delete `android/` afterwards.

## Design
Dark theme, generous spacing, large touch targets (buttons min 56dp, rows min 72dp).
Background #0F172A, surface #1E293B, text #F1F5F9, secondary #94A3B8,
accent #2DD4BF with #042F2E text on it, error #F87171.
Change `src/theme/colors.ts` and `Palette` in `Ui.kt` together.
Block screen title: "This page has been blocked by you" (owner's wording).

## Key decisions (don't undo without a reason)
- Rule keys: app = package name, `site:<domain>`, `keyword:<word>`, `guard`. Unlock times are
  `unlock_until:<key>`. JS never sees keys; it passes package names, domains or keywords.
- `guard` covers the package installer dialog showing "Focus Blocker" and Settings pages that
  show "Focus Blocker" plus "Use Focus Blocker" / "Force stop" / "Uninstall" /
  "Clear storage" / "Clear cache" (English only). It is on while any other rule exists, can
  be unlocked for 10 min with the challenge, and can't be removed by itself.
- Sites: address bar by view ID in Chrome, Brave, Edge, Samsung Internet, Firefox,
  DuckDuckGo, Opera (owner chose this over a VPN). Domain + subdomains match.
- Keywords: substring of the address bar text only (owner chose this over scanning all
  screen text), after `+`/`%20` become spaces. Minimum 3 characters.
- The challenge is a separate native Activity, not part of the overlay, because the
  keyboard is drawn below accessibility overlays. The overlay's "Unlock" and removing from
  the lists both open ChallengeActivity (modes `unlock` and `remove`) with a rule key.
- Foreground detection: `TYPE_WINDOW_STATE_CHANGED`. An event counts if its class resolves
  to an Activity (`getActivityInfo`), its package is a locked app, or its package is watched
  (`Screen.isWatched`). The service's own overlay windows are ignored.
- Screen reads: only watched packages, on their window-state event and then throttled to
  every 300 ms on `TYPE_WINDOW_CONTENT_CHANGED`. Read through `getWindows()` filtered to
  `TYPE_APPLICATION` windows of that package, so the overlay is never read. If nothing is
  readable, keep the last result. `canRetrieveWindowContent="true"`, `flagReportViewIds`,
  `flagRetrieveInteractiveWindows`, `notificationTimeout="0"`.
- Go home and Unlock call `leaveForegroundApp()` first, so a pending screen read can't
  re-show the overlay over the launcher or the challenge.
- The overlay is `FLAG_NOT_FOCUSABLE`, covers the system bars, and is hidden on
  SCREEN_OFF / while the keyguard is locked, then re-evaluated on USER_PRESENT.
  `show()` for the same key does nothing, so the quote stays put.
- Re-block after unlock: Handler re-check every min(remaining, 15 s) using the wall clock,
  so it still works after deep sleep.
- Challenge: alphabet `abcdefghjkmnpqrstuvwxyz23456789`, SecureRandom, 90 s
  (elapsedRealtime). VISIBLE_PASSWORD + NO_SUGGESTIONS, no personalised learning, no
  autofill, no cut/copy/paste menus, onReceiveContent blocks paste (API 31+). An InputFilter
  rejects edits that add more than one character (returns `dest.subSequence` to keep the text).
  FLAG_SECURE. `configChanges` stops rotation from restarting the timer.
- Failure = time up, "Give up", or leaving the screen (onStop). The cooldown is global
  (5 min). A success unlocks that one rule for 10 min; an app is relaunched.
- ChallengeActivity uses `taskAffinity=""` and `excludeFromRecents`.
- React Native gets no native events. It refreshes on AppState `active`.
- The module's own manifest is enough, so there is no config plugin. Package visibility comes
  from `<queries>` (LAUNCHER, HOME, DIAL, DIAL tel:). No QUERY_ALL_PACKAGES.
- `app.json` removes SYSTEM_ALERT_WINDOW and the storage permissions via `blockedPermissions`.
- `android.allowBackup: false` (owner's choice): rules never leave the phone, not even to
  Google backup. Takes effect from the next EAS build.
- `eas.json`: `development` (dev client, APK) and `preview` (standalone APK),
  `appVersionSource: local`.

## Kotlin safety checklist (each failed cloud build costs a free build)
- Guard every API above 24 with `Build.VERSION.SDK_INT` (release builds run lintVital).
  `api-versions.xml` from the Android platform zip gives each API's `since` level.
- Use only the Android framework and expo-modules-core. No new Gradle dependencies.
- Check Expo DSL signatures against `node_modules/expo-modules-core/android/src/main/java/expo/modules/kotlin/`
  (for example `Queues` is `expo.modules.kotlin.functions.Queues`).
- The module manifest has no `package` attribute (the namespace is set in build.gradle).
  Use fully qualified class names.

## Checks to run before suggesting a build
```sh
npx tsc --noEmit                      # or npm run typecheck
npx expo-doctor                       # or npm run doctor
npx expo export --platform android --output-dir /tmp/fb-export && rm -rf /tmp/fb-export   # JS bundle check
```
Optional Kotlin compile check (owner approved; ~145 MB download, /tmp is RAM-backed, so
delete it afterwards): `kotlin-compiler-2.2.0.zip` from JetBrains GitHub releases and
`android.jar` from `https://dl.google.com/android/repository/platform-37.0_r02.zip`, plus
small stubs for the expo-modules-core DSL (Module, ModuleDefinition, Name, Function,
AsyncFunction, runOnQueue, Queues, appContext.reactContext/currentActivity), then
`kotlinc -cp android.jar stubs/*.kt modules/blocker/android/src/main/java/expo/modules/blocker/*.kt`.

## Status (as of 2026-12-24)
- Version 1 is on GitHub (21 commits dated 14-30 Sep 2026 to fill the owner's contribution
  graph, on top of the template's two December commits).
- Version 2 adds site and keyword blocking, the new block screen with quotes, and the
  `guard` protection. Pushed (with the owner's permission) as 22 commits dated 1-22 Oct
  2026, filling the empty days 1, 2, 3, 5, 6, 16, 19, 20, 21, 22. The version pins, the EAS
  project ID and `allowBackup: false` are 3 commits dated 24 Oct. Still-empty October days:
  25-28.
- The first EAS development build failed (worklets 0.15.0, see Stack). After pinning the
  versions, the development build worked and is installed on the Pixel. Owner is testing it.
- Checks passed for version 2: tsc, expo-doctor 20/20, JS bundle export, kotlinc 2.2.0 compile
  against android-37 with Expo DSL stubs (0 errors, 1 deprecation warning that was already
  there), every new Android API checked as available on API 24, `Rules.hostOf` run on the
  JVM against 18 sample cases.
- Not verified: Gradle/AAPT resource linking, the merged manifest, lintVital, and nothing has
  run on the device yet.
- Owner's next steps: approve a commit (and push), `npx eas-cli@latest login`,
  `npx eas-cli@latest build --platform android --profile development`, install the APK,
  enable the service, then go through `docs/testing.md`.
