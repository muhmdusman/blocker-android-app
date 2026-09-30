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

### Block screen
- [ ] Opening a blocked app from the launcher shows the full-screen block screen at once.
- [ ] Opening it from Recents, a notification or a link also shows the block screen.
- [ ] Nothing behind the block screen reacts to taps.
- [ ] **Go home** returns to the launcher and the block screen disappears.
- [ ] The home gesture works while the block screen is visible.
- [ ] Pulling down the notification shade and closing it doesn't uncover the app.
- [ ] Turning the screen off and on shows the lock screen normally, not the block screen.
      After unlocking the phone, the block screen is back.
- [ ] During a cooldown the button shows "Unlock in m:ss" and counts down, and it is disabled.
- [ ] Unblocked apps, Settings and the dialer are never covered.
- [ ] It all keeps working after swiping Focus Blocker away from Recents.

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

To reset the block list and cooldown during testing, clear the app's storage in
**Settings > Apps > Focus Blocker > Storage > Clear storage**. Then check that the service is
still on (`dumpsys accessibility` above) and turn it on again if it isn't.

## Known limits of this version

- Audio from a blocked app (for example a video) can keep playing under the block screen until
  you tap **Go home**.
- Changing the phone's clock changes unlock and cooldown times. Turning the service off,
  force-stopping or uninstalling the app also removes the block. Tamper protection is on the
  roadmap.
- An incoming call or the screen turning off during a challenge counts as leaving it.
