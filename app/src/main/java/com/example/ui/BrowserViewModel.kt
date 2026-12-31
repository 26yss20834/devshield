package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Message
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdBlockMode
import com.example.data.BlockCategory
import com.example.data.BrowserPreferencesState
import com.example.data.BrowserRepository
import com.example.data.ConsoleEntry
import com.example.data.ConsoleFilterPreset
import com.example.data.ConsoleLevel
import com.example.data.DevToolsDockMode
import com.example.data.DevToolsTab
import com.example.data.DomNode
import com.example.data.JsDialogRequest
import com.example.data.JsDialogType
import com.example.data.NetworkEntry
import com.example.data.NetworkFilterChip
import com.example.data.SearchEngine
import com.example.data.SelectedDomDetail
import com.example.data.SpeedDialItem
import com.example.data.StorageEntry
import com.example.data.StorageScope
import com.example.data.TabState
import com.example.data.ThemeMode
import com.example.data.TorEngineMode
import com.example.data.TorExitInfo
import com.example.data.TorProxyProtocol
import com.example.data.TorStatus
import com.example.data.UserAgentPreset
import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserPreferences
import com.example.data.local.CustomFilterRuleEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.WhitelistedSiteEntity
import com.example.engine.AdBlockEngine
import com.example.engine.BuiltInTorEndpoint
import com.example.engine.BuiltInTorEngine
import com.example.engine.DevShieldBridge
import com.example.engine.DevShieldBridgeListener
import com.example.engine.DevToolsScripts
import com.example.engine.DEFAULT_GEMINI_MODELS
import com.example.engine.GameDebugPatch
import com.example.engine.GameSandboxHtml
import com.example.engine.GeminiDirectClient
import com.example.engine.GeminiKeyStore
import com.example.engine.GeminiKeyStoreSnapshot
import com.example.engine.GeminiKeyTestResult
import com.example.engine.GeminiModelOption
import com.example.engine.MAX_GEMINI_KEYS
import com.example.engine.QuizAiSolver
import com.example.engine.QuizDemoHtml
import com.example.engine.QuizPageScripts
import com.example.engine.TestLabHtml
import com.example.engine.TorProxyManager
import com.example.engine.UrlUtils
import com.example.engine.WebAiAssistant
import com.example.firebase.formatAiErrorWithAppCheckDiagnosis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

sealed interface QuizUiState {
    data object Idle : QuizUiState
    data object Scanning : QuizUiState
    data object Solving : QuizUiState
    data class Controlling(val statusText: String) : QuizUiState
    data class Solved(
        val question: String,
        val answerText: String,
        val explanation: String,
        val confidence: String,
        val didClick: Boolean,
    ) : QuizUiState
    data class Info(val message: String) : QuizUiState
    data class Error(val message: String) : QuizUiState
}

sealed interface SummaryUiState {
    data object Idle : SummaryUiState
    data object Loading : SummaryUiState
    data class Streaming(val text: String) : SummaryUiState
    data class Success(val text: String) : SummaryUiState
    data class Error(val message: String) : SummaryUiState
}

sealed interface GameDevUiState {
    data object Idle : GameDevUiState
    data object Inspecting : GameDevUiState
    data object Generating : GameDevUiState
    data class Ready(val patch: GameDebugPatch, val statusLabel: String) : GameDevUiState
    data class Error(val message: String) : GameDevUiState
}

