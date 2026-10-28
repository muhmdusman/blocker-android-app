# Architecture
## Folders
```
app.json                  Expo config: name, package, scheme, dark UI, blocked permissions
eas.json                  EAS Build profiles (development and preview, both APK)
src/
  app/                    Expo Router screens
    _layout.tsx           Stack without headers, light status bar
    onboarding.tsx        Service status and the button to Accessibility settings
    (tabs)/_layout.tsx    Bottom tabs; redirects to onboarding while the service is off
    (tabs)/index.tsx      Blocking: status, counts, adult filter + Private DNS, protection
    (tabs)/blocklist.tsx  Apps / Sites / Keywords lists
    (tabs)/settings.tsx   Service, privacy, version
  components/
    Button.tsx            Large button
    Card.tsx              Section, Card, Pill, StatusDot and shared text styles
    Tabs.tsx              The Apps / Sites / Keywords switcher
    AppList.tsx           App list with block toggles
    RuleList.tsx          Site or keyword list with an input to add one
  hooks/useOnActive.ts    Re-run a check when the app returns to the foreground
  utils/challenge.ts      "Unblock X?" confirmation and m:ss formatting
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
      Rules.kt            SharedPreferences: block lists, unlock times, cooldown, protected apps
      Screen.kt           What is read from the screen: browser address bars, protected pages
      AdultContent.kt     Built-in adult site and keyword list, Cloudflare for Families hostname
      BlockerService.kt   Accessibility service: detects what is in front, shows the overlay
      BlockOverlay.kt     Full-screen block screen (quote, Close / Unlock)
      Quotes.kt           Quotes for the block screen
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
                               │    └─reads address bar / page──▶ Screen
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
| `getRules()` | Returns `{ sites, keywords }`, sorted |
| `blockApp(pkg)` | Adds the package to the block list (refuses protected apps) |
| `addSite(input)` | Stores the domain of the input (`https://www.YouTube.com/x` → `youtube.com`), or returns null |
| `addKeyword(input)` | Stores the keyword in lowercase (3 to 100 characters), or returns null |
| `requestUnblock(pkg)`, `requestRemoveSite(domain)`, `requestRemoveKeyword(word)` | Return the cooldown if one is running, otherwise open `ChallengeActivity` in "remove" mode |
### Kotlin → React Native
There are no events. When the challenge screen or Settings closes, the React Native activity
resumes, `AppState` becomes `active`, and `useOnActive` reloads the status and the lists.
## Rule keys
Every rule has one key, used for its unlock time and passed to the challenge:
| Rule | Key |
| --- | --- |
| App | its package name, for example `com.instagram.android` |
| Site | `site:` + domain, for example `site:youtube.com` |
| Keyword | `keyword:` + keyword, for example `keyword:shorts` |
| Adult filter | `adult` |
| Protection | `guard`. It is on while any other rule exists and can't be removed by itself. |
## How blocking works
1. `BlockerService` receives `TYPE_WINDOW_STATE_CHANGED` and `TYPE_WINDOW_CONTENT_CHANGED`
   events. It logs nothing.
2. An event counts as an app switch when its class name is a real activity of that package,
   when the package is a locked app, or when the package is one of the apps in `Screen.kt`
   (browsers, Settings, package installer). Keyboard, notification shade and the service's
   own overlay are ignored.
   Resuming an app from Recents may send no activity event for it (the launcher and System UI
   are protected, so the service would still think the launcher is in front). The service
   therefore also listens to `TYPE_WINDOWS_CHANGED` and to window events it ignores. After
   250 ms without new events it reads the active `TYPE_APPLICATION` window from
   `getWindows()`. If that app differs from the one it knows, it becomes the foreground app,
   the screen is read again (browsers) and the rules are checked. Nothing happens when the
   app is the same, so showing the block screen can't start a loop. An app left through Go
   home or Unlock is ignored until another app is seen.
3. For a blocked app, nothing on screen is read. The package name is enough.
4. Resuming an app from Recents can send no activity event. `TYPE_WINDOWS_CHANGED` and other
   window events schedule a resync 250 ms later that reads the active application window and
   re-evaluates if the app changed. Close/Unlock remember the app they left (`leftPackage`) so
   its closing window can't bring the block screen back.
