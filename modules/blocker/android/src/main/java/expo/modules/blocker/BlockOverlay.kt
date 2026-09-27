package expo.modules.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Full-screen block screen drawn as an accessibility overlay.
 * It needs no extra permission because it belongs to the accessibility service.
 */
internal class BlockOverlay(
  private val service: AccessibilityService,
  private val onGoHome: () -> Unit,
  private val onUnlock: (packageName: String) -> Unit
) {
  // Must come from the service itself: its WindowManager carries the token
  // that TYPE_ACCESSIBILITY_OVERLAY windows need.
  private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val handler = Handler(Looper.getMainLooper())

  private var root: View? = null
  private var blockedPackage: String? = null
  private lateinit var titleView: TextView
  private lateinit var unlockButton: TextView

  private val tick = object : Runnable {
    override fun run() {
      if (updateUnlockButton()) handler.postDelayed(this, 1000L)
    }
  }

  fun show(packageName: String) {
    blockedPackage = packageName
    if (root == null) {
      val view = build()
      try {
        windowManager.addView(view, layoutParams())
        root = view
      } catch (e: RuntimeException) {
        // The service is shutting down or the window was rejected. Nothing to show.
        return
      }
    }
    titleView.text = "${service.appLabel(packageName)} is blocked"
    handler.removeCallbacks(tick)
    handler.post(tick)
  }

  fun hide() {
    handler.removeCallbacks(tick)
    val view = root ?: return
    root = null
    blockedPackage = null
    try {
      windowManager.removeView(view)
    } catch (e: RuntimeException) {
      // Already removed.
    }
  }

  /** Shows the cooldown on the Unlock button. Returns true while a cooldown is running. */
  private fun updateUnlockButton(): Boolean {
    val cooldown = Rules.cooldownRemaining(service)
    unlockButton.isEnabled = cooldown == 0L
    unlockButton.alpha = if (cooldown == 0L) 1f else 0.5f
    unlockButton.text = if (cooldown == 0L) "Unlock" else "Unlock in ${formatRemaining(cooldown)}"
    return cooldown > 0L
  }

  private fun build(): View {
    val column = LinearLayout(service).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      setPadding(service.dp(24), service.dp(48), service.dp(24), service.dp(48))
    }
    fun add(view: View, topMarginDp: Int) {
      val params = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
      )
      params.topMargin = service.dp(topMarginDp)
      column.addView(view, params)
    }

    titleView = service.label("", 28f, Palette.text, bold = true).apply { gravity = Gravity.CENTER }
    add(titleView, 0)
    add(
      service.label(
        "You chose to block this app. Unlocking it takes a 90-second typing challenge.",
        17f,
        Palette.textSecondary
      ).apply { gravity = Gravity.CENTER },
      16
    )
    add(service.button("Go home", primary = true) { onGoHome() }, 48)
    unlockButton = service.button("Unlock", primary = false) {
      blockedPackage?.let(onUnlock)
    }
    add(unlockButton, 12)

    return FrameLayout(service).apply {
      setBackgroundColor(Palette.background)
      // Swallow touches so nothing reaches the blocked app underneath.
      isClickable = true
      addView(
        column,
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT,
          Gravity.CENTER
        )
      )
    }
  }

  private fun layoutParams(): WindowManager.LayoutParams {
    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      // Not focusable, so the keyboard and Back keep working normally underneath.
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      PixelFormat.OPAQUE
    )
    params.gravity = Gravity.TOP or Gravity.START
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      // Cover the status and navigation bars too.
      params.fitInsetsTypes = 0
      params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
    return params
  }
}
