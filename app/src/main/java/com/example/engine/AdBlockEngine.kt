package com.example.engine

import android.net.Uri
import com.example.data.AdBlockDecision
import com.example.data.AdBlockMode
import com.example.data.BlockCategory
import com.example.data.NetworkResourceType
import com.example.data.local.CustomFilterRuleEntity
import java.util.Locale

class AdBlockEngine {

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var mode: AdBlockMode = AdBlockMode.BALANCED

    @Volatile
    var cosmeticFilterEnabled: Boolean = true

    @Volatile
    private var whitelistedDomains: Set<String> = emptySet()

    @Volatile
    private var customBlockPatterns: List<String> = emptyList()

    @Volatile
    private var customAllowPatterns: List<String> = emptyList()

    fun updateWhitelist(domains: Set<String>) {
        whitelistedDomains = domains.map { normalizeHost(it) }.toSet()
    }

    fun updateCustomRules(rules: List<CustomFilterRuleEntity>) {
        val enabled = rules.filter { it.isEnabled }
        customBlockPatterns = enabled.filter { !it.isAllowRule }.map { it.pattern.trim().lowercase(Locale.ROOT) }
        customAllowPatterns = enabled.filter { it.isAllowRule }.map { it.pattern.trim().lowercase(Locale.ROOT) }
    }

    fun isSiteWhitelisted(pageUrl: String): Boolean {
        val host = extractHost(pageUrl) ?: return false
        return matchesDomainSet(host, whitelistedDomains)
    }

    fun evaluateRequest(
        requestUrl: String,
        pageUrl: String,
        resourceType: NetworkResourceType,
        isMainFrame: Boolean,
    ): AdBlockDecision {
        if (!enabled) return AdBlockDecision(blocked = false)
        if (isMainFrame) return AdBlockDecision(blocked = false)
        if (requestUrl.startsWith("data:") || requestUrl.startsWith("blob:") || requestUrl.startsWith("about:")) {
            return AdBlockDecision(blocked = false)
        }
        if (isSiteWhitelisted(pageUrl)) {
            return AdBlockDecision(blocked = false)
        }

        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        val reqHost = extractHost(requestUrl) ?: return AdBlockDecision(blocked = false)
        val pageHost = extractHost(pageUrl)

        // Custom allow rules always win
        if (customAllowPatterns.any { lowerUrl.contains(it) || reqHost == it || reqHost.endsWith(".$it") }) {
            return AdBlockDecision(blocked = false)
        }

        // Custom block rules
        val matchedCustom = customBlockPatterns.firstOrNull {
            lowerUrl.contains(it) || reqHost == it || reqHost.endsWith(".$it")
        }
        if (matchedCustom != null) {
            return AdBlockDecision(
                blocked = true,
                reason = "custom:$matchedCustom",
                category = BlockCategory.CUSTOM,
            )
        }

        // BASIC mode blocks core ad/popup domains and explicit popup URL patterns for maximum compatibility
        if (mode == AdBlockMode.BASIC) {
            val matchedCore = findMatchingDomain(reqHost, CORE_AD_DOMAINS)
            if (matchedCore != null) {
                return AdBlockDecision(
                    blocked = true,
                    reason = "core-ad:$matchedCore",
                    category = if (matchedCore.contains("pop")) BlockCategory.POPUP else BlockCategory.AD,
                )
            }
            val matchedPop = POPUP_URL_PATTERNS.firstOrNull { lowerUrl.contains(it) }
            if (matchedPop != null) {
                return AdBlockDecision(
                    blocked = true,
                    reason = "popup:$matchedPop",
                    category = BlockCategory.POPUP,
                )
            }
            return AdBlockDecision(blocked = false)
        }

        // BALANCED, STRICT, ULTRA block full ad domain list (including Korean ad networks)
        val matchedAdDomain = findMatchingDomain(reqHost, AD_DOMAINS)
        if (matchedAdDomain != null) {
            return AdBlockDecision(
                blocked = true,
                reason = "ad-domain:$matchedAdDomain",
                category = BlockCategory.AD,
            )
        }

        // Balanced+ blocks high-confidence banner & popup URL signatures
        val matchedAdPath = AD_URL_PATTERNS.firstOrNull { lowerUrl.contains(it) }
        if (matchedAdPath != null) {
            val category = if (matchedAdPath.contains("pop")) BlockCategory.POPUP else BlockCategory.AD
            return AdBlockDecision(
                blocked = true,
                reason = "ad-pattern:$matchedAdPath",
                category = category,
            )
        }

        // STRICT & ULTRA block trackers and telemetry
        if (mode == AdBlockMode.STRICT || mode == AdBlockMode.ULTRA) {
            val matchedTrackerDomain = findMatchingDomain(reqHost, TRACKER_DOMAINS)
            if (matchedTrackerDomain != null) {
                return AdBlockDecision(
                    blocked = true,
                    reason = "tracker:$matchedTrackerDomain",
                    category = BlockCategory.TRACKER,
                )
            }
            val matchedTrackerPath = TRACKER_URL_PATTERNS.firstOrNull { lowerUrl.contains(it) }
            if (matchedTrackerPath != null) {
                return AdBlockDecision(
                    blocked = true,
                    reason = "tracker-path:$matchedTrackerPath",
                    category = BlockCategory.TRACKER,
                )
            }
        }

        // ULTRA mode aggressively blocks third-party scripts, XHR, media, and tracking pixel images
        if (mode == AdBlockMode.ULTRA && pageHost != null && pageHost.isNotEmpty()) {
            val isThirdParty = !isSameSite(reqHost, pageHost)
            val isHighRiskType = resourceType == NetworkResourceType.SCRIPT ||
                resourceType == NetworkResourceType.XHR ||
                resourceType == NetworkResourceType.MEDIA
            val isTrackingPixel = resourceType == NetworkResourceType.IMG &&
                (lowerUrl.contains("pixel") || lowerUrl.contains("track") || lowerUrl.contains("beacon") || lowerUrl.contains("1x1"))
            if (isThirdParty && (isHighRiskType || isTrackingPixel)) {
                return AdBlockDecision(
                    blocked = true,
                    reason = if (isTrackingPixel) "3p-pixel:$reqHost" else "3p-ultra:$reqHost",
                    category = if (isTrackingPixel) BlockCategory.TRACKER else BlockCategory.THIRD_PARTY,
                )
            }
        }

        return AdBlockDecision(blocked = false)
    }

