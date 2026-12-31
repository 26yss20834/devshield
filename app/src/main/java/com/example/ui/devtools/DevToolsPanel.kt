package com.example.ui.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdBlockMode
import com.example.data.BlockCategory
import com.example.data.BrowserPreferencesState
import com.example.data.ConsoleEntry
import com.example.data.ConsoleFilterPreset
import com.example.data.ConsoleLevel
import com.example.data.DevToolsDockMode
import com.example.data.DevToolsTab
import com.example.data.DomNode
import com.example.data.NetworkEntry
import com.example.data.NetworkFilterChip
import com.example.data.SelectedDomDetail
import com.example.data.StorageEntry
import com.example.data.StorageScope
import com.example.data.TabState
import com.example.data.local.CustomFilterRuleEntity
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.UiFontFamily

@Composable
fun DevToolsPanel(
    activeTab: DevToolsTab,
    dockMode: DevToolsDockMode,
    isInspectMode: Boolean,
    desktopMode: Boolean,
    browserTab: TabState,
    prefs: BrowserPreferencesState,
    // Console
    consoleLogs: List<ConsoleEntry>,
    consoleFilterText: String,
    consoleFilterPreset: ConsoleFilterPreset,
    commandHistory: List<String>,
    // Network
    networkEntries: List<NetworkEntry>,
    networkRecording: Boolean,
    networkFilterText: String,
    networkFilterChip: NetworkFilterChip,
    selectedNetworkEntry: NetworkEntry?,
    // Elements
    domNodes: List<DomNode>,
    selectedDomDetail: SelectedDomDetail?,
    pageSource: String?,
    // Storage
    activeStorageScope: StorageScope,
    storageEntries: List<StorageEntry>,
    // AdBlock
    sessionBlockedTotal: Int,
    categoryCounts: Map<BlockCategory, Int>,
    isWhitelisted: Boolean,
    customRules: List<CustomFilterRuleEntity>,
    // Callbacks
    onSelectTab: (DevToolsTab) -> Unit,
    onToggleInspectMode: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onSelectDockMode: (DevToolsDockMode) -> Unit,
    onDragResize: (Float) -> Unit,
    onClose: () -> Unit,
    // Console callbacks
    onClearConsole: () -> Unit,
    onConsoleFilterTextChange: (String) -> Unit,
    onConsoleFilterPresetChange: (ConsoleFilterPreset) -> Unit,
    onToggleConsolePreserveLog: (Boolean) -> Unit,
    onRunJsCommand: (String) -> Unit,
    // Network callbacks
    onToggleNetworkRecord: () -> Unit,
    onClearNetwork: () -> Unit,
    onNetworkFilterTextChange: (String) -> Unit,
    onNetworkFilterChipChange: (NetworkFilterChip) -> Unit,
    onToggleNetworkPreserveLog: (Boolean) -> Unit,
    onToggleDisableCache: (Boolean) -> Unit,
    onSelectNetworkEntry: (NetworkEntry?) -> Unit,
    // Elements callbacks
    onRefreshDom: () -> Unit,
    onToggleDomExpand: (String) -> Unit,
    onInspectElement: (String) -> Unit,
    onClearHighlight: () -> Unit,
    onApplyInlineStyle: (String, String, String) -> Unit,
    onHideElement: (String) -> Unit,
    onOpenPageSource: () -> Unit,
    onClosePageSource: () -> Unit,
    // Storage callbacks
    onSelectStorageScope: (StorageScope) -> Unit,
    onRefreshStorage: () -> Unit,
    onSetStorageItem: (String, String) -> Unit,
    onRemoveStorageItem: (String) -> Unit,
    onClearStorageScope: () -> Unit,
    // AdBlock callbacks
    onToggleAdBlockEnabled: (Boolean) -> Unit,
    onSetAdBlockMode: (AdBlockMode) -> Unit,
    onToggleWhitelist: () -> Unit,
    onToggleCosmeticFilter: (Boolean) -> Unit,
    onAddCustomRule: (String, Boolean) -> Unit,
    onToggleCustomRule: (Long, Boolean) -> Unit,
    onDeleteCustomRule: (Long) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dt = LocalDevToolsColors.current
    val errorCount = remember(consoleLogs) { consoleLogs.count { it.level == ConsoleLevel.ERROR } }
    val warnCount = remember(consoleLogs) { consoleLogs.count { it.level == ConsoleLevel.WARN } }
    var showDockMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = dt.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Optional resize drag bar for bottom dock
            if (dockMode == DevToolsDockMode.BOTTOM) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(dt.toolbar)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                onDragResize(dragAmount)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(3.5.dp)
                            .background(dt.textMuted.copy(alpha = 0.55f), RoundedCornerShape(2.dp)),
                    )
                }
            }

            // Chrome PC DevTools header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dt.toolbar),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Element Picker icon (Chrome PC Ctrl+Shift+C)
                IconButton(
                    onClick = onToggleInspectMode,
                    modifier = Modifier.testTag("devtools_inspect_picker_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = stringResource(R.string.cd_inspect_element),
                        tint = if (isInspectMode) dt.activeTab else dt.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Device / Viewport Toggle icon (Chrome PC Ctrl+Shift+M)
                IconButton(
                    onClick = onToggleDesktopMode,
                    modifier = Modifier.testTag("devtools_device_toggle_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = stringResource(R.string.cd_device_toggle),
                        tint = if (desktopMode) dt.activeTab else dt.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(dt.border),
                )

                // Underline Tab Strip
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DevToolsTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 10.dp)
                                .testTag("devtools_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = tab.label,
                                    fontFamily = UiFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) dt.activeTab else dt.textSecondary,
                                    maxLines = 1,
                                )
                                if (tab == DevToolsTab.ADBLOCK && browserTab.blockedCount > 0) {
                                    Text(
                                        text = "${browserTab.blockedCount}",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 10.sp,
                                        color = dt.waterfallBlocked,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(2.5.dp)
                                    .background(if (selected) dt.activeTab else androidx.compose.ui.graphics.Color.Transparent),
                            )
                        }
                    }
                }

                // Error/Warning counter chip (jumps to Console)
                if (errorCount > 0 || warnCount > 0) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectTab(DevToolsTab.CONSOLE) }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (errorCount > 0) {
                            Icon(Icons.Filled.Error, contentDescription = null, tint = dt.errorText, modifier = Modifier.size(13.dp))
                            Text("$errorCount", fontFamily = MonoFontFamily, fontSize = 10.sp, color = dt.errorText)
                        }
                        if (warnCount > 0) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = dt.warnText, modifier = Modifier.size(13.dp))
                            Text("$warnCount", fontFamily = MonoFontFamily, fontSize = 10.sp, color = dt.warnText)
                        }
                    }
                }

                // Dock menu (Chrome PC ⋮)
                Box {
                    IconButton(
                        onClick = { showDockMenu = true },
                        modifier = Modifier.testTag("devtools_dock_menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_dock_options),
                            tint = dt.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showDockMenu,
                        onDismissRequest = { showDockMenu = false },
                        containerColor = dt.toolbar,
                    ) {
                        DevToolsDockMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (mode == dockMode) "✓ ${mode.label}" else "   ${mode.label}",
                                        fontSize = 13.sp,
                                        color = if (mode == dockMode) dt.activeTab else dt.textPrimary,
                                    )
                                },
                                onClick = {
                                    onSelectDockMode(mode)
                                    showDockMenu = false
                                },
                            )
                        }
                    }
                }

                // Close button (×)
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("devtools_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_devtools),
                        tint = dt.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dt.border),
            )

            // Active Tab Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeTab) {
                    DevToolsTab.ELEMENTS -> ElementsTab(
                        domNodes = domNodes,
                        selectedDetail = selectedDomDetail,
                        pageSource = pageSource,
                        onRefresh = onRefreshDom,
                        onToggleExpand = onToggleDomExpand,
                        onSelectNode = onInspectElement,
                        onClearHighlight = onClearHighlight,
                        onApplyInlineStyle = onApplyInlineStyle,
                        onHideElement = onHideElement,
                        onOpenSource = onOpenPageSource,
                        onCloseSource = onClosePageSource,
                        onCopy = onCopyText,
                    )
                    DevToolsTab.CONSOLE -> ConsoleTab(
                        logs = consoleLogs,
                        filterText = consoleFilterText,
                        filterPreset = consoleFilterPreset,
                        preserveLog = prefs.consolePreserveLog,
                        commandHistory = commandHistory,
                        onFilterTextChange = onConsoleFilterTextChange,
                        onFilterPresetChange = onConsoleFilterPresetChange,
                        onTogglePreserveLog = onToggleConsolePreserveLog,
                        onClear = onClearConsole,
                        onRunCommand = onRunJsCommand,
                        onCopy = onCopyText,
                    )
                    DevToolsTab.NETWORK -> NetworkTab(
                        entries = networkEntries,
                        isRecording = networkRecording,
                        filterText = networkFilterText,
                        filterChip = networkFilterChip,
                        preserveLog = prefs.networkPreserveLog,
                        disableCache = prefs.disableCache,
                        selectedEntry = selectedNetworkEntry,
                        onToggleRecord = onToggleNetworkRecord,
                        onClear = onClearNetwork,
                        onFilterTextChange = onNetworkFilterTextChange,
                        onFilterChipChange = onNetworkFilterChipChange,
                        onTogglePreserveLog = onToggleNetworkPreserveLog,
                        onToggleDisableCache = onToggleDisableCache,
                        onSelectEntry = onSelectNetworkEntry,
                        onAddDomainRule = onAddCustomRule,
                        onCopy = onCopyText,
                    )
                    DevToolsTab.APPLICATION -> ApplicationTab(
                        activeScope = activeStorageScope,
                        entries = storageEntries,
                        onSelectScope = onSelectStorageScope,
                        onRefresh = onRefreshStorage,
                        onSetItem = onSetStorageItem,
                        onRemoveItem = onRemoveStorageItem,
                        onClearScope = onClearStorageScope,
                        onCopy = onCopyText,
                    )
                    DevToolsTab.ADBLOCK -> AdBlockTab(
                        browserTab = browserTab,
                        adBlockEnabled = prefs.adBlockEnabled,
                        mode = prefs.adBlockMode,
                        cosmeticEnabled = prefs.cosmeticFilterEnabled,
                        isWhitelisted = isWhitelisted,
                        sessionBlockedTotal = sessionBlockedTotal,
                        categoryCounts = categoryCounts,
                        customRules = customRules,
                        onToggleAdBlockEnabled = onToggleAdBlockEnabled,
                        onSetMode = onSetAdBlockMode,
                        onToggleWhitelist = onToggleWhitelist,
                        onToggleCosmetic = onToggleCosmeticFilter,
                        onAddRule = onAddCustomRule,
                        onToggleRule = onToggleCustomRule,
                        onDeleteRule = onDeleteCustomRule,
                    )
                }
            }
        }
    }
}