5. For the apps in `Screen.kt`, the service reads the screen right away and then at most every
   300 ms while the content changes. It reads only the app's own windows
   (`getWindows()`, `TYPE_APPLICATION`), never the block screen on top.
   - **Browsers**: the address bar, found by view ID (Chrome, Brave, Edge, Samsung Internet,
     Firefox, DuckDuckGo, Opera). A site matches the domain and its subdomains. A keyword
     matches anywhere in the address after `+` and `%20` are turned into spaces, so a web
     search for the word matches too.
   - **Package installer**: a dialog that shows "Focus Blocker" (uninstall or update).
   - **Settings**: a page that shows "Focus Blocker" and one of "Use Focus Blocker",
     "Force stop", "Uninstall", "Clear storage" or "Clear cache". That is the app's App info,
     storage and Accessibility pages. Pages that only list the app stay open. The match uses
     English text.
   When the screen can't be read (for example a full-screen video hides the address bar), the
   last result is kept.
6. If a matching rule is locked, `BlockOverlay` adds a `TYPE_ACCESSIBILITY_OVERLAY` window
   that covers the whole screen and takes all touches. It shows "This page has been blocked by
   you", what was blocked and a random quote. Accessibility overlays don't need the "display
   over other apps" permission.
7. **Close** (goes home) hides the overlay and runs the Home global action.
8. **Unlock** opens `ChallengeActivity` for that rule. The challenge is a normal activity
   because the keyboard is drawn below accessibility overlays, so typing into the overlay
   itself would not work. Both buttons first make the service forget the current app, so a
   screen read that arrives before the next window event can't show the overlay again.
9. On success the rule is unlocked for 10 minutes. An app is reopened. For a site, keyword or
   Settings page, closing the challenge returns to it. The service re-checks at least every
   15 seconds while an unlocked rule matches, so the block returns on time, including after
   the phone slept.
10. The overlay is hidden when the screen turns off and while the lock screen shows, and comes
   back after you unlock the phone.
## Adult content filter
- Turning it on is instant; turning it off needs the challenge (key `adult`).
- In browsers it matches the built-in list in `AdultContent.kt`: major adult domains and
  their subdomains, the `.xxx .porn .adult .sex .sexy` TLDs, and explicit words in the address
  (chosen to avoid words like Sussex or analysis).
- For every other app, the user sets Private DNS to `family.cloudflare-dns.com` once, following
  the steps on the Blocking tab. The app checks it with
  `ConnectivityManager.getLinkProperties(activeNetwork).privateDnsServerName` (API 28+,
  `ACCESS_NETWORK_STATE`, no network call).
- Once Private DNS is that hostname, the block screen covers the Settings pages that can change
  it: the Private DNS dialog ("Private DNS provider hostname") and the network settings reset
  ("Reset settings" with "network settings"). English text only. The dialog stays open while
  Private DNS is not set yet, so it can be set up.
- While it is on, `guard` stays on too.
## Rules (SharedPreferences `focus_blocker_rules`)
| Key | Value |
| --- | --- |
| `blocked_packages` | String set of blocked package names |
| `blocked_sites` | String set of blocked domains |
| `blocked_keywords` | String set of blocked keywords (lowercase) |
| `adult_filter` | Boolean, adult filter on |
| `unlock_until:<rule key>` | Wall-clock time (ms) until which that rule is unlocked |
| `cooldown_until` | Wall-clock time (ms) until which no challenge can start |
The cooldown is global: one failed challenge blocks all challenges for 5 minutes.
Protected apps are never shown in the list and never blocked as a whole app: this app,
`com.android.settings`, `com.android.systemui`, every app that handles the Home intent
(launchers) and every app that handles the Dial intent, plus the default dialer. Only
Focus Blocker's own Settings pages are covered, by the `guard` rule.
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
- It only starts for a rule that exists. The `guard` rule can be unlocked but not removed.
## Colours
`src/theme/colors.ts` and `Palette` in `Ui.kt` hold the same seven values. Change both
together.
