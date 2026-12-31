package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdBlockMode
import com.example.data.SpeedDialItem
import com.example.data.TabState
import com.example.data.TorStatus
import com.example.data.local.BookmarkEntity
import com.example.engine.UrlUtils
import com.example.ui.theme.ChromeOmniboxDark
import com.example.ui.theme.ChromeOmniboxLight
import com.example.ui.theme.ChromeTabStripDark
import com.example.ui.theme.ChromeTabStripLight
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SecretAccent

/**
 * Chrome PC Refresh 2023+ faithful tab strip with cool blue/dark tab frame,
 * seamless active tab merge, vertical separators, and inline '+' button right after tabs.
 */
@Composable
fun TabletTabStrip(
    tabs: List<TabState>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDevToolsColors.current.isDark
    val stripBg = if (isDark) ChromeTabStripDark else ChromeTabStripLight
    val dividerColor = if (isDark) Color(0xFF47494D) else Color(0xFFA8C7FA)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(stripBg)
            .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 0.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom,
        ) {
            tabs.forEachIndexed { idx, tab ->
                val isActive = tab.id == activeTabId
                val nextIsActive = tabs.getOrNull(idx + 1)?.id == activeTabId
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 128.dp, max = 224.dp)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .clickable { onSelectTab(tab.id) }
                            .testTag("tablet_tab_${tab.id.take(6)}"),
                        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                        color = if (isActive) cs.surface else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(
                                        if (tab.isSecret) SecretAccent else if (isActive) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.35f),
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.faviconChar,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                color = if (isActive) cs.onSurface else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (tab.blockedCount > 0) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${tab.blockedCount}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.secondary,
                                )
                            }
                            IconButton(
                                onClick = { onCloseTab(tab.id) },
                                modifier = Modifier.testTag("tablet_close_tab_${tab.id.take(6)}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "탭 닫기",
                                    tint = cs.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    // Chrome PC vertical separator between inactive tabs
                    if (!isActive && !nextIsActive && idx < tabs.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(dividerColor),
                        )
                    }
                }
            }
            // Chrome PC '+' button immediately after the last tab
            IconButton(
                onClick = { onNewTab(false) },
                modifier = Modifier.testTag("tablet_new_tab_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.cd_new_tab),
                    tint = cs.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        IconButton(
            onClick = { onNewTab(true) },
            modifier = Modifier.testTag("tablet_new_secret_tab_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.PrivacyTip,
                contentDescription = stringResource(R.string.cd_secret_tab),
                tint = SecretAccent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * Chrome PC Refresh omnibox toolbar with navigation icons, recessed pill address bar,
 * inline AdBlock / Developer Mode toggle switches, F12 button, and 3-dot Chrome menu.
 */
@Composable
fun TabletToolbar(
    tab: TabState,
    urlInput: String,
    isUrlFocused: Boolean,
    isBookmarked: Boolean,
    isWhitelisted: Boolean,
    adBlockEnabled: Boolean,
    devModeEnabled: Boolean,
    torEnabled: Boolean,
    torStatus: TorStatus,
    quizModeEnabled: Boolean,
    gameDevModeEnabled: Boolean,
    isDevToolsOpen: Boolean,
    consoleErrorCount: Int,
    isInspectMode: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReloadOrStop: () -> Unit,
    onUrlChange: (String) -> Unit,
    onUrlFocusChange: (Boolean) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onShieldClick: () -> Unit,
    onToggleAdBlockEnabled: (Boolean) -> Unit,
    onToggleDevModeEnabled: (Boolean) -> Unit,
    onToggleTorEnabled: (Boolean) -> Unit,
    onOpenTorSettings: () -> Unit,
    onToggleQuizMode: (Boolean) -> Unit,
    onOpenSummary: () -> Unit,
    onToggleGameDevMode: () -> Unit,
    onToggleDevTools: () -> Unit,
    onOpenMenu: () -> Unit,
    onCancelInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDevToolsColors.current.isDark
    val omniboxBg = if (isDark) ChromeOmniboxDark else ChromeOmniboxLight
    val focusManager = LocalFocusManager.current
    val displayText = if (isUrlFocused) {
        urlInput
    } else if (tab.isStartPage) {
        ""
    } else {
        tab.url
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onBack,
                enabled = tab.canGoBack || !tab.isStartPage,
                modifier = Modifier.testTag("tablet_back_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = if (tab.canGoBack || !tab.isStartPage) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onForward,
                enabled = tab.canGoForward,
                modifier = Modifier.testTag("tablet_forward_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.cd_forward),
                    tint = if (tab.canGoForward) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onReloadOrStop,
                enabled = !tab.isStartPage,
                modifier = Modifier.testTag("tablet_reload_button"),
            ) {
                Icon(
                    if (tab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                    contentDescription = stringResource(if (tab.isLoading) R.string.cd_stop else R.string.cd_reload),
                    tint = if (tab.isStartPage) cs.onSurfaceVariant.copy(alpha = 0.35f) else cs.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(
                onClick = onHome,
                modifier = Modifier.testTag("tablet_home_button"),
            ) {
                Icon(
                    Icons.Outlined.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    tint = cs.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }

            // Chrome PC recessed pill Omnibox
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .border(
                        width = if (isUrlFocused) 2.dp else 0.dp,
                        color = when {
                            isUrlFocused -> cs.primary
                            else -> Color.Transparent
                        },
                        shape = RoundedCornerShape(20.dp),
                    ),
                shape = RoundedCornerShape(20.dp),
                color = if (tab.isSecret) SecretAccent.copy(alpha = 0.14f) else omniboxBg,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left site-info pill inside omnibox (Chrome Refresh Tune / Lock icon)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(cs.surface)
                            .clickable(onClick = onShieldClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = when {
                                tab.isStartPage || isUrlFocused -> Icons.Filled.Search
                                UrlUtils.isSecure(tab.url) -> Icons.Filled.Tune
                                else -> Icons.Outlined.LockOpen
                            },
                            contentDescription = null,
                            tint = when {
                                tab.isStartPage || isUrlFocused -> cs.onSurfaceVariant
                                UrlUtils.isSecure(tab.url) -> cs.onSurface
                                else -> cs.tertiary
                            },
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (displayText.isEmpty()) {
                            Text(
                                text = "Google 검색 또는 URL 입력",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = displayText,
                            onValueChange = onUrlChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = cs.onSurface,
                                fontFamily = if (!tab.isStartPage && tab.url.startsWith("http")) MonoFontFamily else MaterialTheme.typography.bodyMedium.fontFamily,
                                fontSize = 13.sp,
                            ),
                            cursorBrush = SolidColor(cs.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    onSubmitUrl(urlInput)
                                    focusManager.clearFocus()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { onUrlFocusChange(it.isFocused) }
                                .testTag("tablet_url_input"),
                        )
                    }
                    // Shield badge inside omnibox right edge
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onShieldClick)
                            .padding(horizontal = 6.dp)
                            .testTag("tablet_shield_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(
                                imageVector = if (!adBlockEnabled || isWhitelisted) Icons.Outlined.Shield else Icons.Filled.Shield,
                                contentDescription = stringResource(R.string.cd_shield),
                                tint = if (!adBlockEnabled || isWhitelisted) cs.onSurfaceVariant else cs.secondary,
                                modifier = Modifier.size(17.dp),
                            )
                            if (adBlockEnabled && !isWhitelisted && tab.blockedCount > 0) {
                                Text(
                                    text = "${tab.blockedCount}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.error,
                                )
                            }
                        }
                    }
                    if (!tab.isStartPage) {
                        IconButton(onClick = onToggleBookmark) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = if (isBookmarked) cs.primary else cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            // Inline Toggle Switch: 광고 차단 ON/OFF
            CompactToolbarSwitch(
                label = "광고",
                checked = adBlockEnabled,
                onCheckedChange = onToggleAdBlockEnabled,
                activeColor = cs.secondary,
                testTag = "toolbar_adblock_switch",
            )

            // Inline Toggle Switch: Tor ON/OFF
            CompactToolbarSwitch(
                label = if (torEnabled && torStatus == TorStatus.CONNECTED) "Tor✓" else "Tor",
                checked = torEnabled,
                onCheckedChange = onToggleTorEnabled,
                activeColor = if (torStatus == TorStatus.PROXY_UNREACHABLE || torStatus == TorStatus.UNSUPPORTED) Color(0xFFB45309) else SecretAccent,
                testTag = "toolbar_tor_switch",
                onLabelClick = onOpenTorSettings,
            )

            // Inline Toggle Switch: AI 퀴즈 모드 ON/OFF
            CompactToolbarSwitch(
                label = "퀴즈",
                checked = quizModeEnabled,
                onCheckedChange = onToggleQuizMode,
                activeColor = Color(0xFF0E7490),
                testTag = "toolbar_quiz_switch",
            )

            // Inline Toggle Switch: 개발자 모드 ON/OFF
            CompactToolbarSwitch(
                label = "개발자",
                checked = devModeEnabled,
                onCheckedChange = onToggleDevModeEnabled,
                activeColor = cs.primary,
                testTag = "toolbar_devmode_switch",
            )

            if (devModeEnabled) {
                IconButton(
                    onClick = onToggleGameDevMode,
                    modifier = Modifier.testTag("tablet_gamedev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = "AI 게임 개발자 모드",
                        tint = if (gameDevModeEnabled) cs.tertiary else cs.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDevToolsOpen) cs.primary else cs.primaryContainer)
                        .clickable(onClick = onToggleDevTools)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("tablet_f12_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Filled.Terminal,
                            contentDescription = stringResource(R.string.cd_devtools),
                            tint = if (isDevToolsOpen) cs.onPrimary else cs.onPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "F12",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isDevToolsOpen) cs.onPrimary else cs.onPrimaryContainer,
                        )
                        if (consoleErrorCount > 0) {
                            Box(Modifier.size(6.dp).background(cs.error, CircleShape))
                        }
                    }
                }
            }

            IconButton(
                onClick = onOpenSummary,
                enabled = !tab.isStartPage,
                modifier = Modifier.testTag("tablet_summary_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Summarize,
                    contentDescription = "AI 웹사이트 요약",
                    tint = if (tab.isStartPage) cs.onSurfaceVariant.copy(alpha = 0.35f) else cs.primary,
                    modifier = Modifier.size(19.dp),
                )
            }

            // Chrome PC 3-dot vertical overflow menu
            IconButton(
                onClick = onOpenMenu,
                modifier = Modifier.testTag("tablet_menu_button"),
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.cd_menu), tint = cs.onSurface, modifier = Modifier.size(20.dp))
            }
        }

        AnimatedVisibility(visible = isInspectMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.primary)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "요소 선택 모드 활성 — 페이지의 요소를 탭하면 Elements 탭으로 이동합니다",
                    color = cs.onPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelInspect)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("취소", color = cs.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (tab.isLoading) {
            LinearProgressIndicator(
                progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.5.dp),
                color = cs.primary,
                trackColor = cs.surfaceVariant,
            )
        }
    }
}

/**
 * Authentic Chrome PC Bookmarks Bar displayed below the omnibox on Galaxy Tab / wide screens.
 */
@Composable
fun TabletBookmarksBar(
    speedDials: List<SpeedDialItem>,
    bookmarks: List<BookmarkEntity>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth().background(cs.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            speedDials.forEach { item ->
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigate(item.url) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (item.isLocalLab) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .background(cs.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.badge.take(1),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer,
                            )
                        }
                    }
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                    )
                }
            }
            if (bookmarks.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(14.dp)
                        .background(cs.outlineVariant),
                )
                bookmarks.take(8).forEach { bm ->
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(bm.url) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Text(
                            text = bm.title.take(18),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(0.75.dp).background(cs.outlineVariant))
    }
}

