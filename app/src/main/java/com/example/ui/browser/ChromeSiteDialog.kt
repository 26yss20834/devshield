package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JsDialogRequest
import com.example.data.JsDialogType
import com.example.ui.theme.LocalDevToolsColors
import com.example.ui.theme.UiFontFamily

/**
 * Faithful Chrome Desktop (PC) floating top-center JavaScript dialog
 * ("<site> 내용:" / "<site> says") for alert(), confirm(), prompt(), and beforeunload.
 */
@Composable
fun ChromeSiteDialogOverlay(
    dialog: JsDialogRequest?,
    onConfirm: (inputValue: String, suppressMore: Boolean) -> Unit,
    onCancel: (suppressMore: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dt = LocalDevToolsColors.current
    val isDark = dt.isDark
    val cardBg = if (isDark) Color(0xFF292A2D) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF3C4043) else Color(0xFFDADCE0)
    val titleColor = if (isDark) Color(0xFFE8EAED) else Color(0xFF202124)
    val bodyColor = if (isDark) Color(0xFFBDC1C6) else Color(0xFF474747)
    val primaryBlue = if (isDark) Color(0xFFA8C7FA) else Color(0xFF0B57D0)
    val onPrimaryBlue = if (isDark) Color(0xFF062E6F) else Color(0xFFFFFFFF)
    val outlineColor = if (isDark) Color(0xFF5F6368) else Color(0xFF747775)

    var promptText by remember(dialog?.id) { mutableStateOf(dialog?.defaultValue.orEmpty()) }
    var suppressMore by remember(dialog?.id) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(dialog?.id) {
        if (dialog?.type == JsDialogType.PROMPT) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    AnimatedVisibility(
        visible = dialog != null,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier.fillMaxSize(),
    ) {
        val current = dialog ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDark) 0.38f else 0.14f))
                .clickable(enabled = false) {}, // Modal scrim just like Chrome PC tab-modal dialog
            contentAlignment = Alignment.TopCenter,
        ) {
            Surface(
                modifier = Modifier
                    .padding(top = 6.dp, start = 16.dp, end = 16.dp)
                    .widthIn(min = 280.dp, max = 448.dp)
                    .fillMaxWidth()
                    .testTag("chrome_site_dialog"),
                shape = RoundedCornerShape(12.dp),
                color = cardBg,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    val headerText = when (current.type) {
                        JsDialogType.BEFORE_UNLOAD -> "사이트에서 나가시겠습니까?"
                        else -> "${current.originDomain.ifBlank { "이 페이지" }} 내용:"
                    }
                    Text(
                        text = headerText,
                        fontFamily = UiFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        color = titleColor,
                        maxLines = 1,
                    )

                    Spacer(Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        val bodyText = when (current.type) {
                            JsDialogType.BEFORE_UNLOAD -> current.message.ifBlank {
                                "변경사항이 저장되지 않을 수 있습니다."
                            }
                            else -> current.message
                        }
                        Text(
                            text = bodyText,
                            fontFamily = UiFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = bodyColor,
                        )
                    }

                    if (current.type == JsDialogType.PROMPT) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            singleLine = true,
                            shape = RoundedCornerShape(6.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = primaryBlue,
                                unfocusedBorderColor = outlineColor,
                                focusedTextColor = titleColor,
                                unfocusedTextColor = titleColor,
                                cursorColor = primaryBlue,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = { onConfirm(promptText, suppressMore) },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("chrome_prompt_input"),
                        )
                    }

                    if (current.showPreventMoreCheckbox) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { suppressMore = !suppressMore }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = suppressMore,
                                onCheckedChange = { suppressMore = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = primaryBlue,
                                    checkmarkColor = onPrimaryBlue,
                                ),
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "이 페이지에서 추가 대화상자 생성 금지",
                                fontFamily = UiFontFamily,
                                fontSize = 12.sp,
                                color = bodyColor,
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Chrome PC right-aligned button row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (current.type != JsDialogType.ALERT) {
                            OutlinedButton(
                                onClick = { onCancel(suppressMore) },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, outlineColor.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryBlue),
                                modifier = Modifier.testTag("chrome_dialog_cancel"),
                            ) {
                                Text(
                                    text = "취소",
                                    fontFamily = UiFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Button(
                            onClick = { onConfirm(promptText, suppressMore) },
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryBlue,
                                contentColor = onPrimaryBlue,
                            ),
                            modifier = Modifier.testTag("chrome_dialog_ok"),
                        ) {
                            Text(
                                text = if (current.type == JsDialogType.BEFORE_UNLOAD) "나가기" else "확인",
                                fontFamily = UiFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
