# Roadmap
Not built yet. Website blocking, keyword blocking and protection of the uninstall dialog,
App info and Accessibility pages are built (see [architecture.md](architecture.md)).
## Reels and Shorts
Block the short-video part of an app (Instagram Reels, YouTube Shorts) but keep the rest.
- Window content access is already on, but only browsers, Settings and the package
  installer are read. This would add Instagram and YouTube to that list, and find the Reels
  or Shorts view by its view ID.
- View IDs change with app updates, so the rules must be easy to update.
- On a match: press Back (`GLOBAL_ACTION_BACK`) or show the block screen.
- Must never log or store what it reads.
## Websites in any browser
Sites and keywords are only checked in the browsers listed in `Screen.kt`. The adult filter's
Private DNS covers adult sites everywhere, but not the user's own sites. A local VPN with
DNS filtering would work in every browser, but it's more code and uses the phone's only VPN
slot.
## More tamper protection
- Device admin, so uninstalling needs an extra step.
- Use `SystemClock.elapsedRealtime()` plus boot detection, so changing the clock can't end an
  unlock or cooldown early.
- Detect when the service is turned off and remind you.
- Match Settings pages in languages other than English.