    fun getCosmeticCss(pageUrl: String): String? {
        if (!enabled || !cosmeticFilterEnabled || mode == AdBlockMode.BASIC || isSiteWhitelisted(pageUrl)) return null
        val selectors = if (mode == AdBlockMode.ULTRA) {
            COSMETIC_SELECTORS + ULTRA_COSMETIC_SELECTORS
        } else {
            COSMETIC_SELECTORS
        }
        return selectors.joinToString(",") +
            " { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; overflow: hidden !important; }"
    }

    fun getCosmeticSelectors(): List<String> = COSMETIC_SELECTORS

    fun inferResourceType(url: String, acceptHeader: String?): NetworkResourceType {
        val clean = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        val accept = acceptHeader?.lowercase(Locale.ROOT).orEmpty()
        return when {
            accept.contains("text/html") -> NetworkResourceType.DOC
            clean.endsWith(".js") || clean.endsWith(".mjs") || accept.contains("javascript") -> NetworkResourceType.SCRIPT
            clean.endsWith(".css") || accept.contains("text/css") -> NetworkResourceType.CSS
            clean.endsWith(".png") || clean.endsWith(".jpg") || clean.endsWith(".jpeg") ||
                clean.endsWith(".webp") || clean.endsWith(".gif") || clean.endsWith(".svg") ||
                clean.endsWith(".ico") || accept.startsWith("image/") -> NetworkResourceType.IMG
            clean.endsWith(".woff") || clean.endsWith(".woff2") || clean.endsWith(".ttf") ||
                clean.endsWith(".otf") -> NetworkResourceType.FONT
            clean.endsWith(".mp4") || clean.endsWith(".webm") || clean.endsWith(".mp3") ||
                clean.endsWith(".m3u8") -> NetworkResourceType.MEDIA
            clean.endsWith(".json") || accept.contains("application/json") ||
                clean.contains("/api/") || clean.contains("/graphql") -> NetworkResourceType.XHR
            else -> NetworkResourceType.OTHER
        }
    }

