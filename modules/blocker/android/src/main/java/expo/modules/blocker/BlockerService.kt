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

/**
 * Watches which app is in the foreground and covers blocked apps with [BlockOverlay].
 *
 * Only window-state events are requested and window content access is off
 * (see res/xml/blocker_service_config.xml), so this service never sees screen text.
 * It reads only the package and class name of the window that changed. Nothing is logged.
 */
class BlockerService : AccessibilityService() {
  companion object {
    // Re-check at least this often while an unlocked app is open, so the block
    // returns on time even after the device slept (Handler delays pause in deep sleep).
    private const val RECHECK_MS = 15_000L
  }

  private val handler = Handler(Looper.getMainLooper())
  private val activityCache = HashMap<String, Boolean>()
  private var protectedPackages: Set<String> = emptySet()
  private var foregroundPackage: String? = null
  private var overlay: BlockOverlay? = null
  private var receiverRegistered = false

  private val recheck = Runnable { evaluate() }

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
    if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val pkg = event.packageName?.toString() ?: return
    val cls = event.className?.toString() ?: return

    // Activities mark a real app switch. Other windows (keyboard, dialogs, notification
    // shade, this service's own overlay) are ignored, except windows of a locked app.
    val isOwnPackage = pkg == packageName
    if (isActivity(pkg, cls) || (!isOwnPackage && isLocked(pkg))) {
      if (pkg != foregroundPackage) protectedPackages = Rules.protectedPackages(this)
      foregroundPackage = pkg
      evaluate()
    }
  }

  override fun onInterrupt() {}

  override fun onDestroy() {
    handler.removeCallbacks(recheck)
    overlay?.hide()
    overlay = null
    if (receiverRegistered) {
      unregisterReceiver(screenReceiver)
      receiverRegistered = false
    }
    super.onDestroy()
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
    if (isLocked(pkg)) {
      overlay?.show(pkg)
      return
    }
    overlay?.hide()
    // A blocked app that is unlocked right now: block it again when the unlock ends.
    if (pkg in Rules.blockedPackages(this)) {
      val remaining = Rules.unlockedUntil(this, pkg) - System.currentTimeMillis()
      if (remaining > 0) handler.postDelayed(recheck, minOf(remaining + 100L, RECHECK_MS))
    }
  }

  private fun isLocked(pkg: String) = Rules.isLocked(this, pkg, protectedPackages)

  private fun isActivity(pkg: String, cls: String): Boolean =
    activityCache.getOrPut("$pkg/$cls") {
      try {
        packageManager.getActivityInfo(ComponentName(pkg, cls), 0)
        true
      } catch (e: PackageManager.NameNotFoundException) {
        false
      }
    }

  private fun goHome() {
    overlay?.hide()
    performGlobalAction(GLOBAL_ACTION_HOME)
  }

  private fun startUnlockChallenge(pkg: String) {
    // Start first, then hide, so the blocked app is not usable in between.
    ChallengeActivity.start(this, pkg, ChallengeActivity.MODE_UNLOCK)
    overlay?.hide()
  }
}
