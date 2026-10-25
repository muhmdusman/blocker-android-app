package expo.modules.blocker

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.telecom.TelecomManager

/**
 * Block lists, unlock times and the cooldown, stored in SharedPreferences.
 * Used by the accessibility service, the challenge screen and the JS module,
 * so it works the same whether or not the React Native app is running.
 *
 * Every rule has a key:
 * - an app: its package name (package names never contain ':')
 * - a site: "site:" + domain, for example "site:youtube.com"
 * - a keyword: "keyword:" + lowercase keyword
 * - [ADULT]: the adult content filter (built-in list in [AdultContent], plus covering the
 *   Private DNS dialog while Private DNS is set to Cloudflare for Families)
 * - [GUARD]: Focus Blocker's own uninstall dialog and Settings pages. It is on while any
 *   other rule exists, so removing every rule is the only way to turn it off for good.
 */
internal object Rules {
  const val UNLOCK_MS = 10 * 60 * 1000L
  const val COOLDOWN_MS = 5 * 60 * 1000L
  const val GUARD = "guard"
  const val ADULT = "adult"
  const val MIN_KEYWORD_LENGTH = 3

  const val SITE = "site:"
  const val KEYWORD = "keyword:"

  private const val PREFS = "focus_blocker_rules"
  private const val KEY_BLOCKED = "blocked_packages"
  private const val KEY_SITES = "blocked_sites"
  private const val KEY_KEYWORDS = "blocked_keywords"
  private const val KEY_ADULT = "adult_filter"
  private const val KEY_COOLDOWN_UNTIL = "cooldown_until"
  private const val UNLOCK_PREFIX = "unlock_until:"

  private val DOMAIN = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$")
  private val SCHEME = Regex("^[a-z][a-z0-9+.-]*://")
  private val SPACES = Regex("\\s+")

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

  private fun now() = System.currentTimeMillis()

  private fun stringSet(context: Context, key: String): Set<String> =
    prefs(context).getStringSet(key, null)?.toSet() ?: emptySet()

  // Writes a new set (never the one returned by getStringSet) and clears the rule's unlock.
  private fun update(context: Context, setKey: String, value: String, add: Boolean, ruleKey: String) {
    val updated = stringSet(context, setKey).toMutableSet()
    if (add) updated.add(value) else updated.remove(value)
    prefs(context).edit()
      .putStringSet(setKey, updated)
      .remove(UNLOCK_PREFIX + ruleKey)
      .apply()
  }

  // Apps

  fun blockedPackages(context: Context): Set<String> = stringSet(context, KEY_BLOCKED)

  fun setBlocked(context: Context, packageName: String, blocked: Boolean) =
    update(context, KEY_BLOCKED, packageName, blocked, packageName)

  // Sites

  fun blockedSites(context: Context): Set<String> = stringSet(context, KEY_SITES)

  fun siteKey(domain: String) = SITE + domain

  /** Adds a site. Returns the stored domain, or null if the input is not a domain. */
  fun addSite(context: Context, input: String): String? {
    val domain = hostOf(input) ?: return null
    update(context, KEY_SITES, domain, true, siteKey(domain))
    return domain
  }

  /**
   * The host of an address or address-bar text, lowercase and without "www.".
   * "https://www.YouTube.com/watch?v=1" gives "youtube.com". Search text gives null.
   */
  fun hostOf(text: String): String? {
    var host = text.trim().lowercase().replace(SCHEME, "")
    val end = host.indexOfAny(charArrayOf('/', '?', '#', ':'))
    if (end >= 0) host = host.substring(0, end)
    host = host.removePrefix("www.").trimEnd('.')
    return host.takeIf { it.length <= 253 && DOMAIN.matches(it) }
  }

  // Keywords

  fun blockedKeywords(context: Context): Set<String> = stringSet(context, KEY_KEYWORDS)

  fun keywordKey(keyword: String) = KEYWORD + keyword

  /** Adds a keyword. Returns the stored keyword, or null if it is too short or too long. */
  fun addKeyword(context: Context, input: String): String? {
    val keyword = input.trim().lowercase().replace(SPACES, " ")
    if (keyword.length < MIN_KEYWORD_LENGTH || keyword.length > 100) return null
    update(context, KEY_KEYWORDS, keyword, true, keywordKey(keyword))
    return keyword
  }

  // Adult content filter

  fun adultFilterOn(context: Context): Boolean = prefs(context).getBoolean(KEY_ADULT, false)

