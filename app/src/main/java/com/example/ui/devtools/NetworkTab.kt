package com.example.ui.devtools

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.NetworkEntry
import com.example.data.NetworkFilterChip
import com.example.data.NetworkResourceType
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoCodeSmallStyle
import com.example.ui.theme.MonoFontFamily

@Composable
fun NetworkTab(
    entries: List<NetworkEntry>,
    isRecording: Boolean,
    filterText: String,
    filterChip: NetworkFilterChip,
    preserveLog: Boolean,
    disableCache: Boolean,
    selectedEntry: NetworkEntry?,
    onToggleRecord: () -> Unit,
    onClear: () -> Unit,
    onFilterTextChange: (String) -> Unit,
    onFilterChipChange: (NetworkFilterChip) -> Unit,
    onTogglePreserveLog: (Boolean) -> Unit,
    onToggleDisableCache: (Boolean) -> Unit,
    onSelectEntry: (NetworkEntry?) -> Unit,
    onAddDomainRule: (String, Boolean) -> Unit,
    onCopy: (String) -> Unit,
) {
    val dt = LocalDevToolsColors.current
    val filtered = remember(entries, filterText, filterChip) {
        val q = filterText.trim().lowercase()
        entries.filter { e ->
            val matchChip = when (filterChip) {
                NetworkFilterChip.ALL -> true
                NetworkFilterChip.XHR -> e.resourceType == NetworkResourceType.XHR
                NetworkFilterChip.JS -> e.resourceType == NetworkResourceType.SCRIPT
                NetworkFilterChip.CSS -> e.resourceType == NetworkResourceType.CSS
                NetworkFilterChip.IMG -> e.resourceType == NetworkResourceType.IMG
                NetworkFilterChip.DOC -> e.resourceType == NetworkResourceType.DOC
                NetworkFilterChip.BLOCKED -> e.isBlocked
            }
            val matchText = q.isEmpty() || e.url.lowercase().contains(q) || e.name.lowercase().contains(q)
            matchChip && matchText
        }
    }

    val maxSpanMs = remember(entries) {
        (entries.maxOfOrNull { it.startOffsetMs + it.durationMs } ?: 1000L).coerceAtLeast(300L)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Chrome PC Network Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(onClick = onToggleRecord) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(if (isRecording) dt.waterfallBlocked else dt.textMuted, CircleShape),
                )
            }
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Block, contentDescription = stringResource(R.string.cd_clear_logs), tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(dt.background, RoundedCornerShape(4.dp))
                    .border(1.dp, dt.border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                if (filterText.isEmpty()) {
                    Text(stringResource(R.string.filter_placeholder), style = MonoCodeSmallStyle, color = dt.textMuted)
                }
                BasicTextField(
                    value = filterText,
                    onValueChange = onFilterTextChange,
                    singleLine = true,
                    textStyle = MonoCodeSmallStyle.copy(color = dt.textPrimary),
                    cursorBrush = SolidColor(dt.activeTab),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.clickable { onTogglePreserveLog(!preserveLog) }.padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = preserveLog, onCheckedChange = onTogglePreserveLog, modifier = Modifier.size(30.dp))
                Text("Preserve", fontSize = 9.sp, color = dt.textSecondary)
            }
            Row(
                modifier = Modifier.clickable { onToggleDisableCache(!disableCache) }.padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = disableCache, onCheckedChange = onToggleDisableCache, modifier = Modifier.size(30.dp))
                Text("No cache", fontSize = 9.sp, color = dt.textSecondary)
            }
        }

        // Type filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NetworkFilterChip.entries.forEach { chip ->
                val active = chip == filterChip
                Box(
                    modifier = Modifier
                        .background(if (active) dt.activeRow else dt.background, RoundedCornerShape(4.dp))
                        .border(1.dp, if (active) dt.activeTab else dt.border, RoundedCornerShape(4.dp))
                        .clickable { onFilterChipChange(chip) }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (chip == NetworkFilterChip.BLOCKED) {
                            "${chip.label}(${entries.count { it.isBlocked }})"
                        } else chip.label,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            chip == NetworkFilterChip.BLOCKED && active -> dt.errorText
                            active -> dt.activeTab
                            else -> dt.textSecondary
                        },
                    )
                }
            }
        }

        // Column headers (Chrome PC table)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.toolbar)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Name", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.weight(0.42f))
            Text("Status", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.width(46.dp))
            Text("Type", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.width(48.dp))
            Text("Waterfall", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.weight(0.24f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

        // Requests table (+ adaptive side-by-side inspector on Galaxy Tab)
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("기록된 네트워크 요청이 없습니다.", fontSize = 12.sp, color = dt.textMuted)
            }
        } else {
            val tablePane: @Composable (Modifier) -> Unit = { mod ->
                LazyColumn(
                    modifier = mod.background(dt.background),
                ) {
                items(filtered, key = { it.id }) { entry ->
                    val isSelected = selectedEntry?.id == entry.id
                    val statusColor = when {
                        entry.isBlocked -> dt.errorText
                        entry.statusCode >= 400 -> dt.errorText
                        entry.statusCode >= 300 -> dt.warnText
                        else -> dt.successAccent
                    }
                    val barColor = when {
                        entry.isBlocked -> dt.waterfallBlocked
                        entry.resourceType == NetworkResourceType.SCRIPT -> dt.waterfallScript
                        entry.resourceType == NetworkResourceType.CSS -> dt.waterfallStyle
                        entry.resourceType == NetworkResourceType.IMG -> dt.waterfallImg
                        else -> dt.waterfallFetch
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                when {
                                    isSelected -> dt.activeRow
                                    entry.isBlocked -> dt.errorBg
                                    else -> dt.background
                                },
                            )
                            .clickable { onSelectEntry(entry) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(0.42f)) {
                                Text(
                                    text = entry.name,
                                    style = MonoCodeSmallStyle,
                                    color = if (entry.isBlocked) dt.errorText else dt.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (entry.isBlocked) "(blocked:devshield)" else entry.domain,
                                    fontSize = 9.sp,
                                    color = if (entry.isBlocked) dt.errorText.copy(alpha = 0.8f) else dt.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (entry.isBlocked) "BLK" else entry.statusCode.toString(),
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier.width(46.dp),
                            )
                            Text(
                                text = entry.resourceType.label,
                                fontSize = 10.sp,
                                color = dt.textSecondary,
                                modifier = Modifier.width(48.dp),
                                maxLines = 1,
                            )
                            // Inline waterfall timing bar
                            Box(
                                modifier = Modifier
                                    .weight(0.24f)
                                    .height(10.dp)
                                    .background(dt.subToolbar, RoundedCornerShape(2.dp)),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                val startFraction = (entry.startOffsetMs.toFloat() / maxSpanMs).coerceIn(0f, 0.82f)
                                val widthFraction = ((entry.durationMs.coerceAtLeast(18L).toFloat()) / maxSpanMs).coerceIn(0.14f, 1f - startFraction)
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (startFraction > 0f) Spacer(Modifier.weight(startFraction))
                                    Box(
                                        modifier = Modifier
                                            .weight(widthFraction)
                                            .fillMaxHeight()
                                            .padding(vertical = 2.dp)
                                            .background(barColor, RoundedCornerShape(2.dp)),
                                    )
                                    val rest = (1f - startFraction - widthFraction).coerceAtLeast(0.001f)
                                    Spacer(Modifier.weight(rest))
                                }
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(dt.border.copy(alpha = 0.5f)))
                    }
                }
                }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val detail = selectedEntry
                val sideBySide = maxWidth >= 540.dp && detail != null
                if (sideBySide && detail != null) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        tablePane(Modifier.weight(0.55f).fillMaxHeight())
                        Box(Modifier.width(1.5.dp).fillMaxHeight().background(dt.border))
                        NetworkDetailPane(
                            entry = detail,
                            onAddDomainRule = onAddDomainRule,
                            onCopy = onCopy,
                            onClose = { onSelectEntry(null) },
                            modifier = Modifier.weight(0.45f).fillMaxHeight(),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        tablePane(Modifier.weight(if (detail != null) 0.5f else 1f).fillMaxWidth())
                        if (detail != null) {
                            NetworkDetailPane(
                                entry = detail,
                                onAddDomainRule = onAddDomainRule,
                                onCopy = onCopy,
                                onClose = { onSelectEntry(null) },
                                modifier = Modifier.weight(0.5f).fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkDetailPane(
    entry: NetworkEntry,
    onAddDomainRule: (String, Boolean) -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dt = LocalDevToolsColors.current
    var detailTab by remember { mutableIntStateOf(0) } // 0=Headers, 1=Payload, 2=Response, 3=Timing

    Column(modifier = modifier.fillMaxWidth().background(dt.background)) {
        Box(Modifier.fillMaxWidth().height(1.5.dp).background(dt.border))
        Row(
            modifier = Modifier.fillMaxWidth().background(dt.toolbar),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "상세 닫기", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            listOf("Headers", "Payload", "Response", "Timing").forEachIndexed { idx, label ->
                val active = detailTab == idx
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { detailTab = idx }
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) dt.activeTab else dt.textSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.width(42.dp).height(2.dp).background(if (active) dt.activeTab else androidx.compose.ui.graphics.Color.Transparent))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            when (detailTab) {
                0 -> {
                    DetailKV("Request URL", entry.url)
                    DetailKV("Method", entry.method)
                    DetailKV("Status", if (entry.isBlocked) "Blocked (${entry.blockReason})" else "${entry.statusCode} ${entry.statusText}")
                    DetailKV("Type", entry.resourceType.label)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (entry.domain.isNotBlank() && entry.domain != "data-uri") {
                            TextButton(onClick = { onAddDomainRule(entry.domain, false) }) {
                                Text("이 도메인 차단", fontSize = 11.sp, color = dt.errorText)
                            }
                            TextButton(onClick = { onAddDomainRule(entry.domain, true) }) {
                                Text("허용 규칙 추가", fontSize = 11.sp, color = dt.successAccent)
                            }
                        }
                        TextButton(onClick = { onCopy(entry.url) }) {
                            Text("URL 복사", fontSize = 11.sp, color = dt.activeTab)
                        }
                    }
                    entry.requestHeaders.forEach { (k, v) -> DetailKV(k, v) }
                }
                1 -> {
                    Text(
                        text = entry.requestPayload.ifBlank { "요청 Payload가 없습니다." },
                        style = MonoCodeSmallStyle,
                        color = dt.textPrimary,
                    )
                }
                2 -> {
                    Text(
                        text = entry.responsePreview.ifBlank {
                            if (entry.isBlocked) "DevShield에 의해 차단되어 응답 본문이 없습니다."
                            else "브릿지(Fetch/XHR)로 캡처된 응답 본문이 없습니다."
                        },
                        style = MonoCodeSmallStyle,
                        color = dt.textPrimary,
                    )
                }
                else -> {
                    DetailKV("Start Offset", "${entry.startOffsetMs} ms")
                    DetailKV("Duration", "${entry.durationMs} ms")
                    DetailKV("Size", if (entry.sizeBytes >= 0) "${entry.sizeBytes} B" else "n/a")
                }
            }
        }
    }
}

@Composable
private fun DetailKV(key: String, value: String) {
    val dt = LocalDevToolsColors.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Text("$key: ", style = MonoCodeSmallStyle, color = dt.domAttrName, fontWeight = FontWeight.SemiBold)
        Text(value, style = MonoCodeSmallStyle, color = dt.textPrimary, modifier = Modifier.weight(1f))
    }
}
