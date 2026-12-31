package com.example.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdBlockMode
import com.example.data.BrowserPreferencesState
import com.example.data.SearchEngine
import com.example.data.TabState
import com.example.data.ThemeMode
import com.example.data.TorEngineMode
import com.example.data.TorExitInfo
import com.example.data.TorProxyProtocol
import com.example.data.TorStatus
import com.example.data.UserAgentPreset
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.engine.MAX_GEMINI_KEYS
import com.example.engine.TorProxyManager
import com.example.engine.UrlUtils
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SecretAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherSheet(
    tabs: List<TabState>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "열린 탭 (${tabs.size})",
                    style = MaterialTheme.typography.headlineSmall,
                    color = cs.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onNewTab(true)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("new_secret_tab_button"),
                    ) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("비밀 탭")
                    }
                    Button(
                        onClick = {
                            onNewTab(false)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("new_tab_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("새 탭")
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = when {
                                    isActive -> cs.primary
                                    tab.isSecret -> SecretAccent.copy(alpha = 0.5f)
                                    else -> cs.outlineVariant
                                },
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectTab(tab.id)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) cs.primaryContainer.copy(alpha = 0.35f) else cs.surfaceVariant.copy(alpha = 0.4f),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        if (tab.isSecret) SecretAccent else cs.primary,
                                        RoundedCornerShape(10.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.faviconChar,
                                    color = cs.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (tab.isStartPage) "시작 페이지" else UrlUtils.extractDomain(tab.url).ifBlank { tab.url },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = MonoFontFamily,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (tab.blockedCount > 0) {
                                        Text(
                                            text = "차단 ${tab.blockedCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.secondary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onCloseTab(tab.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "탭 닫기",
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickMenuSheet(
    prefs: BrowserPreferencesState,
    torStatus: TorStatus,
    quizModeEnabled: Boolean,
    gameDevModeEnabled: Boolean,
    sessionBlockedTotal: Int,
    configuredGeminiKeys: Int,
    onOpenDevTools: () -> Unit,
    onOpenTorSettings: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLab: () -> Unit,
    onOpenQuizLab: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenGameDevMode: () -> Unit,
    onOpenGameLab: () -> Unit,
    onOpenGeminiKeys: () -> Unit,
    onOpenAppCheckSettings: () -> Unit,
    onOpenAppCheckInfo: () -> Unit,
    onToggleAdBlockEnabled: (Boolean) -> Unit,
    onToggleDevModeEnabled: (Boolean) -> Unit,
    onToggleTorEnabled: (Boolean) -> Unit,
    onToggleQuizMode: (Boolean) -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onToggleJavascript: (Boolean) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAdBlockMode: (AdBlockMode) -> Unit,
    onSetSearchEngine: (SearchEngine) -> Unit,
    onSetUserAgent: (UserAgentPreset) -> Unit,
    onClearData: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = cs.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("빠른 메뉴", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
            }
            // Master toggles for AdBlock, Developer Mode & Tor
            item {
                MasterTogglesCard(
                    adBlockEnabled = prefs.adBlockEnabled,
                    adBlockMode = prefs.adBlockMode,
                    devModeEnabled = prefs.devModeEnabled,
                    torEnabled = prefs.torEnabled,
                    torStatus = torStatus,
                    sessionBlockedTotal = sessionBlockedTotal,
                    onToggleAdBlock = onToggleAdBlockEnabled,
                    onToggleDevMode = onToggleDevModeEnabled,
                    onToggleTor = onToggleTorEnabled,
                    onOpenDevTools = {
                        onOpenDevTools()
                        onDismiss()
                    },
                    onOpenTorSettings = {
                        onOpenTorSettings()
                        onDismiss()
                    },
                )
            }
            // Chrome PC-style quick tile grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MenuTile("F12 도구", Icons.Filled.Terminal, Modifier.weight(1f)) {
                        onOpenDevTools(); onDismiss()
                    }
                    MenuTile("Tor 설정", Icons.Filled.VpnLock, Modifier.weight(1f)) {
                        onOpenTorSettings(); onDismiss()
                    }
                    MenuTile("북마크", Icons.Filled.Bookmark, Modifier.weight(1f)) {
                        onOpenBookmarks(); onDismiss()
                    }
                    MenuTile("Test Lab", Icons.Filled.Code, Modifier.weight(1f)) {
                        onOpenLab(); onDismiss()
                    }
                }
            }
            // AI Quiz Mode toggle card (stays on current website)
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (quizModeEnabled) cs.primaryContainer.copy(alpha = 0.55f) else cs.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onToggleQuizMode(!quizModeEnabled)
                            onDismiss()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = if (quizModeEnabled) cs.primary else cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text("AI 퀴즈 모드 · 현재 사이트 제어", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                                Text(
                                    text = if (quizModeEnabled) "켜짐 — 현재 페이지에서 바로 사용 중" else "꺼짐 — 탭하면 현재 페이지에서 바로 켜기",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = quizModeEnabled,
                            onCheckedChange = onToggleQuizMode,
                            modifier = Modifier.testTag("menu_quiz_switch"),
                        )
                    }
                }
            }
            // Website AI Summary + Game Developer Mode quick buttons (stay on current website)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onOpenSummary(); onDismiss() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_summary_button"),
                        ) {
                            Icon(Icons.Filled.Summarize, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI 페이지 요약", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenGameDevMode(); onDismiss() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_gamedev_button"),
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (gameDevModeEnabled) "게임 개발자 열림" else "게임 개발자 모드",
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { onOpenQuizLab(); onDismiss() },
                            modifier = Modifier.testTag("menu_open_quiz_lab_button"),
                        ) {
                            Text("퀴즈 테스트 열기", fontSize = 11.sp)
                        }
                        TextButton(
                            onClick = { onOpenGameLab(); onDismiss() },
                            modifier = Modifier.testTag("menu_open_game_lab_button"),
                        ) {
                            Text("게임 실습실 열기", fontSize = 11.sp)
                        }
                    }
                }
            }
            item {
                HorizontalDivider(color = cs.outlineVariant)
            }
            // AdBlock mode selector (4 levels: 기본, 균형, 엄격, 최강)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = cs.secondary, modifier = Modifier.size(18.dp))
                        Text("광고 차단 강도", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AdBlockMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.adBlockMode == mode,
                                onClick = { onSetAdBlockMode(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Text(
                        text = prefs.adBlockMode.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            // Theme mode
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (prefs.themeMode == ThemeMode.LIGHT) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("화면 테마", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
            }
            // Search Engine
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Text("검색 엔진", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchEngine.entries.forEach { engine ->
                            FilterChip(
                                selected = prefs.searchEngine == engine,
                                onClick = { onSetSearchEngine(engine) },
                                label = { Text(engine.label) },
                            )
                        }
                    }
                }
            }
            // User-Agent Preset
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Devices, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Text("User-Agent 프리셋", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserAgentPreset.entries.take(2).forEach { ua ->
                            FilterChip(
                                selected = prefs.userAgentPreset == ua,
                                onClick = { onSetUserAgent(ua) },
                                label = { Text(ua.label, fontSize = 11.sp) },
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserAgentPreset.entries.drop(2).forEach { ua ->
                            FilterChip(
                                selected = prefs.userAgentPreset == ua,
                                onClick = { onSetUserAgent(ua) },
                                label = { Text(ua.label, fontSize = 11.sp) },
                            )
                        }
                    }
                }
            }
            // Toggles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.DesktopWindows, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Text("데스크톱 사이트로 보기", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                        }
                        Switch(checked = prefs.desktopMode, onCheckedChange = onToggleDesktopMode)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Code, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Text("JavaScript 허용", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                        }
                        Switch(checked = prefs.javascriptEnabled, onCheckedChange = onToggleJavascript)
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onOpenGeminiKeys()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_gemini_keys_button"),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (configuredGeminiKeys > 0) "Gemini API 키 설정 (${configuredGeminiKeys}/${MAX_GEMINI_KEYS}개 등록됨)"
                            else "Gemini API 키 설정 (최대 ${MAX_GEMINI_KEYS}개)",
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onOpenAppCheckSettings()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Firebase App Check 인증 설정")
                    }
                    OutlinedButton(
                        onClick = {
                            onOpenAppCheckInfo()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_app_info_button"),
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("앱 정보 · 기능 점검")
                    }
                    OutlinedButton(
                        onClick = {
                            onClearData()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("캐시 · 쿠키 · 방문 기록 지우기")
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceVariant.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(cs.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = cs.primary, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShieldQuickDialog(
    tab: TabState,
    adBlockEnabled: Boolean,
    mode: AdBlockMode,
    isWhitelisted: Boolean,
    torEnabled: Boolean,
    torStatus: TorStatus,
    onToggleAdBlockEnabled: (Boolean) -> Unit,
    onToggleWhitelist: () -> Unit,
    onSetMode: (AdBlockMode) -> Unit,
    onToggleTorEnabled: (Boolean) -> Unit,
    onOpenTorSettings: () -> Unit,
    onOpenAdBlockTab: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val domain = UrlUtils.extractDomain(tab.url).ifBlank { "현재 페이지" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = if (!adBlockEnabled || isWhitelisted) cs.onSurfaceVariant else cs.secondary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(domain, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Global master AdBlock ON/OFF switch
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("광고 차단 전체", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                text = if (adBlockEnabled) "켜짐 (${mode.label})" else "꺼짐",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (adBlockEnabled) cs.secondary else cs.onSurfaceVariant,
                            )
                        }
                        Switch(checked = adBlockEnabled, onCheckedChange = onToggleAdBlockEnabled)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (!adBlockEnabled || isWhitelisted) cs.surfaceVariant else cs.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = when {
                                    !adBlockEnabled -> "전체 광고 차단 비활성"
                                    isWhitelisted -> "이 사이트는 예외 처리됨"
                                    else -> "이 사이트 보호 중"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (!adBlockEnabled || isWhitelisted) cs.onSurfaceVariant else cs.onSecondaryContainer,
                            )
                            Text(
                                text = "요청 ${tab.blockedCount} · 팝업 ${tab.popupBlockedCount} · 요소 ${tab.cosmeticHiddenCount}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                color = if (!adBlockEnabled || isWhitelisted) cs.onSurfaceVariant else cs.onSecondaryContainer,
                            )
                        }
                        if (!tab.isStartPage && adBlockEnabled) {
                            Switch(checked = !isWhitelisted, onCheckedChange = { onToggleWhitelist() })
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AdBlockMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { onSetMode(m) },
                            enabled = adBlockEnabled,
                            label = { Text(m.label, fontSize = 12.sp) },
                        )
                    }
                }
                Text(
                    text = mode.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                // Quick Tor toggle inside Shield dialog
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (torEnabled) SecretAccent.copy(alpha = 0.14f) else cs.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenTorSettings(); onDismiss() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tor 네트워크", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                text = if (torEnabled) torStatus.label else "꺼짐 (내장 Tor · Orbot 불필요)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (torEnabled) SecretAccent else cs.onSurfaceVariant,
                            )
                        }
                        Switch(checked = torEnabled, onCheckedChange = onToggleTorEnabled)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onOpenAdBlockTab()
                onDismiss()
            }) {
                Text("AdBlock 탭 열기")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

@Composable
fun BookmarksHistoryDialog(
    initialTab: Int,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onNavigate: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            TabRow(selectedTabIndex = selectedTab, containerColor = cs.surface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("북마크 (${bookmarks.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("기록 (${history.size})") })
            }
        },
        text = {
            if (selectedTab == 0) {
                if (bookmarks.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("저장된 북마크가 없습니다.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(bm.url); onDismiss() }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bm.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(bm.url, style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onRemoveBookmark(bm.url) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "북마크 삭제", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                if (history.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("방문 기록이 없습니다.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(history, key = { it.id }) { h ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(h.url); onDismiss() }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(h.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(h.url, style = MaterialTheme.typography.labelSmall, fontFamily = MonoFontFamily, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedTab == 1 && history.isNotEmpty()) {
                TextButton(onClick = onClearHistory) { Text("전체 삭제") }
            } else {
                TextButton(onClick = onDismiss) { Text("닫기") }
            }
        },
        dismissButton = {
            if (selectedTab == 1 && history.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("닫기") }
            }
        },
    )
}

@Composable
fun TorSettingsDialog(
    prefs: BrowserPreferencesState,
    torStatus: TorStatus,
    statusMessage: String,
    torExitInfo: TorExitInfo?,
    torRotating: Boolean,
    onToggleTor: (Boolean) -> Unit,
    onRetryTor: () -> Unit,
    onSelectEngineMode: (TorEngineMode) -> Unit,
    onRequestNewIp: () -> Unit,
    onRefreshIp: () -> Unit,
    onSaveAndApplyExternal: (TorProxyProtocol, String, Int, Boolean) -> Unit,
    onOpenOrbot: () -> Unit,
    onOpenTorCheck: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var selectedProtocol by remember(prefs.torProxyProtocol) { androidx.compose.runtime.mutableStateOf(prefs.torProxyProtocol) }
    var hostInput by remember(prefs.torProxyHost) { androidx.compose.runtime.mutableStateOf(prefs.torProxyHost) }
    var portInput by remember(prefs.torProxyPort) { androidx.compose.runtime.mutableStateOf(prefs.torProxyPort.toString()) }
    val statusColor = when (torStatus) {
        TorStatus.CONNECTED -> SecretAccent
        TorStatus.CONNECTING -> cs.primary
        TorStatus.PROXY_UNREACHABLE, TorStatus.UNSUPPORTED -> androidx.compose.ui.graphics.Color(0xFFB45309)
        TorStatus.OFF -> cs.onSurfaceVariant
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.VpnLock,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(28.dp),
            )
        },
        title = { Text("Tor 네트워크 · IP 변경") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Master Tor switch + live status
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = statusColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tor 모드", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                text = torStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Switch(
                            checked = prefs.torEnabled,
                            onCheckedChange = onToggleTor,
                            modifier = Modifier.testTag("tor_dialog_switch"),
                        )
                    }
                }

                if (torStatus == TorStatus.CONNECTING) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Live exit IP display & New IP button (when connected)
                if (torStatus == TorStatus.CONNECTED) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("현재 출구 IP", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                if (torExitInfo?.isTor == true) {
                                    Text(
                                        text = "Tor 경유 확인됨",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecretAccent,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    torRotating -> "새 IP 회선으로 변경 중…"
                                    torExitInfo?.ip?.isNotBlank() == true -> torExitInfo.ip
                                    torExitInfo?.error != null -> "확인 실패 (${torExitInfo.error})"
                                    else -> "출구 IP 확인 중…"
                                },
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = cs.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onRequestNewIp,
                                    enabled = !torRotating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tor_new_ip_button"),
                                ) {
                                    Text(if (torRotating) "변경 중…" else "새 IP 받기", fontSize = 12.sp, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onRefreshIp,
                                    enabled = !torRotating,
                                    modifier = Modifier.weight(0.9f),
                                ) {
                                    Text("IP 재확인", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Engine mode selector (BUILTIN default vs EXTERNAL_PROXY Orbot)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TorEngineMode.entries.forEach { m ->
                        FilterChip(
                            selected = prefs.torEngineMode == m,
                            onClick = { onSelectEngineMode(m) },
                            label = { Text(m.label, fontSize = 11.sp) },
                        )
                    }
                }
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )

                if (prefs.torEngineMode == TorEngineMode.EXTERNAL_PROXY) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TorProxyProtocol.entries.forEach { proto ->
                            FilterChip(
                                selected = selectedProtocol == proto,
                                onClick = {
                                    selectedProtocol = proto
                                    portInput = proto.defaultPort.toString()
                                },
                                label = { Text("${proto.label} (:${proto.defaultPort})", fontSize = 12.sp) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = { hostInput = it },
                            label = { Text("프록시 호스트") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f),
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = { value -> portInput = value.filter { it.isDigit() }.take(5) },
                            label = { Text("포트") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f),
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenOrbot,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Orbot 열기 / 설치", fontSize = 12.sp)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onOpenTorCheck()
                        onDismiss()
                    },
                    enabled = torStatus == TorStatus.CONNECTED,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("check.torproject.org 에서 직접 IP 확인", fontSize = 12.sp, maxLines = 1)
                }

                Text(
                    text = "내장 Tor 모드는 앱 안의 실제 Tor 데몬(libtor)을 구동해 Orbot 없이 IP를 변경합니다. WebRTC·서드파티 쿠키·기록·캐시가 자동 차단되며 미연결 시 일반 네트워크 노출을 막습니다.",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (prefs.torEngineMode == TorEngineMode.EXTERNAL_PROXY) {
                Button(
                    onClick = {
                        val port = portInput.toIntOrNull()?.coerceIn(1, 65535) ?: selectedProtocol.defaultPort
                        onSaveAndApplyExternal(selectedProtocol, hostInput.ifBlank { "127.0.0.1" }, port, true)
                    },
                    modifier = Modifier.testTag("tor_apply_button"),
                ) {
                    Text("연결 확인·적용")
                }
            } else {
                Button(
                    onClick = {
                        when (torStatus) {
                            TorStatus.CONNECTED -> onRequestNewIp()
                            TorStatus.PROXY_UNREACHABLE -> onRetryTor()
                            else -> onToggleTor(true)
                        }
                    },
                    enabled = torStatus != TorStatus.CONNECTING,
                    modifier = Modifier.testTag("tor_apply_button"),
                ) {
                    Text(
                        when (torStatus) {
                            TorStatus.CONNECTED -> "새 IP로 전환"
                            TorStatus.PROXY_UNREACHABLE -> "다시 연결"
                            TorStatus.CONNECTING -> "연결 중…"
                            else -> "Tor 연결"
                        },
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}
