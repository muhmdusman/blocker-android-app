package expo.modules.blocker

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Watches which app is in the foreground and covers blocked apps, sites and keywords with
 * [BlockOverlay].
 *
 * For every app it only uses the package and class name of the window that changed.
 * Screen content is read only for the apps in [Screen]: the address bar of supported
 * browsers, and the package installer and Settings to protect Focus Blocker itself and the
 * Private DNS setting of the adult filter.
 * Nothing is stored or logged.
 */
class BlockerService : AccessibilityService() {
  companion object {
    // Re-check at least this often while an unlocked rule matches, so the block
    // returns on time even after the device slept (Handler delays pause in deep sleep).
    private const val RECHECK_MS = 15_000L

    // Content changes come many times a second. Read the screen at most this often.
    private const val SCAN_DELAY_MS = 300L

    // Window changes come in bursts (Recents animation). Resync once, after they settle.
    private const val RESYNC_DELAY_MS = 250L
  }

  private val handler = Handler(Looper.getMainLooper())
  private val activityCache = HashMap<String, Boolean>()
  private var protectedPackages: Set<String> = emptySet()
  private var foregroundPackage: String? = null

  // The app left through Go home or Unlock. Resync ignores it until another app is seen, so
  // the window that is still closing can't bring the block screen back.
  private var leftPackage: String? = null
  private var appName = ""
  private var overlay: BlockOverlay? = null
  private var receiverRegistered = false

  // Site, keyword or guard rules that matched the last readable screen of the foreground
  // app. Kept while the screen can't be read (for example a full-screen video).
  private var screenMatches: List<String> = emptyList()
  private var scanPending = false

  private val recheck = Runnable { evaluate() }

  private val resync = Runnable { syncForeground() }

  private val scan = Runnable {
    scanPending = false
    scanScreen()
    evaluate()
  }

