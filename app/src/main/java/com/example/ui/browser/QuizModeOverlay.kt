package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.QuizUiState

/**
 * Floating in-app AI Screen Controller HUD for quizzes, math games, and interactive pages.
 * Shows live AI reasoning/calculation, optional goal hint, auto-click & continuous auto-play
 * toggles, and one-tap Start/Stop controls. Operates strictly inside DevShield's WebView.
 */
@Composable
fun QuizModeOverlay(
    visible: Boolean,
    uiState: QuizUiState,
    autoClick: Boolean,
    autoNext: Boolean,
    solvedCount: Int,
    isStartPage: Boolean,
    onToggleAutoClick: (Boolean) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onSolveNow: (String) -> Unit,
    onStop: () -> Unit,
    onOpenQuizLab: () -> Unit,
    onOpenAppCheckSetup: () -> Unit,
    onCloseMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var minimized by remember { mutableStateOf(false) }
    var goalHint by remember { mutableStateOf("") }
    val isBusy = uiState is QuizUiState.Scanning || uiState is QuizUiState.Solving || uiState is QuizUiState.Controlling

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 300.dp, max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = cs.surface.copy(alpha = 0.97f),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = if (isBusy) cs.primary else cs.outlineVariant,
            ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .size(30.dp)
                                .background(
                                    if (isBusy) cs.primary else cs.primaryContainer,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isBusy) Icons.Filled.TouchApp else Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = if (isBusy) cs.onPrimary else cs.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "AI 화면 제어 · 퀴즈/수학 자동 풀이",
                                style = MaterialTheme.typography.titleSmall,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "현재 웹페이지 전용 · 완료 ${solvedCount}회",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { minimized = !minimized },
                            modifier = Modifier.testTag("quiz_minimize_button"),
                        ) {
                            Icon(
                                imageVector = if (minimized) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (minimized) "펼치기" else "접기",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onCloseMode,
                            modifier = Modifier.testTag("quiz_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "AI 화면 제어 끄기",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = cs.primary,
                    )
                }

                // Live status card
                if (!minimized) {
                    when (uiState) {
                        is QuizUiState.Idle -> {
                            Text(
                                text = if (isStartPage) {
                                    "수학 게임이나 퀴즈 웹페이지를 열면 Gemini가 화면을 보고 직접 계산해 터치/입력합니다."
                                } else {
                                    "준비됨 — '연속 자동'을 켜면 다음 문제·라운드까지 알아서 계산해 계속 클릭합니다."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        is QuizUiState.Scanning -> {
                            Text(
                                text = "현재 화면의 문제·버튼·좌표를 읽는 중…",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        is QuizUiState.Solving -> {
                            Text(
                                text = "Gemini AI가 계산하고 다음 동작을 판단하는 중…",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        is QuizUiState.Controlling -> {
                            Text(
                                text = uiState.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        is QuizUiState.Solved -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.secondaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    if (uiState.question.isNotBlank()) {
                                        Text(
                                            text = uiState.question,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSecondaryContainer,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${if (uiState.didClick) "자동 실행 완료" else "정답 강조됨"}: ${uiState.answerText} (${uiState.confidence})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = cs.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (uiState.explanation.isNotBlank()) {
                                        Text(
                                            text = uiState.explanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSecondaryContainer.copy(alpha = 0.9f),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        is QuizUiState.Info -> {
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        is QuizUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.errorContainer.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = cs.onErrorContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = uiState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onErrorContainer,
                                        )
                                    }
                                    if ("App Check" in uiState.message || "attestation" in uiState.message.lowercase() || "API 키" in uiState.message) {
                                        androidx.compose.material3.TextButton(onClick = onOpenAppCheckSetup) {
                                            Text("Gemini API 키 설정 열기", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional goal hint input (e.g. "수학 문제 계산해서 입력 후 엔터")
                    OutlinedTextField(
                        value = goalHint,
                        onValueChange = { goalHint = it },
                        placeholder = {
                            Text("지시사항 (선택: 예) 계산해서 정답 클릭)", fontSize = 11.sp)
                        },
                        singleLine = true,
                        enabled = !isBusy,
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_goal_input"),
                    )

                    // Control switches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("자동 클릭·입력", fontSize = 12.sp, color = cs.onSurface)
                            Switch(
                                checked = autoClick,
                                onCheckedChange = onToggleAutoClick,
                                colors = SwitchDefaults.colors(checkedTrackColor = cs.primary),
                                modifier = Modifier
                                    .scale(0.75f)
                                    .testTag("quiz_autoclick_switch"),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("연속 자동", fontSize = 12.sp, color = cs.onSurface)
                            Switch(
                                checked = autoNext,
                                onCheckedChange = onToggleAutoNext,
                                colors = SwitchDefaults.colors(checkedTrackColor = cs.secondary),
                                modifier = Modifier
                                    .scale(0.75f)
                                    .testTag("quiz_autonext_switch"),
                            )
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isBusy) {
                        Button(
                            onClick = onStop,
                            colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quiz_stop_button"),
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("제어 중지", fontSize = 12.sp, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = { onSolveNow(goalHint) },
                            enabled = !isStartPage,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quiz_solve_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                when {
                                    autoClick && autoNext -> "연속 자동 실행"
                                    autoClick -> "계산 후 실행"
                                    else -> "정답 찾기"
                                },
                                fontSize = 12.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenQuizLab,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("quiz_lab_button"),
                    ) {
                        Text("퀴즈 테스트", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
