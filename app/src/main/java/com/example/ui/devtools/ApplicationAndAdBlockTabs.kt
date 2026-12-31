package com.example.ui.devtools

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AdBlockMode
import com.example.data.BlockCategory
import com.example.data.StorageEntry
import com.example.data.StorageScope
import com.example.data.TabState
import com.example.data.local.CustomFilterRuleEntity
import com.example.engine.UrlUtils
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoCodeSmallStyle
import com.example.ui.theme.MonoFontFamily

@Composable
fun ApplicationTab(
    activeScope: StorageScope,
    entries: List<StorageEntry>,
    onSelectScope: (StorageScope) -> Unit,
    onRefresh: () -> Unit,
    onSetItem: (String, String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearScope: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val dt = LocalDevToolsColors.current
    var showEditDialog by remember { mutableStateOf(false) }
    var editingKey by remember { mutableStateOf("") }
    var editingValue by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        // Storage scope selector + toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StorageScope.entries.forEach { scope ->
                val active = scope == activeScope
                Box(
                    modifier = Modifier
                        .background(if (active) dt.activeRow else dt.background, RoundedCornerShape(4.dp))
                        .border(1.dp, if (active) dt.activeTab else dt.border, RoundedCornerShape(4.dp))
                        .clickable { onSelectScope(scope) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = scope.label.replace(" Storage", ""),
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) dt.activeTab else dt.textSecondary,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {
                editingKey = ""
                editingValue = ""
                showEditDialog = true
            }) {
                Icon(Icons.Filled.Add, contentDescription = "항목 추가", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "새로고침", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onClearScope) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = "전체 비우기", tint = dt.errorText, modifier = Modifier.size(16.dp))
            }
        }
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth().background(dt.toolbar).padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text("Key", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.weight(0.38f))
            Text("Value", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = dt.textSecondary, modifier = Modifier.weight(0.62f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

        if (entries.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("${activeScope.label} 항목이 없습니다.", fontSize = 12.sp, color = dt.textMuted)
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().background(dt.background)) {
                items(entries, key = { "${it.scope}_${it.key}" }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingKey = item.key
                                editingValue = item.value
                                showEditDialog = true
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.key,
                                style = MonoCodeSmallStyle,
                                color = dt.domAttrName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.38f),
                            )
                            Text(
                                text = item.value,
                                style = MonoCodeSmallStyle,
                                color = dt.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.5f).clickable { onCopy(item.value) },
                            )
                            IconButton(onClick = { onRemoveItem(item.key) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "삭제", tint = dt.textMuted, modifier = Modifier.size(15.dp))
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(dt.border.copy(alpha = 0.5f)))
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = dt.toolbar,
            title = { Text("${activeScope.label} 편집", color = dt.textPrimary, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editingKey, onValueChange = { editingKey = it }, label = { Text("Key") }, singleLine = true)
                    OutlinedTextField(value = editingValue, onValueChange = { editingValue = it }, label = { Text("Value") }, maxLines = 4)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editingKey.isNotBlank()) onSetItem(editingKey.trim(), editingValue)
                    showEditDialog = false
                }) { Text("저장") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("취소") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdBlockTab(
    browserTab: TabState,
    adBlockEnabled: Boolean,
    mode: AdBlockMode,
    cosmeticEnabled: Boolean,
    isWhitelisted: Boolean,
    sessionBlockedTotal: Int,
    categoryCounts: Map<BlockCategory, Int>,
    customRules: List<CustomFilterRuleEntity>,
    onToggleAdBlockEnabled: (Boolean) -> Unit,
    onSetMode: (AdBlockMode) -> Unit,
    onToggleWhitelist: () -> Unit,
    onToggleCosmetic: (Boolean) -> Unit,
    onAddRule: (String, Boolean) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
) {
    val dt = LocalDevToolsColors.current
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var rulePattern by remember { mutableStateOf("") }
    var ruleIsAllow by remember { mutableStateOf(false) }
    val domain = UrlUtils.extractDomain(browserTab.url)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(dt.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Master ON/OFF switch for AdBlock
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (adBlockEnabled) dt.activeRow.copy(alpha = 0.45f) else dt.subToolbar, RoundedCornerShape(6.dp))
                    .border(1.dp, if (adBlockEnabled) dt.successAccent.copy(alpha = 0.55f) else dt.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (adBlockEnabled) dt.successAccent else dt.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text("광고 차단 전체 스위치", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = dt.textPrimary)
                        Text(
                            text = if (adBlockEnabled) "켜짐 (${mode.label} 모드)" else "꺼짐 — 모든 요청 허용됨",
                            fontSize = 10.sp,
                            color = if (adBlockEnabled) dt.successAccent else dt.textMuted,
                        )
                    }
                }
                Switch(checked = adBlockEnabled, onCheckedChange = onToggleAdBlockEnabled)
            }
        }
        // Stats summary row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatBox("현재 페이지", "${browserTab.blockedCount}", dt.errorText, Modifier.weight(1f))
                StatBox("팝업 차단", "${browserTab.popupBlockedCount}", dt.warnText, Modifier.weight(1f))
                StatBox("요소 숨김", "${browserTab.cosmeticHiddenCount}", dt.infoAccent, Modifier.weight(1f))
                StatBox("세션 누적", "$sessionBlockedTotal", dt.successAccent, Modifier.weight(1f))
            }
        }

        // Mode Selector
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dt.subToolbar, RoundedCornerShape(6.dp))
                    .border(1.dp, dt.border, RoundedCornerShape(6.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = dt.successAccent, modifier = Modifier.size(16.dp))
                    Text("차단 강도 (기본값: 균형)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = dt.textPrimary)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AdBlockMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { onSetMode(m) },
                            label = { Text(m.label, fontSize = 11.sp) },
                        )
                    }
                }
                Text(mode.description, fontSize = 11.sp, color = dt.textSecondary)
            }
        }

        // Toggles
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dt.subToolbar, RoundedCornerShape(6.dp))
                    .border(1.dp, dt.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                if (domain.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("$domain 보호 활성", fontSize = 12.sp, color = dt.textPrimary, modifier = Modifier.weight(1f))
                        Switch(checked = !isWhitelisted, onCheckedChange = { onToggleWhitelist() })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("코스메틱 필터 (광고 배너 CSS 숨김)", fontSize = 12.sp, color = dt.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = cosmeticEnabled, onCheckedChange = onToggleCosmetic)
                }
            }
        }

        // Category breakdown
        if (categoryCounts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categoryCounts.entries.take(4).forEach { (cat, count) ->
                        Box(
                            modifier = Modifier
                                .background(dt.subToolbar, RoundedCornerShape(4.dp))
                                .border(1.dp, dt.border, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text("${cat.label}: $count", fontFamily = MonoFontFamily, fontSize = 10.sp, color = dt.textPrimary)
                        }
                    }
                }
            }
        }

        // Custom Filter Rules Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("사용자 정의 규칙 (${customRules.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = dt.textPrimary)
                TextButton(onClick = { showAddRuleDialog = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("규칙 추가", fontSize = 11.sp, color = dt.activeTab)
                }
            }
        }

        if (customRules.isEmpty()) {
            item {
                Text(
                    text = "추가된 사용자 규칙이 없습니다. Network 탭 요청 상세에서 원탭으로 도메인을 차단/허용할 수 있습니다.",
                    fontSize = 11.sp,
                    color = dt.textMuted,
                )
            }
        } else {
            items(customRules, key = { it.id }) { rule ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(dt.subToolbar, RoundedCornerShape(6.dp))
                        .border(1.dp, dt.border, RoundedCornerShape(6.dp))
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (rule.isAllowRule) "ALLOW" else "BLOCK",
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (rule.isAllowRule) dt.successAccent else dt.errorText,
                        modifier = Modifier.width(44.dp),
                    )
                    Text(
                        text = rule.pattern,
                        style = MonoCodeSmallStyle,
                        color = dt.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = rule.isEnabled, onCheckedChange = { onToggleRule(rule.id, it) })
                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "규칙 삭제", tint = dt.textMuted, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            containerColor = dt.toolbar,
            title = { Text("사용자 정의 필터 규칙", color = dt.textPrimary, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rulePattern,
                        onValueChange = { rulePattern = it },
                        label = { Text("도메인 또는 URL 패턴") },
                        placeholder = { Text("예: ads.example.com") },
                        singleLine = true,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !ruleIsAllow, onClick = { ruleIsAllow = false }, label = { Text("차단") })
                        FilterChip(selected = ruleIsAllow, onClick = { ruleIsAllow = true }, label = { Text("허용") })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (rulePattern.isNotBlank()) {
                        onAddRule(rulePattern, ruleIsAllow)
                        rulePattern = ""
                    }
                    showAddRuleDialog = false
                }) { Text("추가") }
            },
            dismissButton = {
                TextButton(onClick = { showAddRuleDialog = false }) { Text("취소") }
            },
        )
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val dt = LocalDevToolsColors.current
    Column(
        modifier = modifier
            .background(dt.subToolbar, RoundedCornerShape(6.dp))
            .border(1.dp, dt.border, RoundedCornerShape(6.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontFamily = MonoFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
        Text(label, fontSize = 9.sp, color = dt.textSecondary, maxLines = 1)
    }
}
