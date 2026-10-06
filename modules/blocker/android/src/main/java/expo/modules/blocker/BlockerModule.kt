package expo.modules.blocker

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import expo.modules.kotlin.functions.Queues
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/**
 * The bridge React Native calls. All rules live in [Rules]; this only reads and forwards.
 * Rule keys never cross the bridge: JS passes a package name, domain or keyword.
 */
class BlockerModule : Module() {
  private val context: Context
    get() = requireNotNull(appContext.reactContext) { "React context is not available" }

  override fun definition() = ModuleDefinition {
    Name("Blocker")

    Function("isServiceEnabled") {
      isServiceEnabled(context)
    }

    AsyncFunction("openAccessibilitySettings") {
      val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
      val activity = appContext.currentActivity
      if (activity != null) {
        activity.startActivity(intent)
      } else {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      }
    }.runOnQueue(Queues.MAIN)

    // Launchable apps, without the ones that can never be blocked.
    AsyncFunction("getApps") {
      val pm = context.packageManager
      val blocked = Rules.blockedPackages(context)
      val protectedPackages = Rules.protectedPackages(context)
      val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
      pm.queryIntentActivities(launcherIntent, 0)
        .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
        .filter { (pkg, _) -> pkg !in protectedPackages }
        .distinctBy { (pkg, _) -> pkg }
        .sortedBy { (_, label) -> label.lowercase() }
        .map { (pkg, label) ->
          mapOf<String, Any>("packageName" to pkg, "label" to label, "blocked" to (pkg in blocked))
        }
    }

    // Blocking never needs the challenge. Returns false for apps that can't be blocked.
    Function("blockApp") { packageName: String ->
      val allowed = packageName !in Rules.protectedPackages(context)
      if (allowed) Rules.setBlocked(context, packageName, true)
      allowed
    }

    Function("getRules") {
      mapOf<String, Any>(
        "sites" to Rules.blockedSites(context).sorted(),
        "keywords" to Rules.blockedKeywords(context).sorted()
      )
    }

    // Adding never needs the challenge. They return the stored value, or null if invalid.
    Function("addSite") { input: String ->
      Rules.addSite(context, input)
    }

    Function("addKeyword") { input: String ->
      Rules.addKeyword(context, input)
    }

    // Removing always goes through the challenge, which removes the rule on success.
    AsyncFunction("requestUnblock") { packageName: String ->
      requestRemoval(packageName)
    }.runOnQueue(Queues.MAIN)

    AsyncFunction("requestRemoveSite") { domain: String ->
      requestRemoval(Rules.siteKey(domain))
    }.runOnQueue(Queues.MAIN)

    AsyncFunction("requestRemoveKeyword") { keyword: String ->
      requestRemoval(Rules.keywordKey(keyword))
    }.runOnQueue(Queues.MAIN)
  }

  private fun requestRemoval(key: String): Map<String, Any> {
    val cooldown = Rules.cooldownRemaining(context)
    if (cooldown > 0L) return mapOf("started" to false, "cooldownMs" to cooldown)
    ChallengeActivity.start(appContext.currentActivity ?: context, key, ChallengeActivity.MODE_REMOVE)
    return mapOf("started" to true, "cooldownMs" to 0L)
  }

  private fun isServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, BlockerService::class.java)
    val enabled = Settings.Secure.getString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
  }
}