    private fun extractHost(url: String): String? {
        return try {
            val host = Uri.parse(url).host ?: return null
            normalizeHost(host)
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeHost(host: String): String =
        host.trim().lowercase(Locale.ROOT).removePrefix("www.")

    private fun matchesDomainSet(host: String, set: Set<String>): Boolean {
        return findMatchingDomain(host, set) != null
    }

    private fun findMatchingDomain(host: String, set: Set<String>): String? {
        if (host in set) return host
        var current = host
        while (current.contains('.')) {
            current = current.substringAfter('.')
            if (current in set) return current
        }
        return null
    }

    private fun isSameSite(a: String, b: String): Boolean {
        if (a == b) return true
        val rootA = a.split('.').takeLast(2).joinToString(".")
        val rootB = b.split('.').takeLast(2).joinToString(".")
        return rootA == rootB
    }

    companion object {
        // Core domains blocked even in BASIC mode (maximum site compatibility)
        val CORE_AD_DOMAINS = setOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "adsterra.com",
            "adnxs.com",
            "criteo.com",
            "taboola.com",
            "outbrain.com",
            "ad.naver.com",
            "adfit.kakao.com",
            "ads.coupang.com",
        )

        val POPUP_URL_PATTERNS = listOf(
            "/popunder",
            "/popup-ad",
            "/pop_ad",
        )

        val AD_DOMAINS = setOf(
            // Global ad networks
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "ads.youtube.com",
            "amazon-adsystem.com",
            "criteo.com",
            "criteo.net",
            "taboola.com",
            "outbrain.com",
            "pubmatic.com",
            "rubiconproject.com",
            "openx.net",
            "adnxs.com",
            "media.net",
            "moatads.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "adsterra.com",
            "mgid.com",
            "revcontent.com",
            "teads.tv",
            "adsafeprotected.com",
            "casalemedia.com",
            "smartadserver.com",
            "bidswitch.net",
            "ads.twitter.com",
            "ads.linkedin.com",
            "ads.tiktok.com",
            "unityads.unity3d.com",
            "applovin.com",
            "adcolony.com",
            "vungle.com",
            "inmobi.com",
            // Korean ad networks & affiliate banners
            "ad.naver.com",
            "adcr.naver.com",
            "siape.veta.naver.com",
            "t1.daumcdn.net",
            "display.ad.daum.net",
            "adfit.kakao.com",
            "ads.coupang.com",
            "link.coupang.com",
            "ad.dable.io",
            "api.dable.io",
            "static.dable.io",
            "ad.mediacategory.com",
            "ads.mobon.net",
            "mobwith.co.kr",
            "adplex.co.kr",
            "realclick.co.kr",
            "tag.widerplanet.com",
            "cdn.widerplanet.com",
            "ad.cauly.co.kr",
            "ad.buzzvil.com",
        )

        val TRACKER_DOMAINS = setOf(
            "google-analytics.com",
            "analytics.google.com",
            "googletagmanager.com",
            "hotjar.com",
            "clarity.ms",
            "mixpanel.com",
            "amplitude.com",
            "segment.io",
            "segment.com",
            "scorecardresearch.com",
            "quantserve.com",
            "connect.facebook.net",
            "pixel.facebook.com",
            "analytics.tiktok.com",
            "bat.bing.com",
            "wcs.naver.net",
            "log.naver.com",
            "stat.tiara.kakao.com",
            "sentry.io",
            "fullstory.com",
            "mouseflow.com",
            "newrelic.com",
            "nr-data.net",
        )

        val AD_URL_PATTERNS = listOf(
            "/pagead/",
            "/adsense/",
            "/adsbygoogle",
            "/adserver",
            "/banner_ad",
            "/ad_banner",
            "/popunder",
            "/popup-ad",
            "/pop_ad",
            "doubleclick.net",
            "googlesyndication",
            "/kas/static/ba.min.js",
            "/adfit",
            "/prebid",
        )

        val TRACKER_URL_PATTERNS = listOf(
            "/gtag/js",
            "/analytics.js",
            "/gtm.js",
            "/fbevents.js",
            "/collect?v=",
            "/pixel?",
            "/telemetry",
            "/beacon",
        )

        private val COSMETIC_SELECTORS = listOf(
            "ins.adsbygoogle",
            ".adsbygoogle",
            "[id^=\"div-gpt-ad\"]",
            "[id^=\"google_ads_iframe\"]",
            ".ad-banner",
            ".ad_banner",
            ".ad-container",
            ".ad-slot",
            ".ad-wrapper",
            ".sponsored-banner",
            ".taboola-widget",
            ".outbrain-widget",
            "div[data-ad-unit]",
            "div[data-ad-slot]",
            ".kakao_ad_area",
            ".coupang-ad",
            ".dable-widget",
            "aside[aria-label*=\"Advertisement\"]",
            ".devshield-demo-ad",
        )

        private val ULTRA_COSMETIC_SELECTORS = listOf(
            "iframe[src*=\"ads\"]",
            "iframe[src*=\"banner\"]",
            "iframe[id*=\"ad_\"]",
            "[class*=\"sticky-ad\"]",
            "[class*=\"floating-ad\"]",
            "[class*=\"interstitial-ad\"]",
            "[class*=\"popup-banner\"]",
            "[id*=\"ad-overlay\"]",
        )
    }
}
