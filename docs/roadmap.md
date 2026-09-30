# Roadmap

Not built yet. Each item needs more access than the first version uses, so each one is a
privacy trade-off to decide on before building it.

## Reels and Shorts

Block the short-video part of an app (Instagram Reels, YouTube Shorts) but keep the rest.

- Needs window content access (`canRetrieveWindowContent="true"`) and
  `typeWindowContentChanged` events, to find the Reels or Shorts view by its view ID.
- View IDs change with app updates, so the rules must be easy to update.
- On a match: press Back (`GLOBAL_ACTION_BACK`) or show the block screen.
- Must never log or store what it reads.

## Websites

Block sites in Chrome and other browsers.

- Read the address bar of known browsers (by view ID), which also needs window content access.
- Alternative: a local VPN with DNS filtering. That works in every browser, but it's more code
  and uses the phone's only VPN slot.
- Store a domain list in SharedPreferences and reuse the block screen and challenge.

## Keywords

Block screens that show chosen words, for example in search results.

- Needs window content access and scanning visible text. This is the most invasive option.
- Matching must happen on the device and nothing may be stored or logged.

## Tamper protection

Make the block harder to undo in a weak moment.

- Device admin, so uninstalling needs an extra step.
- Block the Settings pages for this app and for Accessibility while a block is active. That
  goes against the current rule that Settings is never blocked, so it needs an escape hatch,
  for example the challenge.
- Use `SystemClock.elapsedRealtime()` plus boot detection, so changing the clock can't end an
  unlock or cooldown early.
- Detect when the service is turned off and remind you.
