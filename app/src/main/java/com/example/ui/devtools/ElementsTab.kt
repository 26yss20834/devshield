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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BoxModelValues
import com.example.data.DomNode
import com.example.data.SelectedDomDetail
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.MonoCodeSmallStyle
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoFontFamily

@Composable
fun ElementsTab(
    domNodes: List<DomNode>,
    selectedDetail: SelectedDomDetail?,
    pageSource: String?,
    onRefresh: () -> Unit,
    onToggleExpand: (String) -> Unit,
    onSelectNode: (String) -> Unit,
    onClearHighlight: () -> Unit,
    onApplyInlineStyle: (String, String, String) -> Unit,
    onHideElement: (String) -> Unit,
    onOpenSource: () -> Unit,
    onCloseSource: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val dt = LocalDevToolsColors.current
    var filterQuery by remember { mutableStateOf("") }
    var subTab by remember { mutableIntStateOf(0) } // 0=Styles, 1=Computed(BoxModel), 2=Props
    var showAddCssDialog by remember { mutableStateOf(false) }

    // Filter visible tree respecting collapsed parents
    val visibleNodes = remember(domNodes, filterQuery) {
        if (filterQuery.isNotBlank()) {
            val q = filterQuery.lowercase()
            domNodes.filter {
                it.tag.contains(q) || it.idAttr.lowercase().contains(q) ||
                    it.classAttr.lowercase().contains(q) || it.textPreview.lowercase().contains(q)
            }
        } else {
            val result = mutableListOf<DomNode>()
            var collapsedDepth = Int.MAX_VALUE
            for (node in domNodes) {
                if (node.depth <= collapsedDepth) {
                    collapsedDepth = Int.MAX_VALUE
                    result.add(node)
                    if (node.hasChildren && !node.isExpanded) {
                        collapsedDepth = node.depth
                    }
                }
            }
            result
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(dt.subToolbar)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "DOM 새로고침", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onOpenSource) {
                Icon(Icons.Filled.Code, contentDescription = "전체 HTML 소스 보기", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(dt.background, RoundedCornerShape(4.dp))
                    .border(1.dp, dt.border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                if (filterQuery.isEmpty()) {
                    Text("Find by tag, .class, #id", style = MonoCodeSmallStyle, color = dt.textMuted)
                }
                BasicTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    singleLine = true,
                    textStyle = MonoCodeSmallStyle.copy(color = dt.textPrimary),
                    cursorBrush = SolidColor(dt.activeTab),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (selectedDetail != null) {
                IconButton(onClick = onClearHighlight) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = "하이라이트 해제", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

        // Body: Side-by-side on Galaxy Tab wide panels, top/bottom on narrow panels
        if (domNodes.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "표시할 DOM이 없습니다. 웹페이지 또는 Test Lab을 열어주세요.",
                    fontSize = 12.sp,
                    color = dt.textSecondary,
                )
            }
        } else {
            val domTreePane: @Composable (Modifier) -> Unit = { mod ->
                LazyColumn(
                    modifier = mod
                        .background(dt.background),
                ) {
                items(visibleNodes, key = { "${it.path}_${it.depth}" }) { node ->
                    val isSelected = selectedDetail?.selector == node.path
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) dt.activeRow else dt.background)
                            .clickable { onSelectNode(node.path) }
                            .padding(
                                start = (6 + (node.depth.coerceAtMost(8) * 12)).dp,
                                end = 8.dp,
                                top = 3.dp,
                                bottom = 3.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (node.hasChildren && filterQuery.isBlank()) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onToggleExpand(node.path) }
                                    .padding(horizontal = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (node.isExpanded) "▾" else "▸",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = dt.textSecondary,
                                )
                            }
                        } else {
                            Spacer(Modifier.width(12.dp))
                        }

                        val annotated = remember(node, dt) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = dt.domPunctuation)) { append("<") }
                                withStyle(SpanStyle(color = dt.domTag, fontWeight = FontWeight.Medium)) { append(node.tag) }
                                if (node.idAttr.isNotBlank()) {
                                    append(" ")
                                    withStyle(SpanStyle(color = dt.domAttrName)) { append("id") }
                                    withStyle(SpanStyle(color = dt.domPunctuation)) { append("=") }
                                    withStyle(SpanStyle(color = dt.domAttrValue)) { append("\"${node.idAttr}\"") }
                                }
                                if (node.classAttr.isNotBlank()) {
                                    append(" ")
                                    withStyle(SpanStyle(color = dt.domAttrName)) { append("class") }
                                    withStyle(SpanStyle(color = dt.domPunctuation)) { append("=") }
                                    withStyle(SpanStyle(color = dt.domAttrValue)) { append("\"${node.classAttr.take(36)}\"") }
                                }
                                withStyle(SpanStyle(color = dt.domPunctuation)) { append(">") }
                                if (node.textPreview.isNotBlank()) {
                                    append(" ")
                                    withStyle(SpanStyle(color = dt.textPrimary)) { append(node.textPreview.take(34)) }
                                }
                            }
                        }
                        Text(
                            text = annotated,
                            style = MonoCodeStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                }
            }

            val inspectorPane: @Composable (Modifier) -> Unit = { mod ->
                if (selectedDetail != null) {
                    Column(
                        modifier = mod
                            .background(dt.background),
                    ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(dt.toolbar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("Styles", "Computed", "Props").forEachIndexed { idx, label ->
                        val active = subTab == idx
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { subTab = idx }
                                .padding(horizontal = 10.dp),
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
                            Box(
                                Modifier
                                    .width(42.dp)
                                    .height(2.dp)
                                    .background(if (active) dt.activeTab else androidx.compose.ui.graphics.Color.Transparent),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showAddCssDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "CSS 속성 추가", tint = dt.textSecondary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { onCopy(selectedDetail.selector) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "선택자 복사", tint = dt.textSecondary, modifier = Modifier.size(15.dp))
                    }
                    IconButton(onClick = { onHideElement(selectedDetail.selector) }) {
                        Icon(Icons.Filled.VisibilityOff, contentDescription = "요소 숨기기", tint = dt.errorText, modifier = Modifier.size(15.dp))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(dt.border))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when (subTab) {
                        0 -> {
                            Text(
                                text = "${selectedDetail.selector} { /* inline */ }",
                                style = MonoCodeSmallStyle,
                                color = dt.domTag,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (selectedDetail.inlineStyles.isEmpty()) {
                                Text(
                                    text = "인라인 스타일 없음 — + 버튼으로 실시간 CSS를 적용해 보세요.",
                                    style = MonoCodeSmallStyle,
                                    color = dt.textMuted,
                                )
                            } else {
                                selectedDetail.inlineStyles.forEach { (k, v) ->
                                    Text(
                                        text = buildAnnotatedString {
                                            append("  ")
                                            withStyle(SpanStyle(color = dt.domAttrName)) { append(k) }
                                            append(": ")
                                            withStyle(SpanStyle(color = dt.domAttrValue)) { append(v) }
                                            append(";")
                                        },
                                        style = MonoCodeSmallStyle,
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "outerHTML 미리보기",
                                style = MonoCodeSmallStyle,
                                color = dt.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(dt.subToolbar, RoundedCornerShape(4.dp))
                                    .border(1.dp, dt.border, RoundedCornerShape(4.dp))
                                    .padding(6.dp)
                                    .clickable { onCopy(selectedDetail.outerHtml) },
                            ) {
                                Text(
                                    text = selectedDetail.outerHtml.take(500),
                                    style = MonoCodeSmallStyle,
                                    color = dt.textPrimary,
                                )
                            }
                        }
                        1 -> {
                            ChromeBoxModelDiagram(box = selectedDetail.boxModel)
                            Spacer(Modifier.height(6.dp))
                            selectedDetail.computedStyles.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(k, style = MonoCodeSmallStyle, color = dt.domAttrName, modifier = Modifier.weight(0.42f))
                                    Text(v, style = MonoCodeSmallStyle, color = dt.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.58f))
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = "Attributes (${selectedDetail.attributes.size})",
                                style = MonoCodeSmallStyle,
                                color = dt.textSecondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            selectedDetail.attributes.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(k, style = MonoCodeSmallStyle, color = dt.domAttrName, modifier = Modifier.weight(0.35f))
                                    Text(v, style = MonoCodeSmallStyle, color = dt.domAttrValue, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.65f))
                                }
                            }
                        }
                    }
                }
            }
            }
            }

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val sideBySide = maxWidth >= 540.dp && selectedDetail != null
                if (sideBySide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        domTreePane(Modifier.weight(0.54f).fillMaxHeight())
                        Box(Modifier.width(1.5.dp).fillMaxHeight().background(dt.border))
                        inspectorPane(Modifier.weight(0.46f).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        domTreePane(Modifier.weight(if (selectedDetail != null) 0.52f else 1f).fillMaxWidth())
                        if (selectedDetail != null) {
                            Box(Modifier.fillMaxWidth().height(1.5.dp).background(dt.border))
                            inspectorPane(Modifier.weight(0.48f).fillMaxWidth())
                        }
                    }
                }
            }
        }
    }

    if (showAddCssDialog && selectedDetail != null) {
        var prop by remember { mutableStateOf("background") }
        var value by remember { mutableStateOf("rgba(255, 235, 59, 0.35)") }
        AlertDialog(
            onDismissRequest = { showAddCssDialog = false },
            containerColor = dt.toolbar,
            title = { Text("라이브 CSS 수정", color = dt.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedDetail.selector, style = MonoCodeSmallStyle, color = dt.domTag)
                    OutlinedTextField(value = prop, onValueChange = { prop = it }, label = { Text("속성 (예: color)") }, singleLine = true)
                    OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("값 (예: red)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (prop.isNotBlank()) onApplyInlineStyle(selectedDetail.selector, prop.trim(), value.trim())
                    showAddCssDialog = false
                }) { Text("적용") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCssDialog = false }) { Text("취소") }
            },
        )
    }

    if (pageSource != null) {
        AlertDialog(
            onDismissRequest = onCloseSource,
            containerColor = dt.background,
            title = { Text("페이지 HTML 소스", color = dt.textPrimary, fontSize = 15.sp) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .background(dt.subToolbar, RoundedCornerShape(6.dp))
                        .border(1.dp, dt.border, RoundedCornerShape(6.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(8.dp),
                ) {
                    Text(text = pageSource, style = MonoCodeSmallStyle, color = dt.textPrimary)
                }
            },
            confirmButton = {
                TextButton(onClick = { onCopy(pageSource) }) { Text("복사") }
            },
            dismissButton = {
                TextButton(onClick = onCloseSource) { Text("닫기") }
            },
        )
    }
}