  private fun setAdultFilter(context: Context, on: Boolean) {
    prefs(context).edit().putBoolean(KEY_ADULT, on).remove(UNLOCK_PREFIX + ADULT).apply()
  }

  fun enableAdultFilter(context: Context) = setAdultFilter(context, true)

  /**
   * The Private DNS hostname Android is using right now, or null when Private DNS is off,
   * automatic, or there is no network. Needs Android 9 (API 28).
   */
  fun privateDnsHost(context: Context): String? {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      return try {
        val network = cm.activeNetwork ?: return null
        cm.getLinkProperties(network)?.privateDnsServerName?.lowercase()
      } catch (e: RuntimeException) {
        null
      }
    }
    return null
  }

  fun familyDnsActive(context: Context): Boolean = privateDnsHost(context) == AdultContent.FAMILY_DNS

  // All rules

  /** Keys of the site and keyword rules that match a browser's address-bar text. */
  fun matchAddress(context: Context, text: String): List<String> {
    val result = mutableListOf<String>()
    val host = hostOf(text)
    if (host != null) {
      for (site in blockedSites(context)) {
        if (host == site || host.endsWith(".$site")) result.add(siteKey(site))
      }
    }
    // Search words appear in the address as "q=two+words" or "two%20words".
    val decoded = Uri.decode(text.replace('+', ' ')).lowercase().replace(SPACES, " ")
    for (keyword in blockedKeywords(context)) {
      if (decoded.contains(keyword)) result.add(keywordKey(keyword))
    }
    if (adultFilterOn(context) && AdultContent.matches(host, decoded)) result.add(ADULT)
    return result
  }

  fun hasAnyRule(context: Context): Boolean =
    blockedPackages(context).isNotEmpty() ||
      blockedSites(context).isNotEmpty() ||
      blockedKeywords(context).isNotEmpty() ||
      adultFilterOn(context)

  fun exists(context: Context, key: String): Boolean = when {
    key == GUARD -> hasAnyRule(context)
    key == ADULT -> adultFilterOn(context)
    key.startsWith(SITE) -> key.removePrefix(SITE) in blockedSites(context)
    key.startsWith(KEYWORD) -> key.removePrefix(KEYWORD) in blockedKeywords(context)
    else -> key in blockedPackages(context)
  }

  /** Removes a rule. The guard can't be removed; it ends when the other rules are gone. */
  fun remove(context: Context, key: String) {
    when {
      key == GUARD -> return
      key == ADULT -> setAdultFilter(context, false)
      key.startsWith(SITE) -> update(context, KEY_SITES, key.removePrefix(SITE), false, key)
      key.startsWith(KEYWORD) -> update(context, KEY_KEYWORDS, key.removePrefix(KEYWORD), false, key)
      else -> setBlocked(context, key, false)
    }
  }

  fun isApp(key: String) = key != GUARD && key != ADULT && ':' !in key

  /** A short name for the block screen and the challenge. */
  fun describe(context: Context, key: String): String = when {
    key == GUARD -> "Focus Blocker settings"
    key == ADULT -> "Adult content"
    key.startsWith(SITE) -> key.removePrefix(SITE)
    key.startsWith(KEYWORD) -> "\u201C${key.removePrefix(KEYWORD)}\u201D"
    else -> context.appLabel(key)
  }

  /** What kind of rule it is, for the block screen. */
  fun kind(key: String): String = when {
    key == GUARD -> "Protected while anything is blocked"
    key == ADULT -> "Adult content filter"
    key.startsWith(SITE) -> "Blocked site"
    key.startsWith(KEYWORD) -> "Blocked keyword"
    else -> "Blocked app"
  }

  fun unlockedUntil(context: Context, key: String): Long =
    prefs(context).getLong(UNLOCK_PREFIX + key, 0L)

  fun unlock(context: Context, key: String) {
    prefs(context).edit().putLong(UNLOCK_PREFIX + key, now() + UNLOCK_MS).apply()
  }

  /** True when the rule exists and is not temporarily unlocked. */
  fun isLocked(context: Context, key: String): Boolean =
    exists(context, key) && now() >= unlockedUntil(context, key)

  fun cooldownRemaining(context: Context): Long =
    (prefs(context).getLong(KEY_COOLDOWN_UNTIL, 0L) - now()).coerceAtLeast(0L)

  fun startCooldown(context: Context) {
    prefs(context).edit().putLong(KEY_COOLDOWN_UNTIL, now() + COOLDOWN_MS).apply()
  }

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