@Composable
private fun CompactToolbarSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    activeColor: Color,
    testTag: String,
    onLabelClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) activeColor.copy(alpha = 0.12f) else cs.surfaceVariant.copy(alpha = 0.55f))
            .border(
                1.dp,
                if (checked) activeColor.copy(alpha = 0.45f) else cs.outlineVariant,
                RoundedCornerShape(14.dp),
            )
            .clickable {
                if (onLabelClick != null && checked) onLabelClick() else onCheckedChange(!checked)
            }
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (checked) activeColor else cs.onSurfaceVariant,
            maxLines = 1,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = activeColor),
            modifier = Modifier
                .scale(0.68f)
                .testTag(testTag),
        )
    }
}

/**
 * Triple master toggle switch card used on Start Page and Quick Menu so phone & tablet users
 * can immediately see and toggle AdBlock, Developer Mode, and Tor ON/OFF.
 */
@Composable
fun MasterTogglesCard(
    adBlockEnabled: Boolean,
    adBlockMode: AdBlockMode,
    devModeEnabled: Boolean,
    torEnabled: Boolean,
    torStatus: TorStatus,
    sessionBlockedTotal: Int,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleDevMode: (Boolean) -> Unit,
    onToggleTor: (Boolean) -> Unit,
    onOpenDevTools: () -> Unit,
    onOpenTorSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val torColor = when {
        !torEnabled -> cs.onSurfaceVariant
        torStatus == TorStatus.CONNECTED -> SecretAccent
        torStatus == TorStatus.PROXY_UNREACHABLE || torStatus == TorStatus.UNSUPPORTED -> Color(0xFFB45309)
        else -> SecretAccent
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 560.dp
            val adBlockItem: @Composable (Modifier) -> Unit = { mod ->
                MasterToggleItem(
                    icon = if (adBlockEnabled) Icons.Filled.Shield else Icons.Outlined.Shield,
                    title = "광고 차단",
                    subtitle = if (adBlockEnabled) "${adBlockMode.label} · $sessionBlockedTotal" else "꺼짐",
                    checked = adBlockEnabled,
                    accent = cs.secondary,
                    onClick = { onToggleAdBlock(!adBlockEnabled) },
                    onCheckedChange = onToggleAdBlock,
                    testTag = "master_adblock_switch",
                    modifier = mod,
                )
            }
            val devModeItem: @Composable (Modifier) -> Unit = { mod ->
                MasterToggleItem(
                    icon = Icons.Filled.Terminal,
                    title = "개발자 모드",
                    subtitle = if (devModeEnabled) "F12 활성" else "꺼짐",
                    checked = devModeEnabled,
                    accent = cs.primary,
                    onClick = { if (devModeEnabled) onOpenDevTools() else onToggleDevMode(true) },
                    onCheckedChange = onToggleDevMode,
                    testTag = "master_devmode_switch",
                    modifier = mod,
                )
            }
            val torItem: @Composable (Modifier) -> Unit = { mod ->
                MasterToggleItem(
                    icon = Icons.Filled.VpnLock,
                    title = "Tor 모드",
                    subtitle = if (torEnabled) torStatus.label else "꺼짐",
                    checked = torEnabled,
                    accent = torColor,
                    onClick = onOpenTorSettings,
                    onCheckedChange = onToggleTor,
                    testTag = "master_tor_switch",
                    modifier = mod,
                )
            }

            if (wide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    adBlockItem(Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(36.dp).background(cs.outlineVariant))
                    devModeItem(Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(36.dp).background(cs.outlineVariant))
                    torItem(Modifier.weight(1f))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        adBlockItem(Modifier.weight(1f))
                        Box(Modifier.width(1.dp).height(32.dp).background(cs.outlineVariant))
                        devModeItem(Modifier.weight(1f))
                    }
                    Box(Modifier.fillMaxWidth().height(0.75.dp).background(cs.outlineVariant))
                    torItem(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun MasterToggleItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        if (checked) accent.copy(alpha = 0.16f) else cs.surfaceVariant,
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accent else cs.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (checked) accent else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent),
            modifier = Modifier
                .scale(0.85f)
                .testTag(testTag),
        )
    }
}
