package com.example.ui.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConsoleEntry
import com.example.data.ConsoleFilterPreset
import com.example.data.ConsoleLevel
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoCodeSmallStyle
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoFontFamily

@Composable
fun ConsoleTab(
    logs: List<ConsoleEntry>,
    filterText: String,
    filterPreset: ConsoleFilterPreset,
    preserveLog: Boolean,
    commandHistory: List<String>,
    onFilterTextChange: (String) -> Unit,
    onFilterPresetChange: (ConsoleFilterPreset) -> Unit,
    onTogglePreserveLog: (Boolean) -> Unit,
    onClear: () -> Unit,
    onRunCommand: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    val dt = LocalDevToolsColors.current
    var commandInput by remember { mutableStateOf("") }
    var historyIndex by remember { mutableIntStateOf(-1) }
    var showLevelMenu by remember { mutableStateOf(false) }

    val filtered = remember(logs, filterText, filterPreset) {
        val q = filterText.trim().lowercase()
        logs.filter { entry ->
            val matchPreset = when (filterPreset) {
                ConsoleFilterPreset.ALL -> true
                ConsoleFilterPreset.ERROR -> entry.level == ConsoleLevel.ERROR
                ConsoleFilterPreset.WARN -> entry.level == ConsoleLevel.WARN
                ConsoleFilterPreset.INFO -> entry.level == ConsoleLevel.INFO || entry.level == ConsoleLevel.COMMAND || entry.level == ConsoleLevel.RESULT
                ConsoleFilterPreset.VERBOSE -> entry.level == ConsoleLevel.VERBOSE
            }
            val matchText = q.isEmpty() || entry.message.lowercase().contains(q) || entry.source.lowercase().contains(q)
            matchPreset && matchText
        }
    }

    val snippets = remember {
        listOf(
            "document.title",
            "location.href",
            "document.querySelectorAll('a').length",
            "Object.keys(localStorage)",
            "document.cookie",
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Chrome PC Console Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("console_clear_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = stringResource(R.string.cd_clear_logs),
                    tint = dt.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }

            // Filter text field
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
                    modifier = Modifier.fillMaxWidth().testTag("console_filter_input"),
                )
            }

            // Level dropdown
            Box {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showLevelMenu = true }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = filterPreset.label,
                        fontSize = 11.sp,
                        color = dt.textPrimary,
                        maxLines = 1,
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = dt.textSecondary, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(
                    expanded = showLevelMenu,
                    onDismissRequest = { showLevelMenu = false },
                    containerColor = dt.toolbar,
                ) {
                    ConsoleFilterPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (preset == filterPreset) "✓ ${preset.label}" else "   ${preset.label}",
                                    fontSize = 12.sp,
                                    color = if (preset == filterPreset) dt.activeTab else dt.textPrimary,
                                )
                            },
                            onClick = {
                                onFilterPresetChange(preset)
                                showLevelMenu = false
                            },
                        )
                    }
                }
            }
        }

        // Preserve log + quick snippets row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clickable { onTogglePreserveLog(!preserveLog) }
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = preserveLog,
                    onCheckedChange = onTogglePreserveLog,
                    modifier = Modifier.size(32.dp),
                )
                Text("Preserve", fontSize = 10.sp, color = dt.textSecondary)
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                snippets.forEach { snip ->
                    Text(
                        text = snip,
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = dt.activeTab,
                        modifier = Modifier
                            .background(dt.background, RoundedCornerShape(4.dp))
                            .border(1.dp, dt.border, RoundedCornerShape(4.dp))
                            .clickable { onRunCommand(snip) }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

        // Log entries list (newest at bottom like Chrome PC)
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "콘솔 출력이 없습니다. 아래 > 프롬프트에서 JS를 실행해 보세요.",
                    fontSize = 12.sp,
                    color = dt.textMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().background(dt.background),
                reverseLayout = true,
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val rowBg = when (entry.level) {
                        ConsoleLevel.ERROR -> dt.errorBg
                        ConsoleLevel.WARN -> dt.warnBg
                        else -> dt.background
                    }
                    val rowBorder = when (entry.level) {
                        ConsoleLevel.ERROR -> dt.errorBorder
                        ConsoleLevel.WARN -> dt.warnBorder
                        else -> dt.border.copy(alpha = 0.45f)
                    }
                    val textColor = when (entry.level) {
                        ConsoleLevel.ERROR -> dt.errorText
                        ConsoleLevel.WARN -> dt.warnText
                        ConsoleLevel.RESULT -> dt.textSecondary
                        ConsoleLevel.COMMAND -> dt.activeTab
                        else -> dt.textPrimary
                    }
                    val prefix = when (entry.level) {
                        ConsoleLevel.COMMAND -> "> "
                        ConsoleLevel.RESULT -> "← "
                        ConsoleLevel.ERROR -> "⊗ "
                        ConsoleLevel.WARN -> "⚠ "
                        else -> ""
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable { onCopy(entry.message) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = prefix + entry.message,
                                style = MonoCodeStyle,
                                color = textColor,
                                modifier = Modifier.weight(1f),
                            )
                            if (entry.source.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (entry.lineNumber > 0) "${entry.source.substringAfterLast('/')}:${entry.lineNumber}"
                                    else entry.source.substringAfterLast('/').take(18),
                                    style = MonoCodeSmallStyle,
                                    color = dt.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(rowBorder))
                    }
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

        // Chrome PC Console `>` REPL input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.background)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = ">",
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = dt.activeTab,
                modifier = Modifier.padding(end = 6.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (commandInput.isEmpty()) {
                    Text(
                        text = stringResource(R.string.console_prompt_hint),
                        style = MonoCodeSmallStyle,
                        color = dt.textMuted,
                    )
                }
                BasicTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    singleLine = true,
                    textStyle = MonoCodeStyle.copy(color = dt.textPrimary),
                    cursorBrush = SolidColor(dt.activeTab),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandInput.isNotBlank()) {
                                onRunCommand(commandInput)
                                commandInput = ""
                                historyIndex = -1
                            }
                        },
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("console_repl_input"),
                )
            }
            if (commandHistory.isNotEmpty()) {
                IconButton(onClick = {
                    val next = (historyIndex + 1).coerceAtMost(commandHistory.lastIndex)
                    historyIndex = next
                    commandInput = commandHistory[next]
                }) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "이전 명령", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
            IconButton(
                onClick = {
                    if (commandInput.isNotBlank()) {
                        onRunCommand(commandInput)
                        commandInput = ""
                        historyIndex = -1
                    }
                },
                modifier = Modifier.testTag("console_run_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = stringResource(R.string.cd_run_js),
                    tint = dt.activeTab,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
