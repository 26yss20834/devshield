package com.example.data

import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDao
import com.example.data.local.BrowserPreferences
import com.example.data.local.CustomFilterRuleEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.WhitelistedSiteEntity
import kotlinx.coroutines.flow.Flow

class BrowserRepository(
    private val dao: BrowserDao,
    private val preferences: BrowserPreferences,
) {
    val bookmarks: Flow<List<BookmarkEntity>> = dao.observeBookmarks()
    val history: Flow<List<HistoryEntity>> = dao.observeHistory()
    val customRules: Flow<List<CustomFilterRuleEntity>> = dao.observeCustomRules()
    val whitelistedSites: Flow<List<WhitelistedSiteEntity>> = dao.observeWhitelistedSites()
    val prefs: Flow<BrowserPreferencesState> = preferences.stateFlow

    suspend fun addBookmark(title: String, url: String) {
        dao.insertBookmark(BookmarkEntity(title = title.ifBlank { url }, url = url))
    }

    suspend fun removeBookmark(url: String) = dao.deleteBookmarkByUrl(url)

    suspend fun addHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return
        dao.insertHistory(HistoryEntity(title = title.ifBlank { url }, url = url))
    }

    suspend fun removeHistoryItem(id: Long) = dao.deleteHistoryById(id)
    suspend fun clearHistory() = dao.clearHistory()

    suspend fun addCustomRule(pattern: String, isAllowRule: Boolean) {
        val cleaned = pattern.trim().lowercase()
        if (cleaned.isEmpty()) return
        dao.insertCustomRule(
            CustomFilterRuleEntity(
                pattern = cleaned,
                isAllowRule = isAllowRule,
                categoryName = if (isAllowRule) "ALLOW" else BlockCategory.CUSTOM.name,
                isEnabled = true,
            ),
        )
    }

    suspend fun setCustomRuleEnabled(id: Long, enabled: Boolean) = dao.setCustomRuleEnabled(id, enabled)
    suspend fun deleteCustomRule(id: Long) = dao.deleteCustomRuleById(id)

    suspend fun toggleWhitelist(domain: String, whitelist: Boolean) {
        val normalized = domain.trim().lowercase().removePrefix("www.")
        if (normalized.isEmpty()) return
        if (whitelist) {
            dao.insertWhitelistedSite(WhitelistedSiteEntity(domain = normalized))
        } else {
            dao.deleteWhitelistedSite(normalized)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setSearchEngine(engine: SearchEngine) = preferences.setSearchEngine(engine)
    suspend fun setUserAgentPreset(preset: UserAgentPreset) = preferences.setUserAgentPreset(preset)
    suspend fun setDesktopMode(enabled: Boolean) = preferences.setDesktopMode(enabled)
    suspend fun setAdBlockEnabled(enabled: Boolean) = preferences.setAdBlockEnabled(enabled)
    suspend fun setDevModeEnabled(enabled: Boolean) = preferences.setDevModeEnabled(enabled)
    suspend fun setAdBlockMode(mode: AdBlockMode) = preferences.setAdBlockMode(mode)
    suspend fun setCosmeticFilter(enabled: Boolean) = preferences.setCosmeticFilter(enabled)
    suspend fun setJavascriptEnabled(enabled: Boolean) = preferences.setJavascriptEnabled(enabled)
    suspend fun setDockMode(mode: DevToolsDockMode) = preferences.setDockMode(mode)
    suspend fun setConsolePreserveLog(enabled: Boolean) = preferences.setConsolePreserveLog(enabled)
    suspend fun setNetworkPreserveLog(enabled: Boolean) = preferences.setNetworkPreserveLog(enabled)
    suspend fun setDisableCache(enabled: Boolean) = preferences.setDisableCache(enabled)
    suspend fun setTorEnabled(enabled: Boolean) = preferences.setTorEnabled(enabled)
    suspend fun setTorEngineMode(mode: TorEngineMode) = preferences.setTorEngineMode(mode)
    suspend fun setTorProxyConfig(protocol: TorProxyProtocol, host: String, port: Int) =
        preferences.setTorProxyConfig(protocol, host, port)
}