  private val screenReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      when (intent?.action) {
        // Never draw over the lock screen. Show again once the user unlocks the phone.
        Intent.ACTION_SCREEN_OFF -> overlay?.hide()
        Intent.ACTION_USER_PRESENT -> evaluate()
      }
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    protectedPackages = Rules.protectedPackages(this)
    appName = appLabel(packageName)
    overlay = BlockOverlay(this, onGoHome = ::goHome, onUnlock = ::startUnlockChallenge)

    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_SCREEN_OFF)
      addAction(Intent.ACTION_USER_PRESENT)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      registerReceiver(screenReceiver, filter)
    }
    receiverRegistered = true
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event == null) return
    // Window list changes carry no package. They fire when an app is resumed from Recents.
    if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
      scheduleResync()
      return
    }
    val pkg = event.packageName?.toString() ?: return
    when (event.eventType) {
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(pkg, event.className?.toString())
      AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ->
        if (pkg == foregroundPackage && Screen.isWatched(pkg)) scheduleScan()
    }
  }

  override fun onInterrupt() {}

  override fun onDestroy() {
    handler.removeCallbacksAndMessages(null)
    overlay?.hide()
    overlay = null
    if (receiverRegistered) {
      unregisterReceiver(screenReceiver)
      receiverRegistered = false
    }
    super.onDestroy()
  }

  private fun onWindowChanged(pkg: String, cls: String?) {
    // Activities mark a real app switch. Other windows (keyboard, notification shade, this
    // service's own overlay) are ignored, except windows of a locked app or a watched app.
    val watched = Screen.isWatched(pkg)
    val isOwnPackage = pkg == packageName
    val isSwitch = (cls != null && isActivity(pkg, cls)) ||
      watched ||
      (!isOwnPackage && isAppLocked(pkg))
    if (!isSwitch) {
      // Resuming from Recents may send only a non-activity window event for the app.
      scheduleResync()
      return
    }

    leftPackage = null
    setForeground(pkg)
    if (watched) {
      scanScreen()
      // The new window's content is often not ready yet; read it again shortly.
      scheduleScan()
    }
    evaluate()
  }

  private fun setForeground(pkg: String) {
    if (pkg != foregroundPackage) {
      protectedPackages = Rules.protectedPackages(this)
      screenMatches = emptyList()
    }
    foregroundPackage = pkg
  }

  private fun scheduleResync() {
    handler.removeCallbacks(resync)
    handler.postDelayed(resync, RESYNC_DELAY_MS)
  }

  /**
   * Finds the app that is really in front from the window list. Resuming an app from Recents
   * may not send an activity window event, which would leave [foregroundPackage] on the
   * launcher. Only acts when the app changed, so the overlay appearing can't cause a loop.
   */
  private fun syncForeground() {
    val pkg = activeAppPackage() ?: return
    if (pkg == foregroundPackage || pkg == leftPackage) return
    leftPackage = null
    setForeground(pkg)
    if (Screen.isWatched(pkg)) {
      scanScreen()
      scheduleScan()
    }
    evaluate()
  }

  // Package of the active (or else focused) application window. The block screen and the
  // keyboard are other window types, so they are never returned.
  private fun activeAppPackage(): String? {
    val apps = try {
      windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
    } catch (e: RuntimeException) {
      return null
    }
    val top = apps.firstOrNull { it.isActive } ?: apps.firstOrNull { it.isFocused } ?: return null
    return top.root?.packageName?.toString()
  }

  private fun scheduleScan() {
    if (scanPending) return
    scanPending = true
    handler.postDelayed(scan, SCAN_DELAY_MS)
  }

  /** Updates [screenMatches] for the foreground app. Leaves it as is if nothing is readable. */
  private fun scanScreen() {
    val pkg = foregroundPackage ?: return
    if (!Screen.isWatched(pkg)) {
      screenMatches = emptyList()
      return
    }
    val roots = appRoots(pkg)
    if (roots.isEmpty()) return
    screenMatches = when {
      Screen.isBrowser(pkg) -> {
        val address = Screen.addressText(roots, pkg) ?: return
        Rules.matchAddress(this, address)
      }
      !Rules.hasAnyRule(this) -> emptyList()
      else -> buildList {
        if (Screen.isProtectedPage(roots, pkg, appName)) add(Rules.GUARD)
        // Cover the Private DNS dialog only once the family filter is set, so it can be set up.
        if (Rules.adultFilterOn(this@BlockerService) &&
          Screen.isDnsPage(roots, pkg) &&
          Rules.familyDnsActive(this@BlockerService)
        ) {
          add(Rules.ADULT)
        }
      }
    }
  }

  // The root views of the app's own windows. The overlay is a separate window type, so it is
  // never read here even while it covers the app.
  private fun appRoots(pkg: String): List<AccessibilityNodeInfo> {
    val roots = try {
      windows
        .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        .mapNotNull { it.root }
        .filter { it.packageName?.toString() == pkg }
    } catch (e: RuntimeException) {
      emptyList()
    }
    if (roots.isNotEmpty()) return roots
    val active = rootInActiveWindow ?: return emptyList()
    return if (active.packageName?.toString() == pkg) listOf(active) else emptyList()
  }

  /** Shows or hides the block screen for the current foreground app. */
  private fun evaluate() {
    handler.removeCallbacks(recheck)
    val pkg = foregroundPackage
    val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (pkg == null || keyguard?.isKeyguardLocked == true) {
      overlay?.hide()
      return
    }

    val keys = mutableListOf<String>()
    if (pkg !in protectedPackages && pkg in Rules.blockedPackages(this)) keys.add(pkg)
    keys.addAll(screenMatches)

    val locked = keys.firstOrNull { Rules.isLocked(this, it) }
    if (locked != null) {
      overlay?.show(locked)
      return
    }
    overlay?.hide()

    // Rules that match but are unlocked right now: block again when the unlock ends.
    val now = System.currentTimeMillis()
    val remaining = keys.map { Rules.unlockedUntil(this, it) - now }.filter { it > 0 }.minOrNull()
    if (remaining != null) handler.postDelayed(recheck, minOf(remaining + 100L, RECHECK_MS))
  }

  private fun isAppLocked(pkg: String) = pkg !in protectedPackages && Rules.isLocked(this, pkg)

  private fun isActivity(pkg: String, cls: String): Boolean =
    activityCache.getOrPut("$pkg/$cls") {
      try {
        packageManager.getActivityInfo(ComponentName(pkg, cls), 0)
        true
      } catch (e: PackageManager.NameNotFoundException) {
        false
      }
    }

  // Forget the current app, so screen reads that arrive before the next app's window
  // event can't show the block screen again over the launcher or the challenge.
  private fun leaveForegroundApp() {
    handler.removeCallbacks(scan)
    handler.removeCallbacks(resync)
    scanPending = false
    leftPackage = foregroundPackage
    foregroundPackage = null
    screenMatches = emptyList()
  }

  private fun goHome() {
    leaveForegroundApp()
    overlay?.hide()
    performGlobalAction(GLOBAL_ACTION_HOME)
  }

  private fun startUnlockChallenge(key: String) {
    // Start first, then hide, so the blocked app is not usable in between.
    ChallengeActivity.start(this, key, ChallengeActivity.MODE_UNLOCK)
    leaveForegroundApp()
    overlay?.hide()
  }
}
