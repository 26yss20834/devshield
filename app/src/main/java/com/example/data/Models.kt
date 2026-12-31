package com.example.data

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    SYSTEM("시스템 자동"),
    LIGHT("라이트"),
    DARK("다크"),
}

enum class SearchEngine(val label: String, val queryPrefix: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    NAVER("Naver", "https://search.naver.com/search.naver?query="),
}

enum class UserAgentPreset(val label: String, val userAgent: String?) {
    MOBILE_CHROME(
        "Mobile Chrome",
        null, // use system WebView UA
    ),
    DESKTOP_CHROME(
        "Desktop Chrome",
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    ),
    SAFARI_IOS(
        "Safari iOS",
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1",
    ),
    FIREFOX_DESKTOP(
        "Firefox PC",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:132.0) Gecko/20100101 Firefox/132.0",
    ),
}

enum class AdBlockMode(val label: String, val description: String) {
    BASIC("기본", "핵심 광고 도메인·팝업만 차단 (호환성 최우선)"),
    BALANCED("균형", "배너·팝업·광고 경로 및 요소 숨김 차단 (권장)"),
    STRICT("엄격", "광고·트래커·분석 스크립트 및 서드파티 쿠키 차단"),
    ULTRA("최강", "서드파티 스크립트·XHR·미디어·추적 픽셀까지 강력 차단"),
}

enum class TorProxyProtocol(val label: String, val scheme: String, val defaultPort: Int) {
    SOCKS5("SOCKS5", "socks5", 9050),
    HTTP("HTTP", "http", 8118),
}

enum class TorEngineMode(val label: String, val description: String) {
    BUILTIN("내장 Tor (자동)", "앱에 내장된 Tor 데몬으로 Orbot 없이 실제 IP를 변경합니다"),
    EXTERNAL_PROXY("외부 프록시", "Orbot 또는 직접 설정한 SOCKS5/HTTP 프록시를 사용합니다"),
}

enum class TorStatus(val label: String) {
    OFF("꺼짐"),
    CONNECTING("Tor 연결 중"),
    CONNECTED("연결됨"),
    PROXY_UNREACHABLE("프록시 미감지"),
    UNSUPPORTED("미지원 기기"),
}

@Immutable
data class TorExitInfo(
    val ip: String = "",
    val isTor: Boolean = false,
    val checkedAtMs: Long = 0L,
    val error: String? = null,
)

enum class BlockCategory(val label: String) {
    AD("광고"),
    TRACKER("트래커"),
    POPUP("팝업"),
    COSMETIC("요소 숨김"),
    CUSTOM("사용자 규칙"),
    THIRD_PARTY("서드파티"),
}

enum class DevToolsTab(val label: String) {
    ELEMENTS("Elements"),
    CONSOLE("Console"),
    NETWORK("Network"),
    APPLICATION("Application"),
    ADBLOCK("AdBlock"),
}

enum class DevToolsDockMode(val label: String) {
    BOTTOM("하단 도킹"),
    RIGHT("우측 도킹"),
    FULLSCREEN("전체화면"),
}

enum class ConsoleLevel(val label: String) {
    VERBOSE("Verbose"),
    INFO("Info"),
    WARN("Warnings"),
    ERROR("Errors"),
    COMMAND("Command"),
    RESULT("Result"),
}

enum class ConsoleFilterPreset(val label: String) {
    ALL("All levels"),
    ERROR("Errors"),
    WARN("Warnings"),
    INFO("Info"),
    VERBOSE("Verbose"),
}