@Composable
private fun ChromeBoxModelDiagram(box: BoxModelValues) {
    val dt = LocalDevToolsColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(dt.boxMargin)
            .border(1.dp, dt.border)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text("margin", fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopStart))
        Text("${box.marginTop}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopCenter))
        Text("${box.marginBottom}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.BottomCenter))
        Text("${box.marginLeft}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.CenterStart))
        Text("${box.marginRight}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.CenterEnd))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .background(dt.boxBorder)
                .border(1.dp, dt.border)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text("border", fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopStart))
            Text("${box.borderTop}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopCenter))
            Text("${box.borderBottom}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.BottomCenter))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .background(dt.boxPadding)
                    .border(1.dp, dt.border)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text("padding", fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopStart))
                Text("${box.paddingTop}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.TopCenter))
                Text("${box.paddingBottom}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.BottomCenter))
                Text("${box.paddingLeft}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.CenterStart))
                Text("${box.paddingRight}", fontFamily = MonoFontFamily, fontSize = 9.sp, color = dt.boxLabel, modifier = Modifier.align(Alignment.CenterEnd))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                        .background(dt.boxContent)
                        .border(1.dp, dt.border)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${box.width} × ${box.height}",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = dt.boxLabel,
                    )
                }
            }
        }
    }
}
