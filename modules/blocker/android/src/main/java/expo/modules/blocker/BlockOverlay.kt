package expo.modules.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Full-screen block screen drawn as an accessibility overlay.
 * It needs no extra permission because it belongs to the accessibility service.
 */
internal class BlockOverlay(
  private val service: AccessibilityService,
  private val onGoHome: () -> Unit,
  private val onUnlock: (key: String) -> Unit
) {
  // Must come from the service itself: its WindowManager carries the token
  // that TYPE_ACCESSIBILITY_OVERLAY windows need.
  private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val handler = Handler(Looper.getMainLooper())

  private var root: View? = null
  private var blockedKey: String? = null
  private lateinit var iconView: ImageView
  private lateinit var kindView: TextView
  private lateinit var nameView: TextView
  private lateinit var whyHeader: TextView
  private lateinit var whyBody: TextView
  private lateinit var quoteView: TextView
  private lateinit var authorView: TextView
  private lateinit var unlockButton: TextView

  private val tick = object : Runnable {
    override fun run() {
      if (updateUnlockButton()) handler.postDelayed(this, 1000L)
    }
  }

  /** Shows the block screen for a rule key. Calling it again for the same rule does nothing. */
  fun show(key: String) {
    if (root != null && key == blockedKey) return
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
    blockedKey = key
    kindView.text = Rules.kind(key)
    nameView.text = Rules.describe(service, key)
    val icon = appIcon(key)
    iconView.setImageDrawable(icon)
    iconView.visibility = if (icon == null) View.GONE else View.VISIBLE
    whyBody.text = reason(key)
    setWhyExpanded(false)
    val quote = Quotes.random()
    quoteView.text = "\u201C${quote.text}\u201D"
    authorView.text = quote.author?.let { "\u2014 $it" } ?: ""
    authorView.visibility = if (quote.author == null) View.GONE else View.VISIBLE
    handler.removeCallbacks(tick)
    handler.post(tick)
  }

  fun hide() {
    handler.removeCallbacks(tick)
    val view = root ?: return
    root = null
    blockedKey = null
    try {
      windowManager.removeView(view)
    } catch (e: RuntimeException) {
      // Already removed.
    }
  }

  /** The launcher icon for an app rule, or null for sites, keywords, the guard or a missing app. */
  private fun appIcon(key: String): Drawable? {
    if (!Rules.isApp(key)) return null
    return try {
      service.packageManager.getApplicationIcon(key)
    } catch (e: PackageManager.NameNotFoundException) {
      null
    }
  }

  private fun reason(key: String): String = when {
    key == Rules.ADULT ->
      "You turned on the adult content filter. It blocks adult sites and searches in supported browsers, and keeps the Private DNS filter from being changed."
    key == Rules.GUARD ->
      "You set this up. Focus Blocker covers its own settings while anything else is blocked, so it can't be switched off in a weak moment."
    key.startsWith(Rules.SITE) ->
      "You added this site to your block list. Its address and subdomains are blocked in supported browsers."
    key.startsWith(Rules.KEYWORD) ->
      "You added this keyword to your block list. Any browser address containing it is blocked."
    else -> "You added this app to your block list."
  }

  private fun setWhyExpanded(expanded: Boolean) {
    whyBody.visibility = if (expanded) View.VISIBLE else View.GONE
    whyHeader.text = if (expanded) "Why Blocked?  \u25B2" else "Why Blocked?  \u25BC"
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
    fun centered(view: TextView) = view.apply { gravity = Gravity.CENTER }

    add(centered(service.label("Blocking is active", 15f, Palette.accent, bold = true)), 0)
    add(centered(service.label("This page has been blocked by you", 28f, Palette.text, bold = true)), 8)

    iconView = ImageView(service)
    column.addView(
      iconView,
      LinearLayout.LayoutParams(service.dp(64), service.dp(64)).apply {
        topMargin = service.dp(24)
        gravity = Gravity.CENTER_HORIZONTAL
      }
    )
    kindView = centered(service.label("", 15f, Palette.textSecondary))
    add(kindView, 16)
    nameView = centered(service.label("", 20f, Palette.accent, bold = true))
    add(nameView, 4)

    whyHeader = centered(service.label("", 16f, Palette.text, bold = true)).apply {
      minHeight = service.dp(48)
      gravity = Gravity.CENTER
      isClickable = true
      isFocusable = true
      setOnClickListener { setWhyExpanded(whyBody.visibility != View.VISIBLE) }
    }
    add(whyHeader, 16)
    whyBody = centered(service.label("", 15f, Palette.textSecondary))
    add(whyBody, 0)

    val quoteCard = LinearLayout(service).apply {
      orientation = LinearLayout.VERTICAL
      background = service.rounded(Palette.surface)
      setPadding(service.dp(20), service.dp(20), service.dp(20), service.dp(20))
    }
    quoteView = service.label("", 18f, Palette.text).apply {
      setTypeface(typeface, Typeface.ITALIC)
    }
    authorView = service.label("", 15f, Palette.textSecondary).apply { setPadding(0, service.dp(8), 0, 0) }
    quoteCard.addView(quoteView)
    quoteCard.addView(authorView)
    add(quoteCard, 32)

    add(
      centered(service.label("Unlocking takes a 90-second typing challenge.", 15f, Palette.textSecondary)),
      24
    )
    add(service.button("Close", primary = true) { onGoHome() }, 16)
    unlockButton = service.button("Unlock", primary = false) {
      blockedKey?.let(onUnlock)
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
