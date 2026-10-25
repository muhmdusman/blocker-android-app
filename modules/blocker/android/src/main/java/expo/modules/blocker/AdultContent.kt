package expo.modules.blocker

/**
 * The built-in adult content list, used while the adult filter ([Rules.ADULT]) is on.
 * It is matched against browser address-bar text only, like the user's own sites and keywords.
 * Private DNS (Cloudflare for Families) covers adult sites in every other app.
 */
internal object AdultContent {
  /** Cloudflare for Families: blocks malware and adult content. */
  const val FAMILY_DNS = "family.cloudflare-dns.com"

  // Major adult sites. Subdomains match too. Sites with "porn" in the name are caught by
  // the keyword list anyway.
  private val domains = setOf(
    "xvideos.com", "xnxx.com", "xhamster.com", "xhamster.desi", "redtube.com", "youporn.com",
    "spankbang.com", "eporner.com", "tube8.com", "beeg.com", "motherless.com", "txxx.com",
    "hqporner.com", "porntrex.com", "daftsex.com", "thisvid.com", "heavy-r.com", "ixxx.com",
    "onlyfans.com", "fansly.com", "chaturbate.com", "stripchat.com", "bongacams.com",
    "livejasmin.com", "cam4.com", "myfreecams.com", "camsoda.com", "brazzers.com",
    "realitykings.com", "bangbros.com", "nhentai.net", "e-hentai.org", "exhentai.org",
    "hanime.tv", "rule34.xxx", "rule34.paheal.net", "gelbooru.com", "f95zone.to",
    "literotica.com", "erome.com", "imagefap.com", "sxyprn.com", "manyvids.com", "clips4sale.com"
  )

  // Top-level domains that are only used for adult sites.
  private val tlds = setOf("xxx", "porn", "adult", "sex", "sexy")

  // Explicit words, matched anywhere in the address (so web searches for them are caught).
  // Chosen to avoid matches inside normal words: no "sex" (Sussex, Essex), "anal" (analysis)
  // or "orgy" (Georgy).
  private val keywords = listOf(
    "porn", "xxx", "hentai", "nsfw", "xvideo", "xnxx", "xhamster", "onlyfans", "nude", "nudes",
    "milf", "blowjob", "handjob", "boobs", "tits ", "pussy", "dick pic", "cumshot",
    "creampie", "gangbang", "threesome", "erotic", "camgirl", "cam girl", "fetish",
    "bdsm", "incest", "stepsis", "step sis", "rule34", "rule 34", "sex video", "sex tape",
    "sex chat", "sexvideo", "free sex", "sexy video", "strip club", "striptease",
    "escort service", "call girl", "jerk off", "masturbat", "playboy", "chudai", "desi sex"
  )

  fun matches(host: String?, decodedAddress: String): Boolean {
    if (host != null) {
      if (host.substringAfterLast('.') in tlds) return true
      if (domains.any { host == it || host.endsWith(".$it") }) return true
    }
    // A trailing space lets "tits " match "tits video" without matching "titsworth".
    val text = "$decodedAddress "
    return keywords.any { text.contains(it) }
  }
}
