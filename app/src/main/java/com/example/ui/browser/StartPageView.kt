package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AdBlockMode
import com.example.data.SpeedDialItem
import com.example.data.TorStatus
import com.example.data.local.HistoryEntity
import com.example.engine.UrlUtils
import com.example.ui.theme.MonoFontFamily

@Composable
fun StartPageView(
    isSecret: Boolean,
    adBlockEnabled: Boolean,
    devModeEnabled: Boolean,
    torEnabled: Boolean,
    torStatus: TorStatus,
    adBlockMode: AdBlockMode,
    sessionBlockedTotal: Int,
    speedDials: List<SpeedDialItem>,
    recentHistory: List<HistoryEntity>,
    onToggleAdBlock: (Boolean) -> Unit,
    onToggleDevMode: (Boolean) -> Unit,
    onToggleTor: (Boolean) -> Unit,
    onOpenTorSettings: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenDevTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val ntpBg = when {
        isSecret -> Color(0xFF202124)
        isDark -> Color(0xFF202124)
        else -> Color(0xFFFFFFFF)
    }
    val searchBg = when {
        isSecret || isDark -> Color(0xFF303134)
        else -> Color(0xFFFFFFFF)
    }
    val shortcutCircleBg = when {
        isSecret || isDark -> Color(0xFF3C4043)
        else -> Color(0xFFF1F3F4)
    }
    val onNtpText = if (isSecret || isDark) Color(0xFFE8EAED) else Color(0xFF202124)
    val onNtpMuted = if (isSecret || isDark) Color(0xFF9AA0A6) else Color(0xFF5F6368)
    var query by remember { mutableStateOf("") }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ntpBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isTablet = maxWidth >= 600.dp
        val shortcutCols = when {
            maxWidth >= 720.dp -> 6
            maxWidth >= 500.dp -> 4
            else -> 3
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isTablet) 760.dp else 560.dp),
            contentPadding = PaddingValues(
                horizontal = if (isTablet) 32.dp else 16.dp,
                vertical = if (isTablet) 36.dp else 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Chrome PC-style centered wordmark / Incognito header
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isSecret) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(Color(0xFF3C4043), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = Color(0xFFE8EAED),
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = "시크릿 모드로 전환됨",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            color = onNtpText,
                        )
                        Text(
                            text = "방문 기록 및 쿠키를 저장하지 않으며 광고 차단과 F12 개발자 도구는 계속 작동합니다.",
                            fontSize = 13.sp,
                            color = onNtpMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 440.dp),
                        )
                    } else {
                        val wordmark = buildAnnotatedString {
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFF4285F4))) {
                                append("D")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFFEA4335))) {
                                append("e")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFFFBBC04))) {
                                append("v")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFF4285F4))) {
                                append("S")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFF34A853))) {
                                append("h")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFFEA4335))) {
                                append("i")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFF4285F4))) {
                                append("e")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFF34A853))) {
                                append("l")
                            }
                            withStyle(SpanStyle(color = if (isDark) Color(0xFFE8EAED) else Color(0xFFEA4335))) {
                                append("d")
                            }
                        }
                        Spacer(Modifier.height(if (isTablet) 16.dp else 4.dp))
                        Text(
                            text = wordmark,
                            fontSize = if (isTablet) 56.sp else 42.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1.5).sp,
                        )
                    }
                }
            }

            // 2. Chrome PC floating pill Search / URL bar
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 584.dp)
                        .height(50.dp)
                        .testTag("ntp_search_bar"),
                    shape = RoundedCornerShape(25.dp),
                    color = searchBg,
                    shadowElevation = if (isDark || isSecret) 0.dp else 3.dp,
                    border = if (isDark || isSecret) {
                        BorderStroke(1.dp, Color(0xFF3C4043))
                    } else {
                        BorderStroke(0.5.dp, Color(0xFFDADCE0))
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = onNtpMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "검색어 또는 URL 입력",
                                    color = onNtpMuted,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = onNtpText,
                                    fontSize = 15.sp,
                                ),
                                cursorBrush = SolidColor(cs.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        val target = query.trim()
                                        if (target.isNotEmpty()) {
                                            onNavigate(target)
                                        }
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_clear_url),
                                    tint = onNtpMuted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (adBlockEnabled) cs.primary.copy(alpha = 0.12f)
                                        else Color.Transparent,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = if (adBlockEnabled) Color(0xFF1E8E3E) else onNtpMuted,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (adBlockEnabled) "$sessionBlockedTotal" else "OFF",
                                        fontSize = 11.sp,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (adBlockEnabled) {
                                            if (isDark || isSecret) Color(0xFF81C995) else Color(0xFF137333)
                                        } else {
                                            onNtpMuted
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Chrome PC circular shortcut tiles
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    speedDials.chunked(shortcutCols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            rowItems.forEach { item ->
                                ChromeShortcutTile(
                                    item = item,
                                    circleBg = shortcutCircleBg,
                                    textColor = onNtpText,
                                    isDark = isDark || isSecret,
                                    onClick = { onNavigate(item.url) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(shortcutCols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 4. Master AdBlock, Developer Mode & Tor switches
            item {
                MasterTogglesCard(
                    adBlockEnabled = adBlockEnabled,
                    adBlockMode = adBlockMode,
                    devModeEnabled = devModeEnabled,
                    torEnabled = torEnabled,
                    torStatus = torStatus,
                    sessionBlockedTotal = sessionBlockedTotal,
                    onToggleAdBlock = onToggleAdBlock,
                    onToggleDevMode = onToggleDevMode,
                    onToggleTor = onToggleTor,
                    onOpenDevTools = onOpenDevTools,
                    onOpenTorSettings = onOpenTorSettings,
                    modifier = Modifier.widthIn(max = 640.dp),
                )
            }

            // 5. Compact DevShield Test Lab banner (uses generated hero art)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .height(104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(UrlUtils.LAB_URL) }
                        .testTag("start_hero_card"),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_start_hero_1797988376786),
                        contentDescription = stringResource(R.string.cd_start_hero),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xEB0B1528),
                                        Color(0xB3102140),
                                        Color(0x40102140),
                                    ),
                                ),
                            ),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "DevShield Test Lab",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "광고 차단 · F12 디버거 · Chrome 스타일 alert/confirm/prompt 테스트",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Text(
                                text = "열기",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            // 6. Recent history (compact Chrome card)
            if (recentHistory.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "최근 방문",
                            style = MaterialTheme.typography.labelLarge,
                            color = onNtpMuted,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark || isSecret) Color(0xFF292A2D) else Color(0xFFF8F9FA),
                            border = BorderStroke(
                                0.5.dp,
                                if (isDark || isSecret) Color(0xFF3C4043) else Color(0xFFDADCE0),
                            ),
                        ) {
                            Column {
                                val shown = recentHistory.take(5)
                                shown.forEachIndexed { idx, h ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigate(h.url) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            tint = onNtpMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = h.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = onNtpText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = UrlUtils.extractDomain(h.url).ifBlank { h.url },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = MonoFontFamily,
                                                color = onNtpMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (idx < shown.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp)
                                                .height(0.5.dp)
                                                .background(
                                                    if (isDark || isSecret) Color(0xFF3C4043)
                                                    else Color(0xFFDADCE0),
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeShortcutTile(
    item: SpeedDialItem,
    circleBg: Color,
    textColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag("speed_dial_${item.badge.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    if (item.isLocalLab) cs.primary else circleBg,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (item.isLocalLab) {
                Icon(
                    imageVector = Icons.Filled.BugReport,
                    contentDescription = null,
                    tint = cs.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Text(
                    text = item.badge,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isDark) Color(0xFFA8C7FA) else Color(0xFF0B57D0),
                )
            }
        }
        Text(
            text = item.title,
            fontSize = 12.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
