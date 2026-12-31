package com.example.engine

import android.net.Uri
import com.example.data.SearchEngine

object UrlUtils {
    const val LAB_URL = "https://devshield.local/lab"
    const val START_PAGE_URL = "about:devshield"

    fun resolveInput(raw: String, searchEngine: SearchEngine): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return START_PAGE_URL
        if (trimmed.equals("devshield://lab", ignoreCase = true) ||
            trimmed.equals("lab", ignoreCase = true) ||
            trimmed.startsWith(LAB_URL)
        ) {
            return LAB_URL
        }
        if (trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("about:") ||
            trimmed.startsWith("data:")
        ) {
            return trimmed
        }
        val looksLikeUrl = !trimmed.contains(' ') && (
            trimmed.contains('.') ||
                trimmed.startsWith("localhost") ||
                trimmed.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}(:\d+)?(/.*)?$"""))
            )
        return if (looksLikeUrl) {
            val hostPart = trimmed.substringBefore('/')
            if (trimmed.startsWith("localhost") ||
                trimmed.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}.*""")) ||
                hostPart.endsWith(".onion", ignoreCase = true)
            ) {
                "http://$trimmed"
            } else {
                "https://$trimmed"
            }
        } else {
            searchEngine.queryPrefix + Uri.encode(trimmed)
        }
    }

    fun isOnion(url: String): Boolean =
        extractDomain(url).endsWith(".onion", ignoreCase = true)

    fun extractDomain(url: String): String {
        if (url.isBlank() || url.startsWith("about:")) return ""
        return try {
            Uri.parse(url).host?.removePrefix("www.").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun extractFileName(url: String): String {
        return try {
            val uri = Uri.parse(url)
            val seg = uri.lastPathSegment
            if (!seg.isNullOrBlank()) {
                val query = uri.query?.takeIf { it.isNotBlank() }?.let { "?${it.take(28)}" }.orEmpty()
                "$seg$query"
            } else {
                uri.host ?: url.take(40)
            }
        } catch (_: Exception) {
            url.take(40)
        }
    }

    fun isSecure(url: String): Boolean = url.startsWith("https://")
}
