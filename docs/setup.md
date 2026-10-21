# Setup

Everything builds in the cloud with EAS Build. You don't need Android Studio or a local
Gradle build.

## 1. Requirements

| Tool | Needed for | Install |
| --- | --- | --- |
| Node.js 22.13+ | everything | already installed (22.22.1) |
| npm | dependencies | already installed |
| git | EAS uploads the project from git | already installed |
| eas-cli | starting cloud builds | `npx eas-cli@latest ...` (no install), or `sudo npm install -g eas-cli` |
| adb | optional: install the APK over USB, debugging | `sudo apt install adb` |
| Expo account | EAS Build | free at <https://expo.dev/signup> |

The commands below use `npx eas-cli@latest`. If you install eas-cli globally, replace that
with `eas`.

## 2. Install dependencies

```sh
npm install
npm run typecheck
npm run doctor
```

## 3. Build the APK

Each build uses one of your free EAS builds, so commit first and only build when the checks
pass.

```sh
git add -A && git commit -m "Focus Blocker v1"
npx eas-cli@latest login
npx eas-cli@latest build --platform android --profile development
```

On the first build EAS asks two questions:

1. Create an EAS project for `@you/focus-blocker`? Answer yes. This adds
   `extra.eas.projectId` to `app.json`. Commit that change.
2. Generate a new Android keystore? Answer yes. EAS stores it for you.

There are two profiles in `eas.json`:

| Profile | What you get | When to use it |
| --- | --- | --- |
| `development` | Debug APK with the dev client. The screens load from `npx expo start` on your laptop. | While you change the TypeScript screens. Blocking still works without the laptop. |
| `preview` | Release APK with the JavaScript built in. Works on its own. | Daily use. |

Rebuild only when native code changes: anything in `modules/blocker/android`, `app.json`,
or a new package with native code. TypeScript changes in `src/` don't need a rebuild with the
development build.

## 4. Install the APK on the Pixel

Either:

- Open the build URL that EAS prints on the phone, download the APK and install it. Android
  asks you to allow installs from your browser once.
- Or over USB: enable Developer options and USB debugging on the phone, then
  `adb install -r path/to/focus-blocker.apk`.

With the development build, start the JavaScript server on the laptop:

```sh
npx expo start
```

Open Focus Blocker on the phone and pick the server. The phone and laptop must be on the same
Wi-Fi. Over USB you can use `adb reverse tcp:8081 tcp:8081` instead.

## 5. Enable the accessibility service

1. Open Focus Blocker. The setup screen shows whether the service is on.
2. Tap **Open Accessibility settings**, then **Downloaded apps** > **Focus Blocker**, and turn
   on **Use Focus Blocker**.
3. If the switch is greyed out ("Restricted setting"): Android 13+ restricts accessibility for
   apps installed outside a store. Go to **Settings > Apps > Focus Blocker**, tap the **⋮**
   menu, choose **Allow restricted settings**, confirm, then turn the service on again. The ⋮
   menu item only appears after you have tried to turn the service on once.
4. Return to Focus Blocker. The setup screen shows "The service is on". Tap **Continue**.

If Android stops the service (for example after a crash or a force stop), turn it on again in
the same place.

## 6. Installing an update while blocks are set

While anything is blocked, the package installer's dialog for Focus Blocker is covered by the
block screen, the same as the uninstall dialog. To install a new APK on the phone, tap
**Unlock** on the block screen and pass the challenge. That opens Focus Blocker's protected
pages for 10 minutes. `adb install -r` from the laptop is not affected.
