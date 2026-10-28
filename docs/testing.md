# Testing

There are no automated tests. Test by hand on the Pixel 7a with this checklist.

## Manual checklist

### Setup screen
- [ ] First launch with the service off shows the setup screen and "The service is off".
- [ ] **Open Accessibility settings** opens Android's Accessibility page.
- [ ] After turning the service on and returning, the screen shows "The service is on"
      without restarting the app.
- [ ] **Continue** opens the app list.
- [ ] Turning the service off and returning to the app shows the setup screen again.

### App list
- [ ] The list shows launchable apps sorted by name.
- [ ] Settings, Phone, the launcher and Focus Blocker are not in the list.
- [ ] Tapping an unblocked app blocks it straight away. The count in the header updates.
- [ ] Tapping a blocked app asks for confirmation, then opens the challenge.
- [ ] Succeeding removes the app from the block list. The list shows it as unblocked when you
      return.
- [ ] Failing keeps it blocked. Trying again within 5 minutes shows the remaining cooldown.

### Sites and keywords tabs
- [ ] The Sites tab accepts `youtube.com`, `https://www.YouTube.com/watch?v=1` (stored as
      `youtube.com`) and rejects `youtube` and `how to cook`.
- [ ] The Keywords tab rejects words shorter than 3 characters and stores the rest in lowercase.
- [ ] Adding is instant and the header counts update.
- [ ] Tapping a site or keyword asks for confirmation, then opens the challenge. Succeeding
      removes it; failing keeps it and starts the cooldown.
### Block screen
- [ ] It says "This page has been blocked by you", what is blocked (app name, site or keyword)
      and a quote. The quote doesn't change while the screen stays up.
- [ ] Opening a blocked app from the launcher shows the full-screen block screen at once.
- [ ] Opening it from Recents, a notification or a link also shows the block screen.
- [ ] Recents bypass: open a blocked app (block screen shows), press Home, open Recents and
      tap the app's card. The block screen is back within about half a second. Repeat after
      Unlock (wait for the block to return) and after switching A > B > A in Recents.
- [ ] Cold launch, Home then reopening from the launcher icon, and switching between a blocked
      and an unblocked app from Recents all behave the same way. The unblocked app is never
      covered and the launcher, Recents screen and notification shade are never covered.
- [ ] Nothing behind the block screen reacts to taps.
- [ ] **Close** returns to the launcher and the block screen disappears.
- [ ] The block screen shows "Blocking is active", the blocked name (with the app icon for apps), and **Why Blocked?** expands and collapses its text.
- [ ] The home gesture works while the block screen is visible.
- [ ] Pulling down the notification shade and closing it doesn't uncover the app.
- [ ] Turning the screen off and on shows the lock screen normally, not the block screen.
      After unlocking the phone, the block screen is back.
