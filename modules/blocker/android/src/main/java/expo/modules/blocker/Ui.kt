package expo.modules.blocker

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import kotlin.math.roundToInt

// Same values as src/theme/colors.ts. Keep the two files in sync.
internal object Palette {
  val background = Color.parseColor("#0F172A")
  val surface = Color.parseColor("#1E293B")
  val text = Color.parseColor("#F1F5F9")
  val textSecondary = Color.parseColor("#94A3B8")
  val accent = Color.parseColor("#2DD4BF")
  val onAccent = Color.parseColor("#042F2E")
  val error = Color.parseColor("#F87171")
}

internal fun Context.dp(value: Int): Int =
  (value * resources.displayMetrics.density).roundToInt()

internal fun Context.label(text: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView =
  TextView(this).apply {
    this.text = text
    setTextColor(color)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setLineSpacing(0f, 1.2f)
    if (bold) typeface = Typeface.DEFAULT_BOLD
  }

internal fun Context.rounded(color: Int): GradientDrawable =
  GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(14).toFloat()
  }

/** A large, full-width button. Primary uses the accent colour, secondary the surface colour. */
internal fun Context.button(text: String, primary: Boolean, onClick: () -> Unit): TextView =
  label(text, 17f, if (primary) Palette.onAccent else Palette.text, bold = true).apply {
    gravity = Gravity.CENTER
    minHeight = dp(56)
    setPadding(dp(16), dp(12), dp(16), dp(12))
    isClickable = true
    isFocusable = true
    background = RippleDrawable(
      ColorStateList.valueOf(Color.argb(60, 255, 255, 255)),
      rounded(if (primary) Palette.accent else Palette.surface),
      null
    )
    setOnClickListener { onClick() }
  }

/** The app's visible name, or the package name if it can't be read. */
internal fun Context.appLabel(packageName: String): String =
  try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
  } catch (e: PackageManager.NameNotFoundException) {
    packageName
  }

/** Formats milliseconds as m:ss, rounding up so "0:00" is never shown while time is left. */
internal fun formatRemaining(ms: Long): String {
  val totalSeconds = ((ms + 999) / 1000).coerceAtLeast(0)
  return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
