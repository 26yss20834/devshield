package com.example.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ConsoleLevel
import com.example.data.DevToolsDockMode
import com.example.data.DevToolsTab
import com.example.engine.TorProxyManager
import com.example.engine.UrlUtils
import com.example.firebase.getAppCheckDiagnosticStatus
import com.example.firebase.saveAppCheckSettingsAndRestart
import com.example.ui.browser.AppCheckSetupDialog
import com.example.ui.browser.AppFeatureCheckDialog
import com.example.ui.browser.BookmarksHistoryDialog
import com.example.ui.browser.BottomToolbar
import com.example.ui.browser.ChromeSiteDialogOverlay
import com.example.ui.browser.GameDevModeOverlay
import com.example.ui.browser.GeminiApiKeysDialog
import com.example.ui.browser.PageSummaryDialog
import com.example.ui.browser.QuickMenuSheet
import com.example.ui.browser.QuizModeOverlay
import com.example.ui.browser.ShieldQuickDialog
import com.example.ui.browser.StartPageView
import com.example.ui.browser.TabSwitcherSheet
import com.example.ui.browser.TabletBookmarksBar
import com.example.ui.browser.TabletTabStrip
import com.example.ui.browser.TabletToolbar
import com.example.ui.browser.TopAddressBar
import com.example.ui.browser.TorSettingsDialog
import com.example.ui.devtools.DevToolsPanel

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val activeTab = remember(tabs, activeTabId) { tabs.firstOrNull { it.id == activeTabId } ?: tabs.first() }

    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val isUrlFocused by viewModel.isUrlFocused.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val customRules by viewModel.customRules.collectAsStateWithLifecycle()
    val whitelistedSites by viewModel.whitelistedSites.collectAsStateWithLifecycle()

    val isDevToolsOpen by viewModel.isDevToolsOpen.collectAsStateWithLifecycle()
    val activeDevToolsTab by viewModel.activeDevToolsTab.collectAsStateWithLifecycle()
    val isInspectMode by viewModel.isInspectMode.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val consoleFilterText by viewModel.consoleFilterText.collectAsStateWithLifecycle()
    val consoleFilterPreset by viewModel.consoleFilterPreset.collectAsStateWithLifecycle()
    val commandHistory by viewModel.commandHistory.collectAsStateWithLifecycle()
    val networkEntries by viewModel.networkEntries.collectAsStateWithLifecycle()
    val networkRecording by viewModel.networkRecording.collectAsStateWithLifecycle()
    val networkFilterText by viewModel.networkFilterText.collectAsStateWithLifecycle()
    val networkFilterChip by viewModel.networkFilterChip.collectAsStateWithLifecycle()
    val selectedNetworkEntry by viewModel.selectedNetworkEntry.collectAsStateWithLifecycle()
    val domNodes by viewModel.domNodes.collectAsStateWithLifecycle()
    val selectedDomDetail by viewModel.selectedDomDetail.collectAsStateWithLifecycle()
    val pageSource by viewModel.pageSource.collectAsStateWithLifecycle()
    val activeStorageScope by viewModel.activeStorageScope.collectAsStateWithLifecycle()
    val storageEntries by viewModel.storageEntries.collectAsStateWithLifecycle()
    val sessionBlockedTotal by viewModel.sessionBlockedTotal.collectAsStateWithLifecycle()
    val categoryCounts by viewModel.categoryCounts.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val activeJsDialog by viewModel.activeJsDialog.collectAsStateWithLifecycle()
    val torStatus by viewModel.torStatus.collectAsStateWithLifecycle()
    val torStatusMessage by viewModel.torStatusMessage.collectAsStateWithLifecycle()
    val torExitInfo by viewModel.torExitInfo.collectAsStateWithLifecycle()
    val torRotating by viewModel.torRotating.collectAsStateWithLifecycle()
    val showTorDialog by viewModel.showTorDialog.collectAsStateWithLifecycle()
    val quizModeEnabled by viewModel.quizModeEnabled.collectAsStateWithLifecycle()
    val quizUiState by viewModel.quizUiState.collectAsStateWithLifecycle()
    val quizAutoClick by viewModel.quizAutoClick.collectAsStateWithLifecycle()
    val quizAutoNext by viewModel.quizAutoNext.collectAsStateWithLifecycle()
    val quizSolvedCount by viewModel.quizSolvedCount.collectAsStateWithLifecycle()
    val showSummaryDialog by viewModel.showSummaryDialog.collectAsStateWithLifecycle()
    val summaryUiState by viewModel.summaryUiState.collectAsStateWithLifecycle()
    val gameDevModeEnabled by viewModel.gameDevModeEnabled.collectAsStateWithLifecycle()
    val gameDevUiState by viewModel.gameDevUiState.collectAsStateWithLifecycle()
    val lastGamePatch by viewModel.lastGamePatch.collectAsStateWithLifecycle()
    val geminiKeySnapshot by viewModel.geminiKeySnapshot.collectAsStateWithLifecycle()
    val geminiKeyTesting by viewModel.geminiKeyTesting.collectAsStateWithLifecycle()
    val geminiKeyTestResult by viewModel.geminiKeyTestResult.collectAsStateWithLifecycle()
    val availableGeminiModels by viewModel.availableGeminiModels.collectAsStateWithLifecycle()
    val geminiModelsLoading by viewModel.geminiModelsLoading.collectAsStateWithLifecycle()

    var showTabsSheet by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showShieldDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showGeminiKeysDialog by remember { mutableStateOf(false) }
    var showAppCheckDialog by remember { mutableStateOf(false) }
    var showAppInfoDialog by remember { mutableStateOf(false) }
    var bookmarksDialogInitialTab by remember { mutableIntStateOf(0) }
    var devToolsHeightFraction by remember { mutableFloatStateOf(0.50f) }
    var devToolsWidthFraction by remember { mutableFloatStateOf(0.46f) }

    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val isBookmarked = remember(bookmarks, activeTab.url) {
        bookmarks.any { it.url == activeTab.url }
    }
    val isWhitelisted = remember(whitelistedSites, activeTab.url) {
        val domain = UrlUtils.extractDomain(activeTab.url).lowercase()
        whitelistedSites.any { it.domain == domain }
    }
    val consoleErrorCount = remember(consoleLogs) {
        consoleLogs.count { it.level == ConsoleLevel.ERROR }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
        }
    }

    // Natural Android Back handling chain
    BackHandler(enabled = activeJsDialog != null || showTabsSheet || showMenuSheet || showShieldDialog || showBookmarksDialog || showGeminiKeysDialog || showAppCheckDialog || showAppInfoDialog || isInspectMode || isDevToolsOpen || (!activeTab.isStartPage)) {
        when {
            activeJsDialog != null -> viewModel.cancelJsDialog(false)
            showTabsSheet -> showTabsSheet = false
            showMenuSheet -> showMenuSheet = false
            showShieldDialog -> showShieldDialog = false
            showBookmarksDialog -> showBookmarksDialog = false
            showGeminiKeysDialog -> showGeminiKeysDialog = false
            showAppCheckDialog -> showAppCheckDialog = false
            showAppInfoDialog -> showAppInfoDialog = false
            isInspectMode -> viewModel.setInspectMode(false)
            isDevToolsOpen -> viewModel.closeDevTools()
            else -> viewModel.goBack()
        }
    }

    val copyHelper: (String) -> Unit = { text ->
        clipboard.setText(AnnotatedString(text))
        viewModel.showToast("클립보드에 복사됨")
    }

    val cs = MaterialTheme.colorScheme

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when {
                        event.key == Key.F12 || (event.isCtrlPressed && event.isShiftPressed && event.key == Key.I) -> {
                            viewModel.toggleDevTools()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.T -> {
                            viewModel.createNewTab(isSecret = false)
                            true
                        }
                        event.isCtrlPressed && event.key == Key.W -> {
                            viewModel.closeTab(activeTab.id)
                            true
                        }
                        event.key == Key.F5 || (event.isCtrlPressed && event.key == Key.R) -> {
                            viewModel.reloadOrStop()
                            true
                        }
                        event.key == Key.Escape && activeJsDialog != null -> {
                            viewModel.cancelJsDialog(false)
                            true
                        }
                        event.key == Key.Escape && isInspectMode -> {
                            viewModel.setInspectMode(false)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            },
    ) {
        val isTablet = maxWidth >= 600.dp
        val isLargeTablet = maxWidth >= 780.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isTablet) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier),
        ) {
            if (isTablet) {
                TabletTabStrip(
                    tabs = tabs,
                    activeTabId = activeTab.id,
                    onSelectTab = viewModel::switchTab,
                    onCloseTab = viewModel::closeTab,
                    onNewTab = { isSecret -> viewModel.createNewTab(isSecret = isSecret) },
                )
                TabletToolbar(
                    tab = activeTab,
                    urlInput = urlInput,
                    isUrlFocused = isUrlFocused,
                    isBookmarked = isBookmarked,
                    isWhitelisted = isWhitelisted,
                    adBlockEnabled = prefs.adBlockEnabled,
                    devModeEnabled = prefs.devModeEnabled,
                    torEnabled = prefs.torEnabled,
                    torStatus = torStatus,
                    quizModeEnabled = quizModeEnabled,
                    gameDevModeEnabled = gameDevModeEnabled,
                    isDevToolsOpen = isDevToolsOpen,
                    consoleErrorCount = consoleErrorCount,
                    isInspectMode = isInspectMode,
                    onBack = viewModel::goBack,
                    onForward = viewModel::goForward,
                    onHome = viewModel::goHome,
                    onReloadOrStop = viewModel::reloadOrStop,
                    onUrlChange = viewModel::onUrlInputChange,
                    onUrlFocusChange = viewModel::onUrlFocusChange,
                    onSubmitUrl = viewModel::navigateTo,
                    onToggleBookmark = viewModel::toggleBookmarkCurrent,
                    onShieldClick = { showShieldDialog = true },
                    onToggleAdBlockEnabled = viewModel::setAdBlockEnabled,
                    onToggleDevModeEnabled = viewModel::setDevModeEnabled,
                    onToggleTorEnabled = viewModel::setTorEnabled,
                    onOpenTorSettings = viewModel::openTorSettings,
                    onToggleQuizMode = viewModel::setQuizModeEnabled,
                    onOpenSummary = viewModel::openSummaryAndRun,
                    onToggleGameDevMode = { viewModel.setGameDevModeEnabled(!gameDevModeEnabled) },
                    onToggleDevTools = viewModel::toggleDevTools,
                    onOpenMenu = { showMenuSheet = true },
                    onCancelInspect = { viewModel.setInspectMode(false) },
                )
                // Chrome PC Bookmarks Bar
                TabletBookmarksBar(
                    speedDials = viewModel.speedDials,
                    bookmarks = bookmarks,
                    onNavigate = viewModel::navigateTo,
                )
            } else {
                TopAddressBar(
                    tab = activeTab,
                    urlInput = urlInput,
                    isUrlFocused = isUrlFocused,
                    isBookmarked = isBookmarked,
                    isWhitelisted = isWhitelisted,
                    adBlockEnabled = prefs.adBlockEnabled,
                    torEnabled = prefs.torEnabled,
                    torStatus = torStatus,
                    quizModeEnabled = quizModeEnabled,
                    isInspectMode = isInspectMode,
                    onUrlChange = viewModel::onUrlInputChange,
                    onUrlFocusChange = viewModel::onUrlFocusChange,
                    onSubmitUrl = viewModel::navigateTo,
                    onReloadOrStop = viewModel::reloadOrStop,
                    onToggleBookmark = viewModel::toggleBookmarkCurrent,
                    onShieldClick = { showShieldDialog = true },
                    onTorClick = viewModel::openTorSettings,
                    onToggleQuizMode = { viewModel.setQuizModeEnabled(!quizModeEnabled) },
                    onCancelInspect = { viewModel.setInspectMode(false) },
                )
            }

            // Main workspace: Adaptive WebView + Chrome PC DevTools Docking + Floating JS Site Dialog
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(cs.background),
            ) {
                val totalHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

                val effectiveDock = when {
                    !isDevToolsOpen || !prefs.devModeEnabled -> null
                    prefs.devToolsDockMode == DevToolsDockMode.FULLSCREEN -> DevToolsDockMode.FULLSCREEN
                    prefs.devToolsDockMode == DevToolsDockMode.RIGHT -> DevToolsDockMode.RIGHT
                    isLargeTablet -> DevToolsDockMode.RIGHT
                    else -> DevToolsDockMode.BOTTOM
                }

                val webArea: @Composable (Modifier) -> Unit = { mod ->
                    Box(modifier = mod) {
                        if (activeTab.isStartPage) {
                            StartPageView(
                                isSecret = activeTab.isSecret,
                                adBlockEnabled = prefs.adBlockEnabled,
                                devModeEnabled = prefs.devModeEnabled,
                                torEnabled = prefs.torEnabled,
                                torStatus = torStatus,
                                adBlockMode = prefs.adBlockMode,
                                sessionBlockedTotal = sessionBlockedTotal,
                                speedDials = viewModel.speedDials,
                                recentHistory = history,
                                onToggleAdBlock = viewModel::setAdBlockEnabled,
                                onToggleDevMode = viewModel::setDevModeEnabled,
                                onToggleTor = viewModel::setTorEnabled,
                                onOpenTorSettings = viewModel::openTorSettings,
                                onNavigate = viewModel::navigateTo,
                                onOpenDevTools = viewModel::toggleDevTools,
                            )
                        } else {
                            key(activeTab.id) {
                                AndroidView(
                                    factory = { ctx ->
                                        val container = FrameLayout(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                            )
                                        }
                                        val wv = viewModel.getOrCreateWebView(activeTab.id)
                                        (wv.parent as? ViewGroup)?.removeView(wv)
                                        container.addView(
                                            wv,
                                            FrameLayout.LayoutParams(
                                                FrameLayout.LayoutParams.MATCH_PARENT,
                                                FrameLayout.LayoutParams.MATCH_PARENT,
                                            ),
                                        )
                                        container
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        if (activeTab.pageError != null && !activeTab.isStartPage) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                color = cs.surface,
                                shape = RoundedCornerShape(22.dp),
                                tonalElevation = 2.dp,
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(Icons.Filled.CloudOff, contentDescription = null, tint = cs.error, modifier = Modifier.size(40.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Text("페이지를 열 수 없습니다", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = activeTab.pageError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = viewModel::reloadOrStop) { Text("다시 시도") }
                                        OutlinedButton(onClick = { viewModel.navigateTo(UrlUtils.LAB_URL) }) { Text("Test Lab 열기") }
                                    }
                                }
                            }
                        }
                    }
                }

                val devToolsArea: @Composable (Modifier) -> Unit = { mod ->
                    DevToolsPanel(
                        activeTab = activeDevToolsTab,
                        dockMode = effectiveDock ?: prefs.devToolsDockMode,
                        isInspectMode = isInspectMode,
                        desktopMode = prefs.desktopMode,
                        browserTab = activeTab,
                        prefs = prefs,
                        consoleLogs = consoleLogs,
                        consoleFilterText = consoleFilterText,
                        consoleFilterPreset = consoleFilterPreset,
                        commandHistory = commandHistory,
                        networkEntries = networkEntries,
                        networkRecording = networkRecording,
                        networkFilterText = networkFilterText,
                        networkFilterChip = networkFilterChip,
                        selectedNetworkEntry = selectedNetworkEntry,
                        domNodes = domNodes,
                        selectedDomDetail = selectedDomDetail,
                        pageSource = pageSource,
                        activeStorageScope = activeStorageScope,
                        storageEntries = storageEntries,
                        sessionBlockedTotal = sessionBlockedTotal,
                        categoryCounts = categoryCounts,
                        isWhitelisted = isWhitelisted,
                        customRules = customRules,
                        onSelectTab = viewModel::selectDevToolsTab,
                        onToggleInspectMode = { viewModel.setInspectMode(!isInspectMode) },
                        onToggleDesktopMode = { viewModel.setDesktopMode(!prefs.desktopMode) },
                        onSelectDockMode = viewModel::setDockMode,
                        onDragResize = { deltaY ->
                            val next = devToolsHeightFraction - (deltaY / totalHeightPx)
                            devToolsHeightFraction = next.coerceIn(0.28f, 0.84f)
                        },
                        onClose = viewModel::closeDevTools,
                        onClearConsole = viewModel::clearConsole,
                        onConsoleFilterTextChange = viewModel::setConsoleFilterText,
                        onConsoleFilterPresetChange = viewModel::setConsoleFilterPreset,
                        onToggleConsolePreserveLog = viewModel::setConsolePreserveLog,
                        onRunJsCommand = viewModel::runConsoleCommand,
                        onToggleNetworkRecord = viewModel::toggleNetworkRecording,
                        onClearNetwork = viewModel::clearNetwork,
                        onNetworkFilterTextChange = viewModel::setNetworkFilterText,
                        onNetworkFilterChipChange = viewModel::setNetworkFilterChip,
                        onToggleNetworkPreserveLog = viewModel::setNetworkPreserveLog,
                        onToggleDisableCache = viewModel::setDisableCache,
                        onSelectNetworkEntry = viewModel::selectNetworkEntry,
                        onRefreshDom = viewModel::refreshDomTree,
                        onToggleDomExpand = viewModel::toggleDomNodeExpand,
                        onInspectElement = viewModel::inspectElement,
                        onClearHighlight = viewModel::clearElementHighlight,
                        onApplyInlineStyle = viewModel::applyInlineStyle,
                        onHideElement = viewModel::hideElementAndRule,
                        onOpenPageSource = viewModel::fetchPageSource,
                        onClosePageSource = viewModel::closePageSource,
                        onSelectStorageScope = viewModel::selectStorageScope,
                        onRefreshStorage = viewModel::refreshStorage,
                        onSetStorageItem = viewModel::setStorageItem,
                        onRemoveStorageItem = viewModel::removeStorageItem,
                        onClearStorageScope = viewModel::clearStorageScope,
                        onToggleAdBlockEnabled = viewModel::setAdBlockEnabled,
                        onSetAdBlockMode = viewModel::setAdBlockMode,
                        onToggleWhitelist = viewModel::toggleCurrentSiteWhitelist,
                        onToggleCosmeticFilter = viewModel::setCosmeticFilter,
                        onAddCustomRule = viewModel::addCustomRule,
                        onToggleCustomRule = viewModel::toggleCustomRule,
                        onDeleteCustomRule = viewModel::deleteCustomRule,
                        onCopyText = copyHelper,
                        modifier = mod,
                    )
                }

                when (effectiveDock) {
                    null -> webArea(Modifier.fillMaxSize())
                    DevToolsDockMode.FULLSCREEN -> devToolsArea(Modifier.fillMaxSize())
                    DevToolsDockMode.RIGHT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            webArea(Modifier.weight((1f - devToolsWidthFraction).coerceAtLeast(0.28f)).fillMaxHeight())
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .fillMaxHeight()
                                    .background(cs.outlineVariant.copy(alpha = 0.55f))
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures { _, dragAmount ->
                                            val next = devToolsWidthFraction - (dragAmount / totalWidthPx)
                                            devToolsWidthFraction = next.coerceIn(0.30f, 0.72f)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(42.dp)
                                        .background(cs.onSurfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(2.dp)),
                                )
                            }
                            devToolsArea(Modifier.weight(devToolsWidthFraction).fillMaxHeight())
                        }
                    }
                    DevToolsDockMode.BOTTOM -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            webArea(Modifier.weight((1f - devToolsHeightFraction).coerceAtLeast(0.16f)).fillMaxWidth())
                            AnimatedVisibility(
                                visible = isDevToolsOpen,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                                modifier = Modifier.weight(devToolsHeightFraction).fillMaxWidth(),
                            ) {
                                devToolsArea(Modifier.fillMaxSize())
                            }
                        }
                    }
                }

                // Authentic Chrome PC floating top-center JS site dialog ("<site> 내용:")
                ChromeSiteDialogOverlay(
                    dialog = activeJsDialog,
                    onConfirm = viewModel::confirmJsDialog,
                    onCancel = viewModel::cancelJsDialog,
                )

                // Floating AI Quiz Mode remote-control HUD (in-app WebView control only)
                QuizModeOverlay(
                    visible = quizModeEnabled,
                    uiState = quizUiState,
                    autoClick = quizAutoClick,
                    autoNext = quizAutoNext,
                    solvedCount = quizSolvedCount,
                    isStartPage = activeTab.isStartPage,
                    onToggleAutoClick = viewModel::setQuizAutoClick,
                    onToggleAutoNext = viewModel::setQuizAutoNext,
                    onSolveNow = { hint -> viewModel.solveCurrentPageQuiz(hint) },
                    onStop = viewModel::stopQuizControl,
                    onOpenQuizLab = viewModel::openQuizLab,
                    onOpenAppCheckSetup = { showGeminiKeysDialog = true },
                    onCloseMode = { viewModel.setQuizModeEnabled(false) },
                    modifier = Modifier.align(if (isTablet) Alignment.BottomEnd else Alignment.BottomCenter),
                )

                // Floating AI Game Developer / Debug Mode HUD (local/in-app WebView console scope)
                GameDevModeOverlay(
                    visible = gameDevModeEnabled,
                    uiState = gameDevUiState,
                    lastPatch = lastGamePatch,
                    isStartPage = activeTab.isStartPage,
                    onGenerateAndRun = viewModel::applyGameDebugRequest,
                    onRunPatch = viewModel::runLastGameJs,
                    onRevertPatch = viewModel::revertGamePatch,
                    onOpenGameLab = viewModel::openGameLab,
                    onOpenAppCheckSetup = { showGeminiKeysDialog = true },
                    onCloseMode = { viewModel.setGameDevModeEnabled(false) },
                    modifier = Modifier.align(if (isTablet) Alignment.BottomEnd else Alignment.BottomCenter),
                )
            }

            if (!isTablet) {
                BottomToolbar(
                    canGoBack = activeTab.canGoBack || !activeTab.isStartPage,
                    canGoForward = activeTab.canGoForward,
                    tabCount = tabs.size,
                    devModeEnabled = prefs.devModeEnabled,
                    isDevToolsOpen = isDevToolsOpen,
                    consoleErrorCount = consoleErrorCount,
                    onBack = viewModel::goBack,
                    onForward = viewModel::goForward,
                    onHome = viewModel::goHome,
                    onToggleDevTools = viewModel::toggleDevTools,
                    onOpenTabs = { showTabsSheet = true },
                    onOpenMenu = { showMenuSheet = true },
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isTablet) 16.dp else 68.dp),
        )
    }

    if (showTabsSheet) {
        TabSwitcherSheet(
            tabs = tabs,
            activeTabId = activeTab.id,
            onSelectTab = viewModel::switchTab,
            onCloseTab = viewModel::closeTab,
            onNewTab = { isSecret -> viewModel.createNewTab(isSecret = isSecret) },
            onDismiss = { showTabsSheet = false },
        )
    }

    if (showMenuSheet) {
        QuickMenuSheet(
            prefs = prefs,
            torStatus = torStatus,
            quizModeEnabled = quizModeEnabled,
            gameDevModeEnabled = gameDevModeEnabled,
            sessionBlockedTotal = sessionBlockedTotal,
            configuredGeminiKeys = geminiKeySnapshot.configuredCount,
            onOpenDevTools = { if (!isDevToolsOpen) viewModel.toggleDevTools() },
            onOpenTorSettings = viewModel::openTorSettings,
            onOpenBookmarks = { bookmarksDialogInitialTab = 0; showBookmarksDialog = true },
            onOpenHistory = { bookmarksDialogInitialTab = 1; showBookmarksDialog = true },
            onOpenLab = { viewModel.navigateTo(UrlUtils.LAB_URL) },
            onOpenQuizLab = viewModel::openQuizLab,
            onOpenSummary = viewModel::openSummaryAndRun,
            onOpenGameDevMode = { viewModel.setGameDevModeEnabled(true) },
            onOpenGameLab = viewModel::openGameLab,
            onOpenGeminiKeys = { showGeminiKeysDialog = true },
            onOpenAppCheckSettings = { showAppCheckDialog = true },
            onOpenAppCheckInfo = { showAppInfoDialog = true },
            onToggleAdBlockEnabled = viewModel::setAdBlockEnabled,
            onToggleDevModeEnabled = viewModel::setDevModeEnabled,
            onToggleTorEnabled = viewModel::setTorEnabled,
            onToggleQuizMode = viewModel::setQuizModeEnabled,
            onToggleDesktopMode = viewModel::setDesktopMode,
            onToggleJavascript = viewModel::setJavascriptEnabled,
            onSetThemeMode = viewModel::setThemeMode,
            onSetAdBlockMode = viewModel::setAdBlockMode,
            onSetSearchEngine = viewModel::setSearchEngine,
            onSetUserAgent = viewModel::setUserAgentPreset,
            onClearData = viewModel::clearBrowsingData,
            onDismiss = { showMenuSheet = false },
        )
    }

    if (showShieldDialog) {
        ShieldQuickDialog(
            tab = activeTab,
            adBlockEnabled = prefs.adBlockEnabled,
            mode = prefs.adBlockMode,
            isWhitelisted = isWhitelisted,
            torEnabled = prefs.torEnabled,
            torStatus = torStatus,
            onToggleAdBlockEnabled = viewModel::setAdBlockEnabled,
            onToggleWhitelist = viewModel::toggleCurrentSiteWhitelist,
            onSetMode = viewModel::setAdBlockMode,
            onToggleTorEnabled = viewModel::setTorEnabled,
            onOpenTorSettings = viewModel::openTorSettings,
            onOpenAdBlockTab = {
                if (!prefs.devModeEnabled) viewModel.setDevModeEnabled(true)
                if (!isDevToolsOpen) viewModel.toggleDevTools()
                viewModel.selectDevToolsTab(DevToolsTab.ADBLOCK)
            },
            onDismiss = { showShieldDialog = false },
        )
    }

    if (showTorDialog) {
        TorSettingsDialog(
            prefs = prefs,
            torStatus = torStatus,
            statusMessage = torStatusMessage,
            torExitInfo = torExitInfo,
            torRotating = torRotating,
            onToggleTor = viewModel::setTorEnabled,
            onRetryTor = viewModel::retryTorConnection,
            onSelectEngineMode = viewModel::setTorEngineMode,
            onRequestNewIp = viewModel::requestNewTorIp,
            onRefreshIp = viewModel::refreshTorExitIp,
            onSaveAndApplyExternal = viewModel::saveAndApplyTorProxy,
            onOpenOrbot = viewModel::openOrbotApp,
            onOpenTorCheck = { viewModel.navigateTo(TorProxyManager.TOR_CHECK_URL) },
            onDismiss = viewModel::dismissTorSettings,
        )
    }

    if (showBookmarksDialog) {
        BookmarksHistoryDialog(
            initialTab = bookmarksDialogInitialTab,
            bookmarks = bookmarks,
            history = history,
            onNavigate = viewModel::navigateTo,
            onRemoveBookmark = viewModel::removeBookmark,
            onClearHistory = viewModel::clearHistory,
            onDismiss = { showBookmarksDialog = false },
        )
    }

    if (showSummaryDialog) {
        PageSummaryDialog(
            pageTitle = activeTab.title,
            uiState = summaryUiState,
            onRetry = viewModel::summarizeCurrentPage,
            onCopy = copyHelper,
            onOpenAppCheckSetup = { showGeminiKeysDialog = true },
            onDismiss = viewModel::dismissSummaryDialog,
        )
    }

    if (showGeminiKeysDialog) {
        GeminiApiKeysDialog(
            snapshot = geminiKeySnapshot,
            availableModels = availableGeminiModels,
            isLoadingModels = geminiModelsLoading,
            isTesting = geminiKeyTesting,
            testResult = geminiKeyTestResult,
            onSave = viewModel::saveGeminiApiKeys,
            onTest = viewModel::testGeminiApiKeys,
            onRefreshModels = viewModel::refreshGeminiModels,
            onClearAll = viewModel::clearAllGeminiApiKeys,
            onOpenAppCheckFallback = {
                showGeminiKeysDialog = false
                showAppCheckDialog = true
            },
            onDismiss = { showGeminiKeysDialog = false },
        )
    }

    if (showAppCheckDialog) {
        val diagnosticStatus = remember(showAppCheckDialog, quizUiState, summaryUiState, gameDevUiState) {
            getAppCheckDiagnosticStatus(context)
        }
        AppCheckSetupDialog(
            status = diagnosticStatus,
            onCopy = copyHelper,
            onSaveAndRestart = { mode, token ->
                showAppCheckDialog = false
                saveAppCheckSettingsAndRestart(context, mode, token)
            },
            onDismiss = { showAppCheckDialog = false },
        )
    }

    if (showAppInfoDialog) {
        val diagnosticStatus = remember(showAppInfoDialog, quizUiState, summaryUiState, gameDevUiState) {
            getAppCheckDiagnosticStatus(context)
        }
        AppFeatureCheckDialog(
            nativeLibDir = context.applicationInfo.nativeLibraryDir.orEmpty(),
            keySnapshot = geminiKeySnapshot,
            appCheckStatus = diagnosticStatus,
            torStatusLabel = torStatus.label,
            onOpenGeminiKeys = {
                showAppInfoDialog = false
                showGeminiKeysDialog = true
            },
            onCopySummary = copyHelper,
            onDismiss = { showAppInfoDialog = false },
        )
    }
}