@Immutable
data class ConsoleEntry(
    val id: Long,
    val level: ConsoleLevel,
    val message: String,
    val source: String = "",
    val lineNumber: Int = 0,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class NetworkResourceType(val label: String) {
    DOC("Doc"),
    XHR("Fetch/XHR"),
    SCRIPT("JS"),
    CSS("CSS"),
    IMG("Img"),
    MEDIA("Media"),
    FONT("Font"),
    OTHER("Other"),
}

enum class NetworkFilterChip(val label: String) {
    ALL("All"),
    XHR("Fetch/XHR"),
    JS("JS"),
    CSS("CSS"),
    IMG("Img"),
    DOC("Doc"),
    BLOCKED("Blocked"),
}

@Immutable
data class NetworkEntry(
    val id: Long,
    val url: String,
    val name: String,
    val domain: String,
    val method: String = "GET",
    val resourceType: NetworkResourceType = NetworkResourceType.OTHER,
    val statusCode: Int = 200,
    val statusText: String = "OK",
    val startOffsetMs: Long = 0L,
    val durationMs: Long = 0L,
    val sizeBytes: Long = -1L,
    val isBlocked: Boolean = false,
    val blockReason: String = "",
    val blockCategory: BlockCategory? = null,
    val requestHeaders: Map<String, String> = emptyMap(),
    val responseHeaders: Map<String, String> = emptyMap(),
    val requestPayload: String = "",
    val responsePreview: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

@Immutable
data class DomNode(
    val path: String,
    val tag: String,
    val idAttr: String = "",
    val classAttr: String = "",
    val textPreview: String = "",
    val attrs: Map<String, String> = emptyMap(),
    val depth: Int = 0,
    val hasChildren: Boolean = false,
    val isExpanded: Boolean = true,
)

@Immutable
data class BoxModelValues(
    val width: Int = 0,
    val height: Int = 0,
    val marginTop: Int = 0,
    val marginRight: Int = 0,
    val marginBottom: Int = 0,
    val marginLeft: Int = 0,
    val borderTop: Int = 0,
    val borderRight: Int = 0,
    val borderBottom: Int = 0,
    val borderLeft: Int = 0,
    val paddingTop: Int = 0,
    val paddingRight: Int = 0,
    val paddingBottom: Int = 0,
    val paddingLeft: Int = 0,
)

@Immutable
data class SelectedDomDetail(
    val selector: String = "",
    val tag: String = "",
    val outerHtml: String = "",
    val inlineStyles: Map<String, String> = emptyMap(),
    val computedStyles: Map<String, String> = emptyMap(),
    val attributes: Map<String, String> = emptyMap(),
    val boxModel: BoxModelValues = BoxModelValues(),
)

enum class StorageScope(val label: String) {
    LOCAL("Local Storage"),
    SESSION("Session Storage"),
    COOKIES("Cookies"),
}

@Immutable
data class StorageEntry(
    val key: String,
    val value: String,
    val scope: StorageScope,
)

@Immutable
data class TabState(
    val id: String,
    val url: String = "",
    val title: String = "새 탭",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecret: Boolean = false,
    val isStartPage: Boolean = true,
    val blockedCount: Int = 0,
    val cosmeticHiddenCount: Int = 0,
    val popupBlockedCount: Int = 0,
    val pageError: String? = null,
    val faviconChar: String = "D",
)

@Immutable
data class SpeedDialItem(
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String,
    val isLocalLab: Boolean = false,
)

data class BrowserPreferencesState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val userAgentPreset: UserAgentPreset = UserAgentPreset.MOBILE_CHROME,
    val desktopMode: Boolean = false,
    val adBlockEnabled: Boolean = true,
    val devModeEnabled: Boolean = true,
    val adBlockMode: AdBlockMode = AdBlockMode.BALANCED,
    val cosmeticFilterEnabled: Boolean = true,
    val javascriptEnabled: Boolean = true,
    val devToolsDockMode: DevToolsDockMode = DevToolsDockMode.BOTTOM,
    val consolePreserveLog: Boolean = false,
    val networkPreserveLog: Boolean = false,
    val disableCache: Boolean = false,
    val torEnabled: Boolean = false,
    val torEngineMode: TorEngineMode = TorEngineMode.BUILTIN,
    val torProxyProtocol: TorProxyProtocol = TorProxyProtocol.SOCKS5,
    val torProxyHost: String = "127.0.0.1",
    val torProxyPort: Int = 9050,
)

data class AdBlockDecision(
    val blocked: Boolean,
    val reason: String = "",
    val category: BlockCategory? = null,
)

enum class JsDialogType {
    ALERT,
    CONFIRM,
    PROMPT,
    BEFORE_UNLOAD,
}

@Immutable
data class JsDialogRequest(
    val id: Long,
    val tabId: String,
    val type: JsDialogType,
    val originDomain: String,
    val message: String,
    val defaultValue: String = "",
    val showPreventMoreCheckbox: Boolean = false,
)
