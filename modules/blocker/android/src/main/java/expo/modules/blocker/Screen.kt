package expo.modules.blocker

import android.view.accessibility.AccessibilityNodeInfo

/**
 * What the service reads from the screen. Only these apps are read, and only for the
 * checks below. Nothing read here is stored or logged.
 */
internal object Screen {
  /** Address-bar view IDs of supported browsers. Browser updates can change them. */
  val addressBars = mapOf(
    "com.android.chrome" to "com.android.chrome:id/url_bar",
    "com.brave.browser" to "com.brave.browser:id/url_bar",
    "com.microsoft.emmx" to "com.microsoft.emmx:id/url_bar",
    "com.sec.android.app.sbrowser" to "com.sec.android.app.sbrowser:id/location_bar_edit_text",
    "org.mozilla.firefox" to "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
    "com.duckduckgo.mobile.android" to "com.duckduckgo.mobile.android:id/omnibarTextInput",
    "com.opera.browser" to "com.opera.browser:id/url_field"
  )

  private const val SETTINGS = "com.android.settings"

  // Show the "Uninstall Focus Blocker?" dialog (and the update dialog when installing an APK).
  private val installers = setOf("com.google.android.packageinstaller", "com.android.packageinstaller")

  // A Settings page that shows the app's name and one of these is its App info, storage or
  // Accessibility page. Pages that only list the app (Apps, Accessibility) stay open.
  private val settingsMarkers = listOf("Force stop", "Uninstall", "Clear storage", "Clear cache")

  fun isWatched(pkg: String) = pkg in addressBars || pkg == SETTINGS || pkg in installers

  fun isBrowser(pkg: String) = pkg in addressBars

  /** The browser's address-bar text, or null when it isn't on screen. */
  fun addressText(roots: List<AccessibilityNodeInfo>, pkg: String): String? {
    val id = addressBars[pkg] ?: return null
    for (root in roots) {
      for (node in root.findAccessibilityNodeInfosByViewId(id)) {
        val text = node.text?.toString()
        if (!text.isNullOrBlank()) return text
      }
    }
    return null
  }

  /**
   * True for the Settings pages that can turn the family DNS filter off: the Private DNS
   * dialog (its "Private DNS provider hostname" option) and the network settings reset.
   * The Network & internet page itself only shows "Private DNS" as a row and stays open.
   */
  fun isDnsPage(roots: List<AccessibilityNodeInfo>, pkg: String): Boolean {
    if (pkg != SETTINGS) return false
    fun has(text: String) = roots.any { it.findAccessibilityNodeInfosByText(text).isNotEmpty() }
    return has("Private DNS provider hostname") ||
      (has("Reset settings") && has("network settings"))
  }

  /** True for Focus Blocker's uninstall dialog and its App info and Accessibility pages. */
  fun isProtectedPage(roots: List<AccessibilityNodeInfo>, pkg: String, appName: String): Boolean {
    fun has(text: String) = roots.any { it.findAccessibilityNodeInfosByText(text).isNotEmpty() }
    if (!has(appName)) return false
    if (pkg in installers) return true
    if (pkg != SETTINGS) return false
    // The Accessibility page's switch is labelled "Use Focus Blocker".
    return has("Use $appName") || settingsMarkers.any(::has)
  }
}