- [ ] During a cooldown the button shows "Unlock in m:ss" and counts down, and it is disabled.
- [ ] Unblocked apps, the dialer and Settings (apart from Focus Blocker's own pages) are
      never covered.
- [ ] It all keeps working after swiping Focus Blocker away from Recents.

### Sites and keywords in browsers
Test in Chrome first, then in any other browser you use.
- [ ] With `youtube.com` blocked, opening youtube.com and m.youtube.com shows the block screen.
      `notyoutube.com` does not.
- [ ] Following a link to a blocked site from another site, or opening one from another app
      (Chrome Custom Tab), shows the block screen.
- [ ] With the keyword `shorts` blocked, a Google search for "shorts" and a page with
      "shorts" in its address show the block screen.
- [ ] Blocked site, then Home, then Recents back to the browser: the block screen returns. If
      the browser is on an unblocked page, no block screen shows.
- [ ] Unlock on a site or keyword returns to the browser and the page stays usable for 10
      minutes, then the block screen comes back.
- [ ] Browsing other sites shows no block screen and doesn't feel slower.
### Adult content filter
- [ ] Blocking tab: turning on "Block adult content" asks first, then turns on at once.
- [ ] Turning it off asks, then opens the challenge ("Turn off the adult filter").
- [ ] In Chrome, pornhub.com, a `.xxx` site and a Google search for "free sex video" show the
      block screen with "Adult content". Wikipedia "Sussex" and a search for "data analysis"
      don't.
- [ ] With the filter on and Private DNS not set, the steps and "Open network settings" show.
      Follow them; coming back shows "Private DNS filter is on".
- [ ] With Private DNS set: opening the Private DNS dialog shows the block screen. Network &
      internet itself stays open, and so does Wi-Fi.
- [ ] Settings > System > Reset options > Reset Wi-Fi, mobile & Bluetooth: the confirmation
      page shows the block screen. (The page text is not verified; note if it isn't covered.)
- [ ] An adult site opened in a non-browser app (for example a link inside another app) is
      blocked by Private DNS (the page fails to load).
### Protection of Focus Blocker
With at least one app, site or keyword blocked:
- [ ] Long-press Focus Blocker > Uninstall (or drag it to Uninstall): the block screen covers
      the dialog.
- [ ] Settings > Apps > Focus Blocker (App info), and its Storage page, show the block screen.
- [ ] Settings > Accessibility > Focus Blocker shows the block screen.
- [ ] Settings > Apps (the list) and Settings > Accessibility (the list) stay open, and so does
      the App info page of any other app.
- [ ] Unlock there and pass the challenge: these pages stay open for 10 minutes.
- [ ] With nothing blocked, all of these pages stay open.
### Challenge
- [ ] The code is 120 characters with no `0 o 1 l i`.
- [ ] The timer starts at 1:30, turns red in the last 15 seconds, and fails at 0:00.
- [ ] The keyboard shows no suggestions, autocorrect or swipe trail.
- [ ] Long-pressing the field shows no Paste menu.
- [ ] Pasting from the Gboard clipboard bar is rejected with "Type one character at a time."
- [ ] Voice typing a word is rejected the same way.
- [ ] Wrong characters turn red. Backspace fixes them.
- [ ] Typing the full code unlocks the app for 10 minutes and reopens it.
- [ ] After 10 minutes the block screen comes back even if the app is still open.
- [ ] Leaving with Back, Home or Recents counts as a failure and starts the 5-minute cooldown.
- [ ] **Give up** counts as a failure.
- [ ] Rotating the phone doesn't restart the timer or change the code.
- [ ] A screenshot during the challenge is blocked.

## Useful adb commands

```sh
# Is the service enabled? Look for com.personal.focusblocker/expo.modules.blocker.BlockerService
adb shell settings get secure enabled_accessibility_services

# Is the service bound and running?
adb shell dumpsys accessibility | grep -i focusblocker

# Which activity is in front right now
adb shell dumpsys activity activities | grep -E "topResumedActivity|ResumedActivity"

# Show the stored rules (works with the development build, which is debuggable)
adb shell run-as com.personal.focusblocker cat shared_prefs/focus_blocker_rules.xml

# Crashes and errors from the app (the app itself logs nothing)
adb logcat --pid=$(adb shell pidof -s com.personal.focusblocker) '*:E'

# Start the app
adb shell monkey -p com.personal.focusblocker 1

# Reinstall a new APK while keeping data
adb install -r path/to/focus-blocker.apk

# Remove the app and all its data
adb uninstall com.personal.focusblocker
```

To reset the block lists and cooldown during testing, clear the app's storage in
**Settings > Apps > Focus Blocker > Storage > Clear storage** (while anything is blocked,
pass the challenge there first), or run `adb shell pm clear com.personal.focusblocker`.
Then check that the service is
still on (`dumpsys accessibility` above) and turn it on again if it isn't.

## Known limits of this version

- Audio from a blocked app (for example a video) can keep playing under the block screen until
  you tap **Close**.
- Changing the phone's clock changes unlock and cooldown times.
- Safe mode, `adb uninstall` and a factory reset still remove the block. This is on purpose:
  you can't lock yourself out for good.
- The protected Settings pages are matched by English text. With the phone in another
  language, only the uninstall dialog is protected.
- Sites and keywords only work in the browsers listed in `Screen.kt`. A browser update can
  change its address-bar view ID. Firefox in particular may not work. Any other browser can
  be blocked as an app.
- Keywords only match the address, not the page text. If a browser shows only the domain in
  the address bar, keyword matching in that browser only catches the domain.
- The block screen appears up to about 0.3 seconds after a page loads.
- An incoming call or the screen turning off during a challenge counts as leaving it.
- The adult filter's Private DNS can be bypassed by a VPN app, or by Chrome's "Use secure DNS"
  set to a custom provider. Block VPN apps as apps if that matters. The built-in word list
  only checks browser addresses, not page text or images.
