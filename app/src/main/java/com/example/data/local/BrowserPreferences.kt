package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.AdBlockMode
import com.example.data.BrowserPreferencesState
import com.example.data.DevToolsDockMode
import com.example.data.SearchEngine
import com.example.data.ThemeMode
import com.example.data.TorEngineMode
import com.example.data.TorProxyProtocol
import com.example.data.UserAgentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.devShieldPrefs: DataStore<Preferences> by preferencesDataStore(name = "devshield_prefs")

class BrowserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val USER_AGENT_PRESET = stringPreferencesKey("user_agent_preset")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val DEV_MODE_ENABLED = booleanPreferencesKey("dev_mode_enabled")
        val ADBLOCK_MODE = stringPreferencesKey("adblock_mode")
        val COSMETIC_FILTER = booleanPreferencesKey("cosmetic_filter")
        val JS_ENABLED = booleanPreferencesKey("js_enabled")
        val DOCK_MODE = stringPreferencesKey("devtools_dock_mode")
        val CONSOLE_PRESERVE = booleanPreferencesKey("console_preserve_log")
        val NETWORK_PRESERVE = booleanPreferencesKey("network_preserve_log")
        val DISABLE_CACHE = booleanPreferencesKey("disable_cache")
        val TOR_ENABLED = booleanPreferencesKey("tor_enabled")
        val TOR_ENGINE_MODE = stringPreferencesKey("tor_engine_mode")
        val TOR_PROXY_PROTOCOL = stringPreferencesKey("tor_proxy_protocol")
        val TOR_PROXY_HOST = stringPreferencesKey("tor_proxy_host")
        val TOR_PROXY_PORT = intPreferencesKey("tor_proxy_port")
    }

    val stateFlow: Flow<BrowserPreferencesState> = context.devShieldPrefs.data.map { prefs ->
        BrowserPreferencesState(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "") }
                .getOrDefault(ThemeMode.SYSTEM),
            searchEngine = runCatching { SearchEngine.valueOf(prefs[Keys.SEARCH_ENGINE] ?: "") }
                .getOrDefault(SearchEngine.GOOGLE),
            userAgentPreset = runCatching { UserAgentPreset.valueOf(prefs[Keys.USER_AGENT_PRESET] ?: "") }
                .getOrDefault(UserAgentPreset.MOBILE_CHROME),
            desktopMode = prefs[Keys.DESKTOP_MODE] ?: false,
            adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
            devModeEnabled = prefs[Keys.DEV_MODE_ENABLED] ?: true,
            adBlockMode = when (val raw = prefs[Keys.ADBLOCK_MODE] ?: "") {
                "MAX" -> AdBlockMode.ULTRA
                else -> runCatching { AdBlockMode.valueOf(raw) }.getOrDefault(AdBlockMode.BALANCED)
            },
            cosmeticFilterEnabled = prefs[Keys.COSMETIC_FILTER] ?: true,
            javascriptEnabled = prefs[Keys.JS_ENABLED] ?: true,
            devToolsDockMode = runCatching { DevToolsDockMode.valueOf(prefs[Keys.DOCK_MODE] ?: "") }
                .getOrDefault(DevToolsDockMode.BOTTOM),
            consolePreserveLog = prefs[Keys.CONSOLE_PRESERVE] ?: false,
            networkPreserveLog = prefs[Keys.NETWORK_PRESERVE] ?: false,
            disableCache = prefs[Keys.DISABLE_CACHE] ?: false,
            torEnabled = prefs[Keys.TOR_ENABLED] ?: false,
            torEngineMode = runCatching { TorEngineMode.valueOf(prefs[Keys.TOR_ENGINE_MODE] ?: "") }
                .getOrDefault(TorEngineMode.BUILTIN),
            torProxyProtocol = runCatching { TorProxyProtocol.valueOf(prefs[Keys.TOR_PROXY_PROTOCOL] ?: "") }
                .getOrDefault(TorProxyProtocol.SOCKS5),
            torProxyHost = prefs[Keys.TOR_PROXY_HOST]?.takeIf { it.isNotBlank() } ?: "127.0.0.1",
            torProxyPort = prefs[Keys.TOR_PROXY_PORT]?.takeIf { it in 1..65535 } ?: 9050,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setSearchEngine(engine: SearchEngine) = update { it[Keys.SEARCH_ENGINE] = engine.name }
    suspend fun setUserAgentPreset(preset: UserAgentPreset) = update { it[Keys.USER_AGENT_PRESET] = preset.name }
    suspend fun setDesktopMode(enabled: Boolean) = update { it[Keys.DESKTOP_MODE] = enabled }
    suspend fun setAdBlockEnabled(enabled: Boolean) = update { it[Keys.ADBLOCK_ENABLED] = enabled }
    suspend fun setDevModeEnabled(enabled: Boolean) = update { it[Keys.DEV_MODE_ENABLED] = enabled }
    suspend fun setAdBlockMode(mode: AdBlockMode) = update { it[Keys.ADBLOCK_MODE] = mode.name }
    suspend fun setCosmeticFilter(enabled: Boolean) = update { it[Keys.COSMETIC_FILTER] = enabled }
    suspend fun setJavascriptEnabled(enabled: Boolean) = update { it[Keys.JS_ENABLED] = enabled }
    suspend fun setDockMode(mode: DevToolsDockMode) = update { it[Keys.DOCK_MODE] = mode.name }
    suspend fun setConsolePreserveLog(enabled: Boolean) = update { it[Keys.CONSOLE_PRESERVE] = enabled }
    suspend fun setNetworkPreserveLog(enabled: Boolean) = update { it[Keys.NETWORK_PRESERVE] = enabled }
    suspend fun setDisableCache(enabled: Boolean) = update { it[Keys.DISABLE_CACHE] = enabled }
    suspend fun setTorEnabled(enabled: Boolean) = update { it[Keys.TOR_ENABLED] = enabled }
    suspend fun setTorEngineMode(mode: TorEngineMode) = update { it[Keys.TOR_ENGINE_MODE] = mode.name }
    suspend fun setTorProxyConfig(protocol: TorProxyProtocol, host: String, port: Int) = update {
        it[Keys.TOR_PROXY_PROTOCOL] = protocol.name
        it[Keys.TOR_PROXY_HOST] = host.trim().ifBlank { "127.0.0.1" }
        it[Keys.TOR_PROXY_PORT] = port.coerceIn(1, 65535)
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.devShieldPrefs.edit(block)
    }
}
