package expo.modules.blocker

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.telecom.TelecomManager

/**
 * Block list, unlock times and the cooldown, stored in SharedPreferences.
 * Used by the accessibility service, the challenge screen and the JS module,
 * so it works the same whether or not the React Native app is running.
 */
internal object Rules {
  const val UNLOCK_MS = 10 * 60 * 1000L
  const val COOLDOWN_MS = 5 * 60 * 1000L

  private const val PREFS = "focus_blocker_rules"
  private const val KEY_BLOCKED = "blocked_packages"
  private const val KEY_COOLDOWN_UNTIL = "cooldown_until"
  private const val UNLOCK_PREFIX = "unlock_until:"

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  private fun now() = System.currentTimeMillis()

  fun blockedPackages(context: Context): Set<String> =
    prefs(context).getStringSet(KEY_BLOCKED, null)?.toSet() ?: emptySet()

  fun setBlocked(context: Context, packageName: String, blocked: Boolean) {
    val updated = blockedPackages(context).toMutableSet()
    if (blocked) updated.add(packageName) else updated.remove(packageName)
    prefs(context).edit()
      .putStringSet(KEY_BLOCKED, updated)
      .remove(UNLOCK_PREFIX + packageName)
      .apply()
  }

  fun unlockedUntil(context: Context, packageName: String): Long =
    prefs(context).getLong(UNLOCK_PREFIX + packageName, 0L)

  fun unlock(context: Context, packageName: String) {
    prefs(context).edit().putLong(UNLOCK_PREFIX + packageName, now() + UNLOCK_MS).apply()
  }

  fun cooldownRemaining(context: Context): Long =
    (prefs(context).getLong(KEY_COOLDOWN_UNTIL, 0L) - now()).coerceAtLeast(0L)

  fun startCooldown(context: Context) {
    prefs(context).edit().putLong(KEY_COOLDOWN_UNTIL, now() + COOLDOWN_MS).apply()
  }

  /** True when the app is on the block list, not protected and not temporarily unlocked. */
  fun isLocked(context: Context, packageName: String, protectedPackages: Set<String>): Boolean =
    packageName !in protectedPackages &&
      packageName in blockedPackages(context) &&
      now() >= unlockedUntil(context, packageName)

  /** Apps that must never be blocked: this app, Settings, System UI, launchers and dialers. */
  fun protectedPackages(context: Context): Set<String> {
    val result = mutableSetOf(context.packageName, "com.android.settings", "com.android.systemui")
    val pm = context.packageManager
    val intents = listOf(
      Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
      Intent(Intent.ACTION_DIAL),
      Intent(Intent.ACTION_DIAL, Uri.parse("tel:"))
    )
    for (intent in intents) {
      for (info in pm.queryIntentActivities(intent, 0)) {
        result.add(info.activityInfo.packageName)
      }
    }
    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    telecom?.defaultDialerPackage?.let { result.add(it) }
    return result
  }
}