private const val QUIZ_TAG = "DevShieldQuiz"

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BrowserRepository
    val adBlockEngine = AdBlockEngine()

    private val idGenerator = AtomicLong(1L)
    private val webViews = mutableMapOf<String, WebView>()
    private var networkSessionStartMs = System.currentTimeMillis()

    // Core Browser State
    private val initialTabId = UUID.randomUUID().toString()
    private val _tabs = MutableStateFlow(listOf(TabState(id = initialTabId)))
    val tabs: StateFlow<List<TabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTabId)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _isUrlFocused = MutableStateFlow(false)
    val isUrlFocused: StateFlow<Boolean> = _isUrlFocused.asStateFlow()

    // DevTools State
    private val _isDevToolsOpen = MutableStateFlow(false)
    val isDevToolsOpen: StateFlow<Boolean> = _isDevToolsOpen.asStateFlow()

    private val _activeDevToolsTab = MutableStateFlow(DevToolsTab.CONSOLE)
    val activeDevToolsTab: StateFlow<DevToolsTab> = _activeDevToolsTab.asStateFlow()

    private val _isInspectMode = MutableStateFlow(false)
    val isInspectMode: StateFlow<Boolean> = _isInspectMode.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<ConsoleEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleEntry>> = _consoleLogs.asStateFlow()

    private val _consoleFilterText = MutableStateFlow("")
    val consoleFilterText: StateFlow<String> = _consoleFilterText.asStateFlow()

    private val _consoleFilterPreset = MutableStateFlow(ConsoleFilterPreset.ALL)
    val consoleFilterPreset: StateFlow<ConsoleFilterPreset> = _consoleFilterPreset.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<String>>(emptyList())
    val commandHistory: StateFlow<List<String>> = _commandHistory.asStateFlow()

    private val _networkEntries = MutableStateFlow<List<NetworkEntry>>(emptyList())
    val networkEntries: StateFlow<List<NetworkEntry>> = _networkEntries.asStateFlow()

    private val _networkRecording = MutableStateFlow(true)
    val networkRecording: StateFlow<Boolean> = _networkRecording.asStateFlow()

    private val _networkFilterText = MutableStateFlow("")
    val networkFilterText: StateFlow<String> = _networkFilterText.asStateFlow()

    private val _networkFilterChip = MutableStateFlow(NetworkFilterChip.ALL)
    val networkFilterChip: StateFlow<NetworkFilterChip> = _networkFilterChip.asStateFlow()

    private val _selectedNetworkEntry = MutableStateFlow<NetworkEntry?>(null)
    val selectedNetworkEntry: StateFlow<NetworkEntry?> = _selectedNetworkEntry.asStateFlow()

    private val _domNodes = MutableStateFlow<List<DomNode>>(emptyList())
    val domNodes: StateFlow<List<DomNode>> = _domNodes.asStateFlow()

    private val _selectedDomDetail = MutableStateFlow<SelectedDomDetail?>(null)
    val selectedDomDetail: StateFlow<SelectedDomDetail?> = _selectedDomDetail.asStateFlow()

    private val _pageSource = MutableStateFlow<String?>(null)
    val pageSource: StateFlow<String?> = _pageSource.asStateFlow()

    private val _activeStorageScope = MutableStateFlow(StorageScope.LOCAL)
    val activeStorageScope: StateFlow<StorageScope> = _activeStorageScope.asStateFlow()

    private val _storageEntries = MutableStateFlow<List<StorageEntry>>(emptyList())
    val storageEntries: StateFlow<List<StorageEntry>> = _storageEntries.asStateFlow()

    // AdBlock Session Stats
    private val _sessionBlockedTotal = MutableStateFlow(0)
    val sessionBlockedTotal: StateFlow<Int> = _sessionBlockedTotal.asStateFlow()

    private val _categoryCounts = MutableStateFlow<Map<BlockCategory, Int>>(emptyMap())
    val categoryCounts: StateFlow<Map<BlockCategory, Int>> = _categoryCounts.asStateFlow()

    // Persisted Flows
    val preferences: StateFlow<BrowserPreferencesState>
    val bookmarks: StateFlow<List<BookmarkEntity>>
    val history: StateFlow<List<HistoryEntity>>
    val customRules: StateFlow<List<CustomFilterRuleEntity>>
    val whitelistedSites: StateFlow<List<WhitelistedSiteEntity>>

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Chrome PC-style JS site dialogs (alert / confirm / prompt / beforeunload)
    private val _activeJsDialog = MutableStateFlow<JsDialogRequest?>(null)
    val activeJsDialog: StateFlow<JsDialogRequest?> = _activeJsDialog.asStateFlow()
    private var pendingJsResult: JsResult? = null
    private var pendingJsPromptResult: JsPromptResult? = null
    private val dialogCountsByTab = mutableMapOf<String, Int>()
    private val suppressedDialogTabs = mutableSetOf<String>()

    // Real built-in Tor daemon & external Orbot proxy state
    private val builtInTorEngine = BuiltInTorEngine(application)
    private val _torStatus = MutableStateFlow(TorStatus.OFF)
    val torStatus: StateFlow<TorStatus> = _torStatus.asStateFlow()
    private val _torStatusMessage = MutableStateFlow("Tor 비활성 — 일반 네트워크 사용 중")
    val torStatusMessage: StateFlow<String> = _torStatusMessage.asStateFlow()
    private val _torExitInfo = MutableStateFlow<TorExitInfo?>(null)
    val torExitInfo: StateFlow<TorExitInfo?> = _torExitInfo.asStateFlow()
    private val _torRotating = MutableStateFlow(false)
    val torRotating: StateFlow<Boolean> = _torRotating.asStateFlow()
    private val _showTorDialog = MutableStateFlow(false)
    val showTorDialog: StateFlow<Boolean> = _showTorDialog.asStateFlow()
    private var lastAppliedTorKey: String? = null
    private var activeTorEndpoint: BuiltInTorEndpoint? = null
    private var torConnectJob: Job? = null

    // User-provided Gemini API keys (up to 4 slots with automatic failover rotation)
    val geminiKeyStore = GeminiKeyStore(application)
    private val geminiDirectClient = GeminiDirectClient(geminiKeyStore)
    val geminiKeySnapshot: StateFlow<GeminiKeyStoreSnapshot> = geminiKeyStore.snapshot
    private val _geminiKeyTesting = MutableStateFlow(false)
    val geminiKeyTesting: StateFlow<Boolean> = _geminiKeyTesting.asStateFlow()
    private val _geminiKeyTestResult = MutableStateFlow<GeminiKeyTestResult?>(null)
    val geminiKeyTestResult: StateFlow<GeminiKeyTestResult?> = _geminiKeyTestResult.asStateFlow()
    private val _availableGeminiModels = MutableStateFlow<List<GeminiModelOption>>(DEFAULT_GEMINI_MODELS)
    val availableGeminiModels: StateFlow<List<GeminiModelOption>> = _availableGeminiModels.asStateFlow()
    private val _geminiModelsLoading = MutableStateFlow(false)
    val geminiModelsLoading: StateFlow<Boolean> = _geminiModelsLoading.asStateFlow()

    // AI Quiz Mode (4-key Gemini REST or Firebase AI Logic fallback + in-app WebView remote control)
    private val quizAiSolver = QuizAiSolver(geminiKeyStore, geminiDirectClient)
    private val _quizModeEnabled = MutableStateFlow(false)
    val quizModeEnabled: StateFlow<Boolean> = _quizModeEnabled.asStateFlow()
    private val _quizUiState = MutableStateFlow<QuizUiState>(QuizUiState.Idle)
    val quizUiState: StateFlow<QuizUiState> = _quizUiState.asStateFlow()
    private val _quizAutoClick = MutableStateFlow(true)
    val quizAutoClick: StateFlow<Boolean> = _quizAutoClick.asStateFlow()
    private val _quizAutoNext = MutableStateFlow(false)
    val quizAutoNext: StateFlow<Boolean> = _quizAutoNext.asStateFlow()
    private val _quizSolvedCount = MutableStateFlow(0)
    val quizSolvedCount: StateFlow<Int> = _quizSolvedCount.asStateFlow()
    private var quizJob: Job? = null

    // Website Summary & AI Game Developer Mode (4-key Gemini REST or Firebase AI Logic fallback)
    private val webAiAssistant = WebAiAssistant(geminiKeyStore, geminiDirectClient)
    private val _showSummaryDialog = MutableStateFlow(false)
    val showSummaryDialog: StateFlow<Boolean> = _showSummaryDialog.asStateFlow()
    private val _summaryUiState = MutableStateFlow<SummaryUiState>(SummaryUiState.Idle)
    val summaryUiState: StateFlow<SummaryUiState> = _summaryUiState.asStateFlow()
    private var summaryJob: Job? = null

    private val _gameDevModeEnabled = MutableStateFlow(false)
    val gameDevModeEnabled: StateFlow<Boolean> = _gameDevModeEnabled.asStateFlow()
    private val _gameDevUiState = MutableStateFlow<GameDevUiState>(GameDevUiState.Idle)
    val gameDevUiState: StateFlow<GameDevUiState> = _gameDevUiState.asStateFlow()
    private val _lastGamePatch = MutableStateFlow<GameDebugPatch?>(null)
    val lastGamePatch: StateFlow<GameDebugPatch?> = _lastGamePatch.asStateFlow()
    private var gameDevJob: Job? = null

    val speedDials = listOf(
        SpeedDialItem("DevShield Test Lab", "오프라인 F12·광고 차단 검증", UrlUtils.LAB_URL, "LAB", isLocalLab = true),
        SpeedDialItem("MDN Web Docs", "HTML · CSS · JS 레퍼런스", "https://developer.mozilla.org", "MDN"),
        SpeedDialItem("GitHub", "오픈소스 저장소", "https://github.com", "GH"),
        SpeedDialItem("Can I Use", "브라우저 호환성 표", "https://caniuse.com", "CIU"),
        SpeedDialItem("web.dev", "성능·웹 표준 가이드", "https://web.dev", "WEB"),
        SpeedDialItem("Example", "경량 DOM 테스트", "https://example.com", "EX"),
    )

    init {
        val db = AppDatabase.getInstance(application)
        repository = BrowserRepository(db.browserDao(), BrowserPreferences(application))
        preferences = repository.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserPreferencesState())
        bookmarks = repository.bookmarks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        history = repository.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        customRules = repository.customRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        whitelistedSites = repository.whitelistedSites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        viewModelScope.launch {
            preferences.collect { pref ->
                adBlockEngine.enabled = pref.adBlockEnabled
                adBlockEngine.mode = pref.adBlockMode
                adBlockEngine.cosmeticFilterEnabled = pref.cosmeticFilterEnabled
                if (!pref.devModeEnabled && _isDevToolsOpen.value) {
                    _isDevToolsOpen.value = false
                    _isInspectMode.value = false
                }
                val torKey = if (pref.torEnabled) {
                    "${pref.torEngineMode.name}:${pref.torProxyProtocol.name}:${pref.torProxyHost}:${pref.torProxyPort}"
                } else {
                    "OFF"
                }
                if (torKey != lastAppliedTorKey) {
                    lastAppliedTorKey = torKey
                    syncTorProxy(pref, autoOpenOnFail = false)
                }
                applySettingsToAllWebViews(pref)
            }
        }
        viewModelScope.launch {
            customRules.collect { rules -> adBlockEngine.updateCustomRules(rules) }
        }
        viewModelScope.launch {
            whitelistedSites.collect { list ->
                adBlockEngine.updateWhitelist(list.map { it.domain }.toSet())
            }
        }
    }

    fun activeTab(): TabState = _tabs.value.firstOrNull { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun getOrCreateWebView(tabId: String): WebView {
        return webViews.getOrPut(tabId) { createConfiguredWebView(tabId) }
    }

    private fun createConfiguredWebView(tabId: String): WebView {
        val context = getApplication<Application>()
        val wv = WebView(context)
        val isSecret = _tabs.value.firstOrNull { it.id == tabId }?.isSecret == true
        applyWebViewSettings(wv, preferences.value, isSecret)

        val bridgeListener = object : DevShieldBridgeListener {
            override fun onConsoleLog(level: String, message: String, source: String, line: Int) {
                val mapped = when (level.lowercase()) {
                    "error" -> ConsoleLevel.ERROR
                    "warn", "warning" -> ConsoleLevel.WARN
                    "info" -> ConsoleLevel.INFO
                    "debug" -> ConsoleLevel.VERBOSE
                    else -> ConsoleLevel.INFO
                }
                appendConsole(mapped, message, source, line)
            }

            override fun onNetworkEvent(json: String) {
                if (!_networkRecording.value) return
                val entry = JsonParsers.parseJsNetworkEvent(idGenerator.getAndIncrement(), json, networkSessionStartMs)
                if (entry != null) {
                    _networkEntries.update { (listOf(entry) + it).take(300) }
                }
            }

            override fun onPopupBlocked(url: String) {
                if (adBlockEngine.enabled) {
                    recordBlock(tabId, BlockCategory.POPUP)
                }
            }

            override fun onCosmeticHidden(count: Int) {
                if (count > 0) {
                    updateTab(tabId) { it.copy(cosmeticHiddenCount = count) }
                    _categoryCounts.update { map ->
                        map + (BlockCategory.COSMETIC to (map[BlockCategory.COSMETIC] ?: 0) + count)
                    }
                }
            }

            override fun onElementPicked(selector: String) {
                wv.post {
                    _isInspectMode.value = false
                    _isDevToolsOpen.value = true
                    _activeDevToolsTab.value = DevToolsTab.ELEMENTS
                    refreshDomTree()
                    inspectElement(selector)
                    showToast("요소 선택됨: $selector")
                }
            }

            override fun onDomTreeReady(json: String) {
                _domNodes.value = JsonParsers.parseDomTree(json)
            }

            override fun onElementDetailReady(json: String) {
                val detail = JsonParsers.parseSelectedDomDetail(json)
                if (detail != null) {
                    _selectedDomDetail.value = detail
                }
            }

            override fun onStorageReady(scope: String, json: String) {
                _storageEntries.value = JsonParsers.parseStorageEntries(scope, json)
            }
        }
        wv.addJavascriptInterface(DevShieldBridge(bridgeListener), "DevShieldBridge")

        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                updateTab(tabId) { it.copy(progress = newProgress, isLoading = newProgress in 1..99) }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                val safeTitle = title?.takeIf { it.isNotBlank() } ?: return
                updateTab(tabId) {
                    it.copy(
                        title = safeTitle,
                        faviconChar = safeTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "D",
                    )
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?,
            ): Boolean {
                if (!adBlockEngine.enabled) return false
                // Strict popup guard when AdBlock is ON
                recordBlock(tabId, BlockCategory.POPUP)
                appendConsole(ConsoleLevel.WARN, "[DevShield] 팝업 창 열기 차단됨", "popup-guard", 0)
                return false
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                if (tabId in suppressedDialogTabs) {
                    result?.cancel()
                    return true
                }
                dismissPendingJsDialog()
                val count = (dialogCountsByTab[tabId] ?: 0) + 1
                dialogCountsByTab[tabId] = count
                pendingJsResult = result
                _activeJsDialog.value = JsDialogRequest(
                    id = idGenerator.getAndIncrement(),
                    tabId = tabId,
                    type = JsDialogType.ALERT,
                    originDomain = UrlUtils.extractDomain(url.orEmpty()).ifBlank { "localhost" },
                    message = message.orEmpty(),
                    showPreventMoreCheckbox = count >= 2,
                )
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                if (tabId in suppressedDialogTabs) {
                    result?.cancel()
                    return true
                }
                dismissPendingJsDialog()
                val count = (dialogCountsByTab[tabId] ?: 0) + 1
                dialogCountsByTab[tabId] = count
                pendingJsResult = result
                _activeJsDialog.value = JsDialogRequest(
                    id = idGenerator.getAndIncrement(),
                    tabId = tabId,
                    type = JsDialogType.CONFIRM,
                    originDomain = UrlUtils.extractDomain(url.orEmpty()).ifBlank { "localhost" },
                    message = message.orEmpty(),
                    showPreventMoreCheckbox = count >= 2,
                )
                return true
            }

            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?,
            ): Boolean {
                if (tabId in suppressedDialogTabs) {
                    result?.cancel()
                    return true
                }
                dismissPendingJsDialog()
                val count = (dialogCountsByTab[tabId] ?: 0) + 1
                dialogCountsByTab[tabId] = count
                pendingJsPromptResult = result
                _activeJsDialog.value = JsDialogRequest(
                    id = idGenerator.getAndIncrement(),
                    tabId = tabId,
                    type = JsDialogType.PROMPT,
                    originDomain = UrlUtils.extractDomain(url.orEmpty()).ifBlank { "localhost" },
                    message = message.orEmpty(),
                    defaultValue = defaultValue.orEmpty(),
                    showPreventMoreCheckbox = count >= 2,
                )
                return true
            }

            override fun onJsBeforeUnload(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                dismissPendingJsDialog()
                pendingJsResult = result
                _activeJsDialog.value = JsDialogRequest(
                    id = idGenerator.getAndIncrement(),
                    tabId = tabId,
                    type = JsDialogType.BEFORE_UNLOAD,
                    originDomain = UrlUtils.extractDomain(url.orEmpty()).ifBlank { "localhost" },
                    message = message.orEmpty(),
                    showPreventMoreCheckbox = false,
                )
                return true
            }

            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                // Avoid double logging messages already sent via JS hook
                val msg = consoleMessage?.message() ?: return true
                if (msg.contains("[DevShield]")) return true
                val level = when (consoleMessage.messageLevel()) {
                    ConsoleMessage.MessageLevel.ERROR -> ConsoleLevel.ERROR
                    ConsoleMessage.MessageLevel.WARNING -> ConsoleLevel.WARN
                    ConsoleMessage.MessageLevel.DEBUG -> ConsoleLevel.VERBOSE
                    else -> ConsoleLevel.INFO
                }
                // Only add if identical message wasn't just pushed by JS bridge
                val last = _consoleLogs.value.firstOrNull()
                if (last == null || last.message != msg) {
                    appendConsole(level, msg, consoleMessage.sourceId().orEmpty(), consoleMessage.lineNumber())
                }
                return true
            }
        }

        wv.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val req = request ?: return null
                val url = req.url?.toString().orEmpty()
                if (url.isBlank()) return null
                // Fail-closed: block clearnet leaks while Tor mode is ON and proxy is not connected
                if (preferences.value.torEnabled &&
                    _torStatus.value != TorStatus.CONNECTED &&
                    !url.startsWith(UrlUtils.LAB_URL) &&
                    !url.startsWith(QuizPageScripts.QUIZ_LAB_URL) &&
                    !url.startsWith(GameSandboxHtml.GAME_LAB_URL) &&
                    !url.startsWith("data:") &&
                    !url.startsWith("blob:") &&
                    !url.startsWith("about:")
                ) {
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        503,
                        "Tor Proxy Not Connected",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0)),
                    )
                }
                val pageUrl = _tabs.value.firstOrNull { it.id == tabId }?.url.orEmpty()
                val accept = req.requestHeaders["Accept"]
                val resourceType = adBlockEngine.inferResourceType(url, accept)
                val decision = adBlockEngine.evaluateRequest(
                    requestUrl = url,
                    pageUrl = pageUrl,
                    resourceType = resourceType,
                    isMainFrame = req.isForMainFrame,
                )
                if (decision.blocked) {
                    val category = decision.category ?: BlockCategory.AD
                    recordBlock(tabId, category)
                    if (_networkRecording.value) {
                        val entry = NetworkEntry(
                            id = idGenerator.getAndIncrement(),
                            url = url,
                            name = UrlUtils.extractFileName(url),
                            domain = UrlUtils.extractDomain(url),
                            method = req.method ?: "GET",
                            resourceType = resourceType,
                            statusCode = 0,
                            statusText = "Blocked",
                            startOffsetMs = (System.currentTimeMillis() - networkSessionStartMs).coerceAtLeast(0L),
                            durationMs = 0L,
                            sizeBytes = 0L,
                            isBlocked = true,
                            blockReason = decision.reason,
                            blockCategory = category,
                            requestHeaders = req.requestHeaders ?: emptyMap(),
                        )
                        _networkEntries.update { (listOf(entry) + it).take(300) }
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        403,
                        "Blocked by DevShield",
                        mapOf("X-DevShield-Rule" to decision.reason),
                        ByteArrayInputStream(ByteArray(0)),
                    )
                }

                if (_networkRecording.value && !url.startsWith("data:")) {
                    val entry = NetworkEntry(
                        id = idGenerator.getAndIncrement(),
                        url = url,
                        name = UrlUtils.extractFileName(url),
                        domain = UrlUtils.extractDomain(url),
                        method = req.method ?: "GET",
                        resourceType = resourceType,
                        statusCode = 200,
                        statusText = "OK",
                        startOffsetMs = (System.currentTimeMillis() - networkSessionStartMs).coerceAtLeast(0L),
                        durationMs = 12L + (url.hashCode() and 0x7F),
                        sizeBytes = -1L,
                        isBlocked = false,
                        requestHeaders = req.requestHeaders ?: emptyMap(),
                    )
                    _networkEntries.update { (listOf(entry) + it).take(300) }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                dialogCountsByTab.remove(tabId)
                suppressedDialogTabs.remove(tabId)
                if (_activeJsDialog.value?.tabId == tabId) {
                    dismissPendingJsDialog()
                }
                val targetUrl = url.orEmpty()
                val pref = preferences.value
                if (!pref.consolePreserveLog) {
                    _consoleLogs.value = emptyList()
                }
                if (!pref.networkPreserveLog) {
                    _networkEntries.value = emptyList()
                    networkSessionStartMs = System.currentTimeMillis()
                }
                updateTab(tabId) {
                    it.copy(
                        url = targetUrl,
                        isLoading = true,
                        progress = 15,
                        isStartPage = false,
                        blockedCount = 0,
                        cosmeticHiddenCount = 0,
                        popupBlockedCount = 0,
                        pageError = null,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                    )
                }
                if (tabId == _activeTabId.value && !_isUrlFocused.value) {
                    _urlInput.value = targetUrl
                }
                view?.evaluateJavascript(DevToolsScripts.bootstrapScript(), null)
                view?.evaluateJavascript(DevToolsScripts.highlightHelpersScript(), null)
                if (pref.torEnabled) {
                    view?.evaluateJavascript(DevToolsScripts.torPrivacyHardeningScript(), null)
                }
                applyCosmeticCssIfNeeded(view, targetUrl)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val finalUrl = url.orEmpty()
                val title = view?.title.orEmpty().ifBlank { UrlUtils.extractDomain(finalUrl).ifBlank { finalUrl } }
                updateTab(tabId) {
                    it.copy(
                        url = finalUrl,
                        title = title,
                        isLoading = false,
                        progress = 100,
                        canGoBack = view?.canGoBack() == true,
                        canGoForward = view?.canGoForward() == true,
                        faviconChar = title.firstOrNull()?.uppercaseChar()?.toString() ?: "D",
                    )
                }
                if (tabId == _activeTabId.value && !_isUrlFocused.value) {
                    _urlInput.value = finalUrl
                }
                view?.evaluateJavascript(DevToolsScripts.bootstrapScript(), null)
                view?.evaluateJavascript(DevToolsScripts.highlightHelpersScript(), null)
                if (preferences.value.torEnabled) {
                    view?.evaluateJavascript(DevToolsScripts.torPrivacyHardeningScript(), null)
                }
                applyCosmeticCssIfNeeded(view, finalUrl)

                val isSecret = _tabs.value.firstOrNull { it.id == tabId }?.isSecret == true
                if (!isSecret && !preferences.value.torEnabled && finalUrl.startsWith("http")) {
                    viewModelScope.launch { repository.addHistory(title, finalUrl) }
                }
                if (_isDevToolsOpen.value && tabId == _activeTabId.value) {
                    refreshDomTree()
                    refreshStorage()
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    updateTab(tabId) {
                        it.copy(
                            isLoading = false,
                            pageError = error?.description?.toString() ?: "페이지를 불러올 수 없습니다.",
                        )
                    }
                }
            }
        }
        return wv
    }

    private fun applySettingsToAllWebViews(pref: BrowserPreferencesState) {
        webViews.forEach { (tabId, wv) ->
            val isSecret = _tabs.value.firstOrNull { it.id == tabId }?.isSecret == true
            applyWebViewSettings(wv, pref, isSecret)
        }
    }

    private fun applyWebViewSettings(wv: WebView, pref: BrowserPreferencesState, isSecret: Boolean) {
        val privacyHardened = isSecret || pref.torEnabled
        wv.settings.apply {
            javaScriptEnabled = pref.javascriptEnabled
            domStorageEnabled = !privacyHardened
            databaseEnabled = !privacyHardened
            setSupportMultipleWindows(false) // Block unsolicited popups
            javaScriptCanOpenWindowsAutomatically = false
            useWideViewPort = pref.desktopMode
            loadWithOverviewMode = pref.desktopMode
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = if (pref.disableCache || pref.torEnabled) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            userAgentString = when {
                pref.torEnabled && pref.userAgentPreset == UserAgentPreset.MOBILE_CHROME ->
                    UserAgentPreset.FIREFOX_DESKTOP.userAgent
                pref.desktopMode && pref.userAgentPreset == UserAgentPreset.MOBILE_CHROME ->
                    UserAgentPreset.DESKTOP_CHROME.userAgent
                else -> pref.userAgentPreset.userAgent
            }
        }
        val blockThirdPartyCookies = pref.torEnabled ||
            (pref.adBlockEnabled && (pref.adBlockMode == AdBlockMode.STRICT || pref.adBlockMode == AdBlockMode.ULTRA))
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, !blockThirdPartyCookies)
    }

    private fun applyCosmeticCssIfNeeded(view: WebView?, url: String) {
        val css = adBlockEngine.getCosmeticCss(url)
        if (css != null) {
            view?.evaluateJavascript(
                DevToolsScripts.injectCosmeticCssScript(css, adBlockEngine.getCosmeticSelectors()),
                null,
            )
        } else {
            view?.evaluateJavascript(DevToolsScripts.removeCosmeticCssScript(), null)
        }
    }

    private fun recordBlock(tabId: String, category: BlockCategory) {
        updateTab(tabId) {
            it.copy(
                blockedCount = it.blockedCount + 1,
                popupBlockedCount = if (category == BlockCategory.POPUP) it.popupBlockedCount + 1 else it.popupBlockedCount,
            )
        }
        _sessionBlockedTotal.update { it + 1 }
        _categoryCounts.update { map -> map + (category to (map[category] ?: 0) + 1) }
    }

    private fun appendConsole(level: ConsoleLevel, message: String, source: String, line: Int) {
        val entry = ConsoleEntry(
            id = idGenerator.getAndIncrement(),
            level = level,
            message = message,
            source = source,
            lineNumber = line,
        )
        _consoleLogs.update { (listOf(entry) + it).take(300) }
    }

    private fun updateTab(tabId: String, transform: (TabState) -> TabState) {
        _tabs.update { list -> list.map { if (it.id == tabId) transform(it) else it } }
    }

    // Navigation Actions
    fun onUrlInputChange(value: String) {
        _urlInput.value = value
    }

    fun onUrlFocusChange(focused: Boolean) {
        _isUrlFocused.value = focused
        if (!focused) {
            _urlInput.value = activeTab().url
        }
    }

    fun navigateTo(rawInput: String) {
        val resolved = UrlUtils.resolveInput(rawInput, preferences.value.searchEngine)
        _isUrlFocused.value = false
        val tabId = _activeTabId.value
        if (resolved == UrlUtils.START_PAGE_URL) {
            goHome()
            return
        }
        val wv = getOrCreateWebView(tabId)
        _urlInput.value = resolved
        updateTab(tabId) { it.copy(url = resolved, isStartPage = false, isLoading = true, pageError = null) }
        if (resolved == UrlUtils.LAB_URL) {
            wv.loadDataWithBaseURL(UrlUtils.LAB_URL, TestLabHtml.buildHtml(), "text/html", "UTF-8", UrlUtils.LAB_URL)
        } else if (resolved == QuizPageScripts.QUIZ_LAB_URL) {
            wv.loadDataWithBaseURL(QuizPageScripts.QUIZ_LAB_URL, QuizDemoHtml.buildHtml(), "text/html", "UTF-8", QuizPageScripts.QUIZ_LAB_URL)
        } else if (resolved == GameSandboxHtml.GAME_LAB_URL) {
            wv.loadDataWithBaseURL(GameSandboxHtml.GAME_LAB_URL, GameSandboxHtml.buildHtml(), "text/html", "UTF-8", GameSandboxHtml.GAME_LAB_URL)
        } else if (preferences.value.torEnabled && _torStatus.value != TorStatus.CONNECTED) {
            val message = when {
                _torStatus.value == TorStatus.CONNECTING ->
                    "내장 Tor 네트워크 연결 중입니다. 연결이 완료된 뒤 다시 시도하세요."
                preferences.value.torEngineMode == TorEngineMode.BUILTIN ->
                    "내장 Tor가 아직 연결되지 않아 일반 네트워크 노출을 차단했습니다. (${_torStatusMessage.value})"
                else ->
                    "외부 Tor 프록시(${preferences.value.torProxyHost}:${preferences.value.torProxyPort})가 연결되지 않아 일반 네트워크 노출을 차단했습니다."
            }
            updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    pageError = message,
                )
            }
            _showTorDialog.value = true
        } else if (preferences.value.torEnabled) {
            wv.loadUrl(resolved, mapOf("DNT" to "1", "Sec-GPC" to "1"))
        } else {
            wv.loadUrl(resolved)
        }
    }

    fun goHome() {
        val tabId = _activeTabId.value
        _isUrlFocused.value = false
        _urlInput.value = ""
        _isInspectMode.value = false
        updateTab(tabId) { it.copy(url = "", title = "새 탭", isStartPage = true, isLoading = false, pageError = null) }
    }

    fun goBack() {
        val tab = activeTab()
        val wv = webViews[tab.id]
        if (!tab.isStartPage && wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (!tab.isStartPage) {
            goHome()
        }
    }

    fun goForward() {
        val wv = webViews[_activeTabId.value]
        if (wv != null && wv.canGoForward()) {
            wv.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = activeTab()
        val wv = webViews[tab.id] ?: return
        if (tab.isLoading) {
            wv.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false) }
        } else if (tab.url == UrlUtils.LAB_URL) {
            wv.loadDataWithBaseURL(UrlUtils.LAB_URL, TestLabHtml.buildHtml(), "text/html", "UTF-8", UrlUtils.LAB_URL)
        } else if (tab.url == QuizPageScripts.QUIZ_LAB_URL) {
            wv.loadDataWithBaseURL(QuizPageScripts.QUIZ_LAB_URL, QuizDemoHtml.buildHtml(), "text/html", "UTF-8", QuizPageScripts.QUIZ_LAB_URL)
        } else if (tab.url == GameSandboxHtml.GAME_LAB_URL) {
            wv.loadDataWithBaseURL(GameSandboxHtml.GAME_LAB_URL, GameSandboxHtml.buildHtml(), "text/html", "UTF-8", GameSandboxHtml.GAME_LAB_URL)
        } else if (!tab.isStartPage) {
            wv.reload()
        }
    }

    // Tab Management
    fun createNewTab(isSecret: Boolean = false, initialUrl: String? = null) {
        val newTab = TabState(id = UUID.randomUUID().toString(), isSecret = isSecret, title = if (isSecret) "비밀 탭" else "새 탭")
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _urlInput.value = ""
        if (initialUrl != null) {
            navigateTo(initialUrl)
        }
    }

    fun switchTab(tabId: String) {
        if (_tabs.value.none { it.id == tabId }) return
        stopQuizControl()
        gameDevJob?.cancel()
        _activeTabId.value = tabId
        _isInspectMode.value = false
        val tab = activeTab()
        _urlInput.value = if (tab.isStartPage) "" else tab.url
        if (_isDevToolsOpen.value && !tab.isStartPage) {
            refreshDomTree()
            refreshStorage()
        }
    }

    fun closeTab(tabId: String) {
        if (_activeJsDialog.value?.tabId == tabId) {
            dismissPendingJsDialog()
        }
        if (tabId == _activeTabId.value) {
            stopQuizControl()
            gameDevJob?.cancel()
        }
        dialogCountsByTab.remove(tabId)
        suppressedDialogTabs.remove(tabId)
        val current = _tabs.value
        if (current.size <= 1) {
            goHome()
            return
        }
        val idx = current.indexOfFirst { it.id == tabId }
        webViews.remove(tabId)?.destroy()
        val remaining = current.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_activeTabId.value == tabId) {
            val next = remaining[(idx - 1).coerceAtLeast(0)]
            _activeTabId.value = next.id
            _urlInput.value = if (next.isStartPage) "" else next.url
        }
    }

    // DevTools Controls
    fun toggleDevTools() {
        if (!preferences.value.devModeEnabled) {
            showToast("개발자 모드 스위치를 먼저 켜주세요")
            return
        }
        val open = !_isDevToolsOpen.value
        _isDevToolsOpen.value = open
        if (open) {
            refreshDomTree()
            refreshStorage()
        } else {
            setInspectMode(false)
        }
    }

    fun closeDevTools() {
        _isDevToolsOpen.value = false
        setInspectMode(false)
    }

    fun selectDevToolsTab(tab: DevToolsTab) {
        _activeDevToolsTab.value = tab
        if (tab == DevToolsTab.ELEMENTS) refreshDomTree()
        if (tab == DevToolsTab.APPLICATION) refreshStorage()
    }

    fun setInspectMode(enabled: Boolean) {
        if (enabled && !preferences.value.devModeEnabled) {
            showToast("개발자 모드 스위치를 먼저 켜주세요")
            return
        }
        _isInspectMode.value = enabled
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.setInspectPickerScript(enabled), null)
        if (enabled) {
            showToast("웹페이지에서 검사할 요소를 탭하세요")
        }
    }

    fun clearConsole() {
        _consoleLogs.value = emptyList()
    }

    fun setConsoleFilterText(text: String) {
        _consoleFilterText.value = text
    }

    fun setConsoleFilterPreset(preset: ConsoleFilterPreset) {
        _consoleFilterPreset.value = preset
    }

    fun runConsoleCommand(script: String) {
        val trimmed = script.trim()
        if (trimmed.isEmpty()) return
        _commandHistory.update { (listOf(trimmed) + it.filterNot { old -> old == trimmed }).take(30) }
        appendConsole(ConsoleLevel.COMMAND, trimmed, "REPL", 0)
        val wv = webViews[_activeTabId.value]
        if (wv == null || activeTab().isStartPage) {
            appendConsole(ConsoleLevel.WARN, "열린 웹페이지가 없습니다. Test Lab이나 사이트를 먼저 열어주세요.", "REPL", 0)
            return
        }
        wv.evaluateJavascript(trimmed) { rawResult ->
            val cleaned = if (rawResult == null || rawResult == "null") "undefined" else {
                try {
                    JSONObject("{\"v\":$rawResult}").get("v").toString()
                } catch (_: Exception) {
                    rawResult
                }
            }
            appendConsole(ConsoleLevel.RESULT, cleaned, "REPL", 0)
        }
    }

    fun toggleNetworkRecording() {
        _networkRecording.update { !it }
    }

    fun clearNetwork() {
        _networkEntries.value = emptyList()
        _selectedNetworkEntry.value = null
        networkSessionStartMs = System.currentTimeMillis()
    }

    fun setNetworkFilterText(text: String) {
        _networkFilterText.value = text
    }

    fun setNetworkFilterChip(chip: NetworkFilterChip) {
        _networkFilterChip.value = chip
    }

    fun selectNetworkEntry(entry: NetworkEntry?) {
        _selectedNetworkEntry.value = entry
    }

    fun refreshDomTree() {
        val wv = webViews[_activeTabId.value] ?: return
        if (activeTab().isStartPage) {
            _domNodes.value = emptyList()
            _selectedDomDetail.value = null
            return
        }
        wv.evaluateJavascript(DevToolsScripts.highlightHelpersScript(), null)
        wv.evaluateJavascript(DevToolsScripts.extractDomTreeScript(), null)
    }

    fun toggleDomNodeExpand(path: String) {
        _domNodes.update { nodes ->
            nodes.map { if (it.path == path) it.copy(isExpanded = !it.isExpanded) else it }
        }
    }

    fun inspectElement(selector: String) {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.highlightHelpersScript(), null)
        wv.evaluateJavascript(DevToolsScripts.inspectSelectorScript(selector), null)
    }

    fun clearElementHighlight() {
        webViews[_activeTabId.value]?.evaluateJavascript(DevToolsScripts.clearHighlightScript(), null)
    }

    fun applyInlineStyle(selector: String, property: String, value: String) {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.applyInlineStyleScript(selector, property, value), null)
        inspectElement(selector)
        showToast("CSS 적용됨: $property: $value")
    }

    fun hideElementAndRule(selector: String) {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.hideElementScript(selector), null)
        refreshDomTree()
        showToast("요소 숨김 적용됨")
    }

    fun fetchPageSource() {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript("document.documentElement.outerHTML") { raw ->
            val html = try {
                if (raw != null) JSONObject("{\"h\":$raw}").optString("h") else ""
            } catch (_: Exception) {
                raw.orEmpty()
            }
            _pageSource.value = html.take(18000)
        }
    }

    fun closePageSource() {
        _pageSource.value = null
    }

    fun selectStorageScope(scope: StorageScope) {
        _activeStorageScope.value = scope
        refreshStorage()
    }

    fun refreshStorage() {
        val wv = webViews[_activeTabId.value] ?: return
        if (activeTab().isStartPage) {
            _storageEntries.value = emptyList()
            return
        }
        wv.evaluateJavascript(DevToolsScripts.readStorageScript(_activeStorageScope.value.name), null)
    }

    fun setStorageItem(key: String, value: String) {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.setStorageItemScript(_activeStorageScope.value.name, key, value)) {
            refreshStorage()
        }
    }

    fun removeStorageItem(key: String) {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.removeStorageItemScript(_activeStorageScope.value.name, key)) {
            refreshStorage()
        }
    }

    fun clearStorageScope() {
        val wv = webViews[_activeTabId.value] ?: return
        wv.evaluateJavascript(DevToolsScripts.clearStorageScript(_activeStorageScope.value.name)) {
            refreshStorage()
        }
        showToast("${_activeStorageScope.value.label} 비움 완료")
    }

    // Bookmarks, History, AdBlock, Prefs
    fun toggleBookmarkCurrent() {
        val tab = activeTab()
        if (tab.isStartPage || tab.url.isBlank()) return
        val exists = bookmarks.value.any { it.url == tab.url }
        viewModelScope.launch {
            if (exists) {
                repository.removeBookmark(tab.url)
                showToast("북마크 삭제됨")
            } else {
                repository.addBookmark(tab.title, tab.url)
                showToast("북마크에 추가됨")
            }
        }
    }

    fun removeBookmark(url: String) = viewModelScope.launch { repository.removeBookmark(url) }
    fun clearHistory() = viewModelScope.launch {
        repository.clearHistory()
        showToast("방문 기록 삭제됨")
    }

    fun clearBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        webViews.values.forEach { it.clearCache(true) }
        viewModelScope.launch { repository.clearHistory() }
        showToast("캐시·쿠키·기록 삭제 완료")
    }

    fun toggleCurrentSiteWhitelist() {
        val url = activeTab().url
        val domain = UrlUtils.extractDomain(url)
        if (domain.isBlank()) return
        val currentlyWhitelisted = adBlockEngine.isSiteWhitelisted(url)
        viewModelScope.launch {
            repository.toggleWhitelist(domain, !currentlyWhitelisted)
            showToast(if (!currentlyWhitelisted) "$domain 예외 등록됨" else "$domain 차단 다시 활성화")
            // Reload after small delay so engine updates immediately
            adBlockEngine.updateWhitelist(
                if (!currentlyWhitelisted) whitelistedSites.value.map { it.domain }.toSet() + domain
                else whitelistedSites.value.map { it.domain }.toSet() - domain,
            )
            reloadOrStop()
        }
    }

    fun addCustomRule(pattern: String, isAllowRule: Boolean) {
        viewModelScope.launch {
            repository.addCustomRule(pattern, isAllowRule)
            showToast(if (isAllowRule) "허용 규칙 추가됨: $pattern" else "차단 규칙 추가됨: $pattern")
        }
    }

    fun toggleCustomRule(id: Long, enabled: Boolean) = viewModelScope.launch {
        repository.setCustomRuleEnabled(id, enabled)
    }

    fun deleteCustomRule(id: Long) = viewModelScope.launch { repository.deleteCustomRule(id) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setSearchEngine(engine: SearchEngine) = viewModelScope.launch { repository.setSearchEngine(engine) }
    fun setUserAgentPreset(preset: UserAgentPreset) = viewModelScope.launch {
        repository.setUserAgentPreset(preset)
        reloadOrStop()
    }
    fun setDesktopMode(enabled: Boolean) = viewModelScope.launch {
        repository.setDesktopMode(enabled)
        reloadOrStop()
    }
    fun setAdBlockEnabled(enabled: Boolean) = viewModelScope.launch {
        adBlockEngine.enabled = enabled
        repository.setAdBlockEnabled(enabled)
        val tab = activeTab()
        if (!tab.isStartPage) {
            applyCosmeticCssIfNeeded(webViews[tab.id], tab.url)
        }
        showToast(if (enabled) "광고 차단 켜짐" else "광고 차단 꺼짐")
    }
    fun setDevModeEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setDevModeEnabled(enabled)
        if (!enabled) {
            _isDevToolsOpen.value = false
            setInspectMode(false)
        }
        showToast(if (enabled) "개발자 모드 켜짐" else "개발자 모드 꺼짐")
    }
    fun setAdBlockMode(mode: AdBlockMode) = viewModelScope.launch {
        adBlockEngine.mode = mode
        repository.setAdBlockMode(mode)
        val tab = activeTab()
        if (!tab.isStartPage) {
            applyCosmeticCssIfNeeded(webViews[tab.id], tab.url)
        }
        showToast("광고 차단 강도: ${mode.label}")
    }
    fun setCosmeticFilter(enabled: Boolean) = viewModelScope.launch {
        repository.setCosmeticFilter(enabled)
        val tab = activeTab()
        if (!tab.isStartPage) {
            applyCosmeticCssIfNeeded(webViews[tab.id], tab.url)
        }
    }
    fun setJavascriptEnabled(enabled: Boolean) = viewModelScope.launch { repository.setJavascriptEnabled(enabled) }
    fun setDockMode(mode: DevToolsDockMode) = viewModelScope.launch { repository.setDockMode(mode) }
    fun setConsolePreserveLog(enabled: Boolean) = viewModelScope.launch { repository.setConsolePreserveLog(enabled) }
    fun setNetworkPreserveLog(enabled: Boolean) = viewModelScope.launch { repository.setNetworkPreserveLog(enabled) }
    fun setDisableCache(enabled: Boolean) = viewModelScope.launch { repository.setDisableCache(enabled) }

    // Tor Network Controls (Real built-in TorService daemon + SIGNAL NEWNYM + optional external proxy)
    fun openTorSettings() {
        _showTorDialog.value = true
    }

    fun dismissTorSettings() {
        _showTorDialog.value = false
    }

    fun setTorEngineMode(mode: TorEngineMode) {
        viewModelScope.launch {
            val next = preferences.value.copy(torEngineMode = mode)
            lastAppliedTorKey = if (next.torEnabled) {
                "${mode.name}:${next.torProxyProtocol.name}:${next.torProxyHost}:${next.torProxyPort}"
            } else {
                "OFF"
            }
            repository.setTorEngineMode(mode)
            if (next.torEnabled) {
                syncTorProxy(next, autoOpenOnFail = false)
            }
        }
    }

    fun setTorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val pref = preferences.value.copy(torEnabled = enabled)
            lastAppliedTorKey = if (enabled) {
                "${pref.torEngineMode.name}:${pref.torProxyProtocol.name}:${pref.torProxyHost}:${pref.torProxyPort}"
            } else {
                "OFF"
            }
            repository.setTorEnabled(enabled)
            syncTorProxy(pref, autoOpenOnFail = true)
        }
    }

    fun saveAndApplyTorProxy(protocol: TorProxyProtocol, host: String, port: Int, enable: Boolean) {
        val cleanHost = host.trim().ifBlank { "127.0.0.1" }
        val cleanPort = port.coerceIn(1, 65535)
        viewModelScope.launch {
            val next = preferences.value.copy(
                torEnabled = enable,
                torEngineMode = TorEngineMode.EXTERNAL_PROXY,
                torProxyProtocol = protocol,
                torProxyHost = cleanHost,
                torProxyPort = cleanPort,
            )
            lastAppliedTorKey = if (enable) {
                "${TorEngineMode.EXTERNAL_PROXY.name}:${protocol.name}:$cleanHost:$cleanPort"
            } else {
                "OFF"
            }
            repository.setTorEngineMode(TorEngineMode.EXTERNAL_PROXY)
            repository.setTorProxyConfig(protocol, cleanHost, cleanPort)
            repository.setTorEnabled(enable)
            syncTorProxy(next, autoOpenOnFail = false)
        }
    }

    fun retryTorConnection() {
        val pref = preferences.value
        if (!pref.torEnabled) {
            setTorEnabled(true)
            return
        }
        if (pref.torEngineMode != TorEngineMode.BUILTIN) {
            syncTorProxy(pref, autoOpenOnFail = false)
            return
        }
        val ctx = getApplication<Application>()
        torConnectJob?.cancel()
        activeTorEndpoint = null
        _torExitInfo.value = null
        _torStatus.value = TorStatus.CONNECTING
        _torStatusMessage.value = "내장 Tor 데몬을 재시작하는 중…"
        torConnectJob = viewModelScope.launch {
            val endpoint = builtInTorEngine.restartAndAwaitEndpoint(
                onProgress = { msg -> _torStatusMessage.value = msg },
            )
            applyResolvedEndpoint(ctx, pref, endpoint, autoOpenOnFail = false)
        }
    }

    private fun syncTorProxy(pref: BrowserPreferencesState, autoOpenOnFail: Boolean) {
        val ctx = getApplication<Application>()
        torConnectJob?.cancel()
        if (!pref.torEnabled) {
            activeTorEndpoint = null
            _torExitInfo.value = null
            _torRotating.value = false
            builtInTorEngine.stop()
            TorProxyManager.clearProxy(ctx) {
                _torStatus.value = TorStatus.OFF
                _torStatusMessage.value = "Tor 비활성 — 일반 네트워크 사용 중"
            }
            return
        }
        if (!TorProxyManager.isProxyOverrideSupported()) {
            _torStatus.value = TorStatus.UNSUPPORTED
            _torStatusMessage.value = "이 기기의 Android System WebView가 프록시 재정의를 지원하지 않습니다."
            if (autoOpenOnFail) _showTorDialog.value = true
            return
        }

        _torStatus.value = TorStatus.CONNECTING
        _torExitInfo.value = null

        torConnectJob = viewModelScope.launch {
            val endpoint = if (pref.torEngineMode == TorEngineMode.BUILTIN) {
                _torStatusMessage.value = "내장 Tor 데몬 시작 중 (최초 연결 시 10~40초 소요)…"
                builtInTorEngine.startAndAwaitEndpoint(
                    onProgress = { msg -> _torStatusMessage.value = msg },
                )
            } else {
                builtInTorEngine.stop()
                _torStatusMessage.value = "${pref.torProxyProtocol.scheme}://${pref.torProxyHost}:${pref.torProxyPort} 확인 중…"
                val reachable = TorProxyManager.isProxyReachable(pref.torProxyHost, pref.torProxyPort)
                if (reachable) {
                    BuiltInTorEndpoint(pref.torProxyProtocol, pref.torProxyHost, pref.torProxyPort)
                } else {
                    null
                }
            }

            applyResolvedEndpoint(ctx, pref, endpoint, autoOpenOnFail)
        }
    }

    private fun applyResolvedEndpoint(
        ctx: Application,
        pref: BrowserPreferencesState,
        endpoint: BuiltInTorEndpoint?,
        autoOpenOnFail: Boolean,
    ) {
        if (endpoint == null) {
            activeTorEndpoint = null
            TorProxyManager.clearProxy(ctx)
            _torStatus.value = TorStatus.PROXY_UNREACHABLE
            val builtInErr = builtInTorEngine.getLastError()
            _torStatusMessage.value = if (pref.torEngineMode == TorEngineMode.BUILTIN) {
                builtInErr?.let { "내장 Tor 연결 실패: $it" }
                    ?: "내장 Tor 연결에 실패했습니다. 네트워크 상태를 확인하고 다시 연결을 눌러주세요."
            } else {
                "${pref.torProxyHost}:${pref.torProxyPort}에서 실행 중인 외부 Tor 프록시를 찾지 못했습니다."
            }
            showToast(
                if (pref.torEngineMode == TorEngineMode.BUILTIN) "내장 Tor 연결 실패 — 다시 연결을 눌러주세요"
                else "외부 Tor 프록시 미감지",
            )
            if (autoOpenOnFail) _showTorDialog.value = true
            return
        }

        TorProxyManager.applyProxy(
            context = ctx,
            protocol = endpoint.protocol,
            host = endpoint.host,
            port = endpoint.port,
            onApplied = {
                activeTorEndpoint = endpoint
                _torStatus.value = TorStatus.CONNECTED
                val modeTag = if (pref.torEngineMode == TorEngineMode.BUILTIN) "내장 Tor" else "외부 Tor 프록시"
                val portInfo = buildString {
                    append("${endpoint.protocol.label} :${endpoint.port}")
                    if (endpoint.socksPort > 0 && endpoint.socksPort != endpoint.port) {
                        append(" / SOCKS5 :${endpoint.socksPort}")
                    }
                }
                _torStatusMessage.value = "$modeTag ($portInfo) 연결됨 — 실제 출구 IP 확인 중…"
                showToast("$modeTag 연결됨! 출구 IP 확인 중…")
                refreshTorExitIp()
            },
            onUnsupported = {
                _torStatus.value = TorStatus.UNSUPPORTED
                _torStatusMessage.value = "이 기기의 WebView가 프록시 재정의를 지원하지 않습니다."
                if (autoOpenOnFail) _showTorDialog.value = true
            },
            onError = { err ->
                _torStatus.value = TorStatus.PROXY_UNREACHABLE
                _torStatusMessage.value = err
                if (autoOpenOnFail) _showTorDialog.value = true
            },
        )
    }

    fun refreshTorExitIp() {
        val ep = activeTorEndpoint ?: return
        viewModelScope.launch {
            val info = BuiltInTorEngine.fetchExitIpThroughProxy(
                protocol = ep.protocol,
                host = ep.host,
                port = ep.port,
                fallbackSocksPort = ep.socksPort,
            )
            _torExitInfo.value = info
            val portInfo = buildString {
                append("${ep.protocol.label} :${ep.port}")
                if (ep.socksPort > 0 && ep.socksPort != ep.port) {
                    append(" / SOCKS5 :${ep.socksPort}")
                }
            }
            if (info.ip.isNotBlank()) {
                val modeTag = if (preferences.value.torEngineMode == TorEngineMode.BUILTIN) "내장 Tor" else "외부 Tor 프록시"
                val verify = if (info.isTor) "Tor 경유 확인됨" else "프록시 경유"
                _torStatusMessage.value = "$modeTag 활성 ($portInfo) · $verify · 현재 IP: ${info.ip}"
            } else if (info.error != null) {
                _torStatusMessage.value = "Tor 연결됨 ($portInfo) · IP 확인 재시도 필요 (${info.error})"
            }
        }
    }

    /**
     * Requests a genuinely new Tor circuit (SIGNAL NEWNYM) to change the user's real public IP.
     */
    fun requestNewTorIp() {
        val ep = activeTorEndpoint
        if (ep == null || _torStatus.value != TorStatus.CONNECTED) {
            showToast("먼저 Tor 모드를 연결해주세요")
            return
        }
        if (preferences.value.torEngineMode != TorEngineMode.BUILTIN) {
            showToast("외부 프록시 모드에서는 해당 앱에서 새 신원을 요청한 뒤 IP를 다시 확인하세요")
            refreshTorExitIp()
            return
        }
        if (_torRotating.value) return
        _torRotating.value = true
        _torStatusMessage.value = "새 Tor 회선(NEWNYM) 요청 중… 실제 IP 변경 대기 중"
        viewModelScope.launch {
            val ok = builtInTorEngine.requestNewCircuit()
            if (!ok) {
                _torRotating.value = false
                showToast("회선 변경 신호 전송 실패 — 잠시 후 다시 시도하세요")
                return@launch
            }
            // Clear WebView cache & allow Tor a moment to establish a fresh exit relay
            webViews.values.forEach { it.clearCache(true) }
            delay(2_200L)
            val info = BuiltInTorEngine.fetchExitIpThroughProxy(
                protocol = ep.protocol,
                host = ep.host,
                port = ep.port,
                fallbackSocksPort = ep.socksPort,
            )
            _torExitInfo.value = info
            _torRotating.value = false
            if (info.ip.isNotBlank()) {
                _torStatusMessage.value = "새 Tor 회선 적용 완료 · 변경된 IP: ${info.ip}"
                showToast("새 IP 적용됨: ${info.ip}")
            } else {
                showToast("회선 변경됨 — IP 다시 확인을 눌러주세요")
            }
        }
    }

    fun openOrbotApp() {
        val opened = TorProxyManager.openOrbotOrStore(getApplication())
        showToast(if (opened) "Orbot을 실행했습니다. 연결 후 다시 확인하세요." else "Orbot 설치 페이지로 이동했습니다.")
    }

    fun confirmJsDialog(inputValue: String, suppressMore: Boolean) {
        val current = _activeJsDialog.value ?: return
        if (suppressMore) suppressedDialogTabs.add(current.tabId)
        val promptRes = pendingJsPromptResult
        val jsRes = pendingJsResult
        pendingJsPromptResult = null
        pendingJsResult = null
        _activeJsDialog.value = null
        if (promptRes != null) {
            promptRes.confirm(inputValue)
        } else {
            jsRes?.confirm()
        }
    }

    fun cancelJsDialog(suppressMore: Boolean) {
        val current = _activeJsDialog.value ?: return
        if (suppressMore) suppressedDialogTabs.add(current.tabId)
        val promptRes = pendingJsPromptResult
        val jsRes = pendingJsResult
        pendingJsPromptResult = null
        pendingJsResult = null
        _activeJsDialog.value = null
        promptRes?.cancel()
        jsRes?.cancel()
    }

    private fun dismissPendingJsDialog() {
        pendingJsPromptResult?.cancel()
        pendingJsResult?.cancel()
        pendingJsPromptResult = null
        pendingJsResult = null
        _activeJsDialog.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    // AI Quiz Mode Controls (strictly in-app WebView remote control backed by Firebase AI Logic)
    fun setQuizModeEnabled(enabled: Boolean) {
        _quizModeEnabled.value = enabled
        if (!enabled) {
            stopQuizControl()
            webViews[_activeTabId.value]?.evaluateJavascript(QuizPageScripts.clearQuizOverlayScript(), null)
            _quizUiState.value = QuizUiState.Idle
        } else {
            showToast("AI 퀴즈 모드 켜짐 — 앱 내 화면 제어 준비됨")
        }
    }

    fun setQuizAutoClick(enabled: Boolean) {
        _quizAutoClick.value = enabled
    }

    fun setQuizAutoNext(enabled: Boolean) {
        _quizAutoNext.value = enabled
    }

    fun openQuizLab() {
        if (!_quizModeEnabled.value) {
            _quizModeEnabled.value = true
        }
        navigateTo(QuizPageScripts.QUIZ_LAB_URL)
        _quizUiState.value = QuizUiState.Info("퀴즈 실습실 열림 — '지금 풀고 클릭'을 눌러 AI 제어를 확인하세요.")
    }

    fun stopQuizControl() {
        quizJob?.cancel()
        quizJob = null
        if (_quizUiState.value is QuizUiState.Scanning ||
            _quizUiState.value is QuizUiState.Solving ||
            _quizUiState.value is QuizUiState.Controlling
        ) {
            _quizUiState.value = QuizUiState.Info("AI 화면 제어를 중지했습니다.")
        }
    }

    fun solveCurrentPageQuiz(goalHint: String = "") {
        val tab = activeTab()
        val wv = webViews[tab.id]
        if (wv == null || tab.isStartPage) {
            _quizUiState.value = QuizUiState.Info("먼저 수학 게임이나 퀴즈 웹페이지를 열어주세요.")
            return
        }
        quizJob?.cancel()
        quizJob = viewModelScope.launch {
            var stepsCompleted = 0
            var noQuizStreak = 0
            val maxSteps = if (_quizAutoNext.value) 25 else 1
            while (stepsCompleted < maxSteps && _quizModeEnabled.value) {
                var screenshot: Bitmap? = null
                try {
                    _quizUiState.value = QuizUiState.Scanning
                    val snapshotJson = evalJsSuspend(wv, QuizPageScripts.extractQuizSnapshotScript())
                    if (snapshotJson.isBlank()) {
                        _quizUiState.value = QuizUiState.Error("현재 페이지 내용을 읽지 못했습니다.")
                        return@launch
                    }

                    screenshot = captureScaledWebViewBitmap(wv)
                    _quizUiState.value = QuizUiState.Solving
                    val decision = quizAiSolver.solveQuiz(snapshotJson, screenshot, goalHint)

                    when (decision.status) {
                        "NO_QUIZ" -> {
                            noQuizStreak++
                            if (_quizAutoNext.value && stepsCompleted > 0 && noQuizStreak < 2) {
                                _quizUiState.value = QuizUiState.Controlling("다음 화면 대기 중… (${stepsCompleted}/${maxSteps})")
                                delay(1_200L)
                                continue
                            }
                            _quizUiState.value = QuizUiState.Info(
                                decision.explanation.ifBlank { "현재 화면에서 풀 수 있는 문제나 게임 버튼을 찾지 못했습니다." },
                            )
                            return@launch
                        }
                        "WAIT" -> {
                            noQuizStreak = 0
                            if (!_quizAutoNext.value) {
                                _quizUiState.value = QuizUiState.Info(
                                    decision.explanation.ifBlank { "화면 전환/애니메이션 진행 중입니다. 잠시 후 다시 실행하세요." },
                                )
                                return@launch
                            }
                            _quizUiState.value = QuizUiState.Controlling("화면 전환 대기 중… (${stepsCompleted}/${maxSteps})")
                            delay(1_100L)
                            stepsCompleted++
                            continue
                        }
                        "NEXT_AVAILABLE" -> {
                            noQuizStreak = 0
                            val btnId = decision.nextButtonId.ifBlank { decision.targetId }
                            if (_quizAutoClick.value && btnId.isNotBlank()) {
                                _quizUiState.value = QuizUiState.Controlling("다음 문제/라운드 클릭 중… (${stepsCompleted + 1}/${maxSteps})")
                                evalJsSuspend(
                                    wv,
                                    QuizPageScripts.executeQuizActionScript(
                                        targetId = btnId,
                                        action = "click",
                                        fillText = "",
                                        badgeLabel = "AI · 다음",
                                    ),
                                )
                                delay(1_100L)
                                stepsCompleted++
                                if (!_quizAutoNext.value) {
                                    _quizUiState.value = QuizUiState.Info("다음 화면으로 이동했습니다.")
                                    return@launch
                                }
                                continue
                            } else if (_quizAutoClick.value && decision.action == "click_xy" && decision.targetX in 0..1000 && decision.targetY in 0..1000) {
                                _quizUiState.value = QuizUiState.Controlling("다음 버튼 좌표 터치 중…")
                                evalJsSuspend(
                                    wv,
                                    QuizPageScripts.executeCoordClickScript(
                                        normX = decision.targetX,
                                        normY = decision.targetY,
                                        doClick = true,
                                        badgeLabel = "AI · 다음",
                                    ),
                                )
                                delay(1_100L)
                                stepsCompleted++
                                if (!_quizAutoNext.value) return@launch
                                continue
                            } else {
                                _quizUiState.value = QuizUiState.Info("다음 문제 버튼이 감지되었습니다.")
                                return@launch
                            }
                        }
                        else -> {
                            noQuizStreak = 0
                            val isCoordAction = decision.action == "click_xy" && decision.targetX in 0..1000 && decision.targetY in 0..1000
                            val isDomAction = decision.targetId.isNotBlank() && decision.action in setOf("click", "fill", "fill_enter")
                            val canExecute = isDomAction || isCoordAction
                            val badge = "AI · ${decision.answerText.ifBlank { decision.fillValue }.take(18)}"

                            if (canExecute) {
                                _quizUiState.value = QuizUiState.Controlling(
                                    when {
                                        !_quizAutoClick.value -> "AI가 정답('${decision.answerText.take(20)}')을 강조 표시 중…"
                                        decision.action == "fill_enter" -> "AI가 '${decision.fillValue.take(18)}' 입력 후 제출 중…"
                                        decision.action == "fill" -> "AI가 '${decision.fillValue.take(18)}' 입력 중…"
                                        isCoordAction -> "AI가 계산된 위치(${decision.targetX},${decision.targetY}) 터치 중…"
                                        else -> "AI가 '${decision.answerText.take(20)}' 클릭 중…"
                                    },
                                )
                                if (isCoordAction) {
                                    evalJsSuspend(
                                        wv,
                                        QuizPageScripts.executeCoordClickScript(
                                            normX = decision.targetX,
                                            normY = decision.targetY,
                                            doClick = _quizAutoClick.value,
                                            badgeLabel = badge,
                                        ),
                                    )
                                } else {
                                    val execAction = if (_quizAutoClick.value) decision.action else "highlight"
                                    evalJsSuspend(
                                        wv,
                                        QuizPageScripts.executeQuizActionScript(
                                            targetId = decision.targetId,
                                            action = execAction,
                                            fillText = decision.fillValue,
                                            badgeLabel = badge,
                                        ),
                                    )
                                }
                            }
                            _quizSolvedCount.update { it + 1 }
                            _quizUiState.value = QuizUiState.Solved(
                                question = decision.question,
                                answerText = decision.answerText.ifBlank { decision.fillValue },
                                explanation = decision.explanation,
                                confidence = decision.confidence,
                                didClick = _quizAutoClick.value && canExecute,
                            )
                            stepsCompleted++

                            if (!_quizAutoNext.value || !_quizAutoClick.value || !canExecute) {
                                return@launch
                            }

                            // Continuous auto-play: if an explicit nextButtonId exists for classic quiz pages, click it after a brief pause;
                            // otherwise re-scan immediately so rapid math games keep advancing seamlessly without a Next button.
                            delay(1_150L)
                            if (!_quizModeEnabled.value || !_quizAutoNext.value) return@launch

                            if (decision.nextButtonId.isNotBlank() && decision.nextButtonId != decision.targetId) {
                                _quizUiState.value = QuizUiState.Controlling("다음 문제 버튼 클릭 중… (${stepsCompleted}/${maxSteps})")
                                evalJsSuspend(
                                    wv,
                                    QuizPageScripts.executeQuizActionScript(
                                        targetId = decision.nextButtonId,
                                        action = "click",
                                        fillText = "",
                                        badgeLabel = "AI · 다음",
                                    ),
                                )
                                delay(950L)
                            }
                        }
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(QUIZ_TAG, "Quiz AI request timed out", e)
                    _quizUiState.value = QuizUiState.Error("AI 응답 시간이 초과되었습니다. 네트워크를 확인하고 다시 시도하세요.")
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(QUIZ_TAG, "Quiz AI solve failed", e)
                    _quizUiState.value = QuizUiState.Error(
                        formatAiErrorWithAppCheckDiagnosis(
                            e,
                            "AI 화면 제어 중 오류가 발생했습니다.",
                        ),
                    )
                    return@launch
                } finally {
                    screenshot?.recycle()
                }
            }
            if (stepsCompleted >= maxSteps && _quizAutoNext.value) {
                _quizUiState.value = QuizUiState.Info("연속 자동 실행 ${maxSteps}단계를 마쳤습니다. 계속하려면 다시 시작하세요.")
            }
        }
    }

    private suspend fun evalJsSuspend(wv: WebView, script: String): String =
        suspendCancellableCoroutine { cont ->
            wv.post {
                if (!cont.isActive) return@post
                wv.evaluateJavascript(script) { raw ->
                    if (!cont.isActive) return@evaluateJavascript
                    val decoded = if (raw == null || raw == "null") {
                        ""
                    } else {
                        runCatching { JSONObject("{\"v\":$raw}").optString("v", "") }.getOrDefault(raw)
                    }
                    cont.resume(decoded)
                }
            }
        }

    private fun captureScaledWebViewBitmap(wv: WebView): Bitmap? = runCatching {
        val w = wv.width
        val h = wv.height
        if (w <= 0 || h <= 0) return null
        val maxSide = 960f
        val scale = (maxSide / maxOf(w, h).toFloat()).coerceAtMost(1f)
        val outW = (w * scale).toInt().coerceAtLeast(1)
        val outH = (h * scale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
        wv.draw(canvas)
        bmp
    }.getOrNull()

    // AI Website Summarizer (Firebase AI Logic streaming)
    fun openSummaryAndRun() {
        val tab = activeTab()
        if (tab.isStartPage || webViews[tab.id] == null) {
            showToast("먼저 요약할 웹페이지를 열어주세요")
            return
        }
        _showSummaryDialog.value = true
        summarizeCurrentPage()
    }

    fun dismissSummaryDialog() {
        _showSummaryDialog.value = false
    }

    fun summarizeCurrentPage() {
        val tab = activeTab()
        val wv = webViews[tab.id]
        if (wv == null || tab.isStartPage) {
            _summaryUiState.value = SummaryUiState.Error("열린 웹페이지가 없습니다.")
            return
        }
        summaryJob?.cancel()
        _summaryUiState.value = SummaryUiState.Loading
        summaryJob = viewModelScope.launch {
            try {
                val payloadJson = evalJsSuspend(wv, WebAiAssistant.extractPageTextScript())
                if (payloadJson.isBlank()) {
                    _summaryUiState.value = SummaryUiState.Error("웹페이지 본문을 추출하지 못했습니다.")
                    return@launch
                }
                val parsed = JSONObject(payloadJson)
                val title = parsed.optString("title", tab.title)
                val url = parsed.optString("url", tab.url)
                val text = parsed.optString("text", "")
                if (text.length < 20) {
                    _summaryUiState.value = SummaryUiState.Error("요약할 만한 텍스트가 충분하지 않습니다.")
                    return@launch
                }
                val full = webAiAssistant.summarizePageStreaming(
                    title = title,
                    url = url,
                    pageText = text,
                    onPartial = { partial ->
                        _summaryUiState.value = SummaryUiState.Streaming(partial)
                    },
                )
                _summaryUiState.value = SummaryUiState.Success(full)
            } catch (e: TimeoutCancellationException) {
                Log.e(QUIZ_TAG, "Summary timed out", e)
                _summaryUiState.value = SummaryUiState.Error("요약 응답 시간이 초과되었습니다. 다시 시도해주세요.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(QUIZ_TAG, "Summary failed", e)
                _summaryUiState.value = SummaryUiState.Error(
                    formatAiErrorWithAppCheckDiagnosis(
                        e,
                        "웹페이지 요약 중 오류가 발생했습니다.",
                    ),
                )
            }
        }
    }

    // AI Game Developer / Debug Sandbox Mode (strictly in-app WebView JS console scope)
    fun setGameDevModeEnabled(enabled: Boolean) {
        _gameDevModeEnabled.value = enabled
        if (enabled && _quizModeEnabled.value) {
            setQuizModeEnabled(false)
        }
        if (!enabled) {
            gameDevJob?.cancel()
            _gameDevUiState.value = GameDevUiState.Idle
        }
    }

    fun openGameLab() {
        setGameDevModeEnabled(true)
        navigateTo(GameSandboxHtml.GAME_LAB_URL)
        _gameDevUiState.value = GameDevUiState.Idle
        showToast("게임 디버그 실습실 열림")
    }

    fun applyGameDebugRequest(requestText: String, autoExecute: Boolean) {
        val tab = activeTab()
        val wv = webViews[tab.id]
        if (wv == null || tab.isStartPage) {
            _gameDevUiState.value = GameDevUiState.Error("먼저 게임 웹페이지나 실습실을 열어주세요.")
            return
        }
        val cleanRequest = requestText.trim()
        if (cleanRequest.isEmpty()) return
        gameDevJob?.cancel()
        gameDevJob = viewModelScope.launch {
            try {
                _gameDevUiState.value = GameDevUiState.Inspecting
                val snapshot = evalJsSuspend(wv, WebAiAssistant.inspectGameStateScript())
                _gameDevUiState.value = GameDevUiState.Generating
                val patch = webAiAssistant.generateGameDebugPatch(cleanRequest, snapshot)
                _lastGamePatch.value = patch
                if (autoExecute && patch.jsCode.isNotBlank()) {
                    executeRawGameJs(wv, patch.jsCode)
                    _gameDevUiState.value = GameDevUiState.Ready(patch, "실행 완료")
                    showToast("게임 디버그 스크립트 실행됨")
                } else {
                    _gameDevUiState.value = GameDevUiState.Ready(patch, "생성 완료")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(QUIZ_TAG, "Game dev AI timed out", e)
                _gameDevUiState.value = GameDevUiState.Error("AI 응답 시간이 초과되었습니다. 다시 시도해주세요.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(QUIZ_TAG, "Game dev AI failed", e)
                _gameDevUiState.value = GameDevUiState.Error(
                    formatAiErrorWithAppCheckDiagnosis(
                        e,
                        "디버그 스크립트 생성 실패",
                    ),
                )
            }
        }
    }

    fun runLastGameJs(jsCode: String) {
        val wv = webViews[_activeTabId.value] ?: return
        if (jsCode.isBlank()) return
        executeRawGameJs(wv, jsCode)
        showToast("스크립트 재실행됨")
    }

    fun revertGamePatch(revertJs: String) {
        val wv = webViews[_activeTabId.value] ?: return
        if (revertJs.isBlank()) return
        executeRawGameJs(wv, revertJs)
        showToast("기본값으로 복구됨")
    }

    private fun executeRawGameJs(wv: WebView, jsCode: String) {
        appendConsole(ConsoleLevel.COMMAND, "[GameDev] $jsCode", "GameDev", 0)
        wv.evaluateJavascript(jsCode) { result ->
            if (!result.isNullOrBlank() && result != "null") {
                appendConsole(ConsoleLevel.RESULT, result, "GameDev", 0)
            }
        }
    }

    fun saveGeminiApiKeys(keys: List<String>, useDirectKeys: Boolean, selectedModel: String) {
        val failures = geminiKeyStore.saveKeys(keys, useDirectKeys, selectedModel)
        _geminiKeyTestResult.value = null
        val count = geminiKeyStore.snapshot.value.configuredCount
        showToast(
            when {
                failures > 0 -> "일부 키(${failures}개) 암호화 저장 실패 — 다시 시도하세요"
                count > 0 -> "Gemini API 키 ${count}/${MAX_GEMINI_KEYS}개 저장됨 · 실패 시 자동 전환"
                else -> "저장된 API 키 없음 (기본 모드로 전환됨)"
            },
        )
    }

    fun clearAllGeminiApiKeys() {
        geminiKeyStore.clearAllKeys()
        _geminiKeyTestResult.value = null
        showToast("저장된 Gemini API 키가 모두 삭제됨")
    }

    fun refreshGeminiModels(unsavedKeys: List<String>, useDirectKeys: Boolean, selectedModel: String) {
        geminiKeyStore.saveKeys(unsavedKeys, useDirectKeys, selectedModel)
        viewModelScope.launch {
            _geminiModelsLoading.value = true
            try {
                val models = geminiDirectClient.fetchAvailableModels()
                _availableGeminiModels.value = models
                showToast("사용 가능한 모델 ${models.size - 1}개 불러옴")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast("모델 목록 불러오기 실패: ${e.localizedMessage ?: "키 확인"}")
            } finally {
                _geminiModelsLoading.value = false
            }
        }
    }

    fun testGeminiApiKeys(unsavedKeys: List<String>, useDirectKeys: Boolean, selectedModel: String) {
        geminiKeyStore.saveKeys(unsavedKeys, useDirectKeys, selectedModel)
        viewModelScope.launch {
            _geminiKeyTesting.value = true
            _geminiKeyTestResult.value = null
            try {
                _geminiKeyTestResult.value = geminiDirectClient.testAllKeys()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _geminiKeyTestResult.value = GeminiKeyTestResult(
                    workingSlotIndex = null,
                    workingModel = null,
                    summaryMessage = "테스트 실패: ${e.localizedMessage ?: "오류"}",
                    slotDetails = emptyList(),
                )
            } finally {
                _geminiKeyTesting.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        quizJob?.cancel()
        summaryJob?.cancel()
        gameDevJob?.cancel()
        torConnectJob?.cancel()
        builtInTorEngine.stop()
        TorProxyManager.clearProxy(getApplication())
        dismissPendingJsDialog()
        webViews.values.forEach { it.destroy() }
        webViews.clear()
    }
}
