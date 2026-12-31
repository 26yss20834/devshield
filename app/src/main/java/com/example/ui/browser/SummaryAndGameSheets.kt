package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import android.os.Build
import com.example.BuildConfig
import com.example.engine.DEFAULT_GEMINI_MODELS
import com.example.engine.GEMINI_MODEL_AUTO
import com.example.engine.GameDebugPatch
import com.example.engine.GeminiKeyStoreSnapshot
import com.example.engine.GeminiKeyTestResult
import com.example.engine.GeminiModelOption
import com.example.engine.MAX_GEMINI_KEYS
import com.example.firebase.AppCheckDiagnosticStatus
import com.example.firebase.AppCheckUserMode
import com.example.ui.GameDevUiState
import com.example.ui.SummaryUiState
import com.example.ui.theme.MonoFontFamily

@Composable
fun PageSummaryDialog(
    pageTitle: String,
    uiState: SummaryUiState,
    onRetry: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenAppCheckSetup: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Summarize,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("AI 웹사이트 요약")
                if (pageTitle.isNotBlank()) {
                    Text(
                        text = pageTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (uiState) {
                    is SummaryUiState.Idle -> {
                        Text("현재 웹페이지를 요약할 준비가 되었습니다.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                    }
                    is SummaryUiState.Loading -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Gemini AI가 페이지 본문을 읽고 요약하는 중…", style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    }
                    is SummaryUiState.Streaming -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(uiState.text, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    }
                    is SummaryUiState.Success -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    is SummaryUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.errorContainer.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(18.dp))
                                    Text(uiState.message, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer)
                                }
                                if ("App Check" in uiState.message || "attestation" in uiState.message.lowercase() || "API 키" in uiState.message) {
                                    TextButton(onClick = onOpenAppCheckSetup) {
                                        Text("Gemini API 키 설정 열기")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (uiState is SummaryUiState.Success) {
                    OutlinedButton(onClick = { onCopy(uiState.text) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("복사", fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = onRetry,
                    enabled = uiState !is SummaryUiState.Loading && uiState !is SummaryUiState.Streaming,
                    modifier = Modifier.testTag("summary_retry_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("다시 요약", fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

/**
 * Floating in-app Game Developer / Debug Sandbox HUD.
 * Generates transparent client-side JS commands via Firebase AI Logic and runs them
 * strictly inside DevShield's active WebView page (like Chrome F12 Console).
 */
@Composable
fun GameDevModeOverlay(
    visible: Boolean,
    uiState: GameDevUiState,
    lastPatch: GameDebugPatch?,
    isStartPage: Boolean,
    onGenerateAndRun: (String, Boolean) -> Unit,
    onRunPatch: (String) -> Unit,
    onRevertPatch: (String) -> Unit,
    onOpenGameLab: () -> Unit,
    onOpenAppCheckSetup: () -> Unit,
    onCloseMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var minimized by remember { mutableStateOf(false) }
    var promptInput by remember { mutableStateOf("공격력 최대, 방어력 최대, 무적 모드로 테스트 설정해줘") }
    val isBusy = uiState is GameDevUiState.Inspecting || uiState is GameDevUiState.Generating

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 304.dp, max = 450.dp)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = cs.surface.copy(alpha = 0.98f),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, if (isBusy) cs.primary else cs.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                                .background(cs.tertiaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = cs.onTertiaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column {
                            Text("AI 게임 개발자 모드", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1)
                            Text(
                                text = "로컬/소유 웹게임 JS 디버그 전용",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { minimized = !minimized }) {
                            Icon(
                                imageVector = if (minimized) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (minimized) "펼치기" else "접기",
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = onCloseMode, modifier = Modifier.testTag("gamedev_close_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "닫기", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp))
                }

                if (!minimized) {
                    // Quick preset chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val presets = listOf(
                            "공격·방어 최대" to "공격력 9999, 방어력 9999로 최대로 설정해줘",
                            "무적+HP 최대" to "무적 모드 켜고 HP/maxHp를 9999로 설정해줘",
                            "속도·골드 최대" to "이동속도 5배, 치명타 100%, 골드 99999로 설정해줘",
                            "기본값 복구" to "모든 스탯을 기본값으로 초기화해줘",
                        )
                        presets.forEach { (label, prompt) ->
                            AssistChip(
                                onClick = {
                                    promptInput = prompt
                                    if (!isStartPage && !isBusy) {
                                        onGenerateAndRun(prompt, true)
                                    }
                                },
                                label = { Text(label, fontSize = 11.sp) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        label = { Text("AI 디버그 요청", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gamedev_prompt_input"),
                    )

                    when (uiState) {
                        is GameDevUiState.Idle -> {
                            Text(
                                text = "요청을 입력하거나 프리셋을 누르면 AI가 현재 페이지의 JS 상태를 분석해 디버그 스크립트를 생성·실행합니다.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        is GameDevUiState.Inspecting -> {
                            Text("현재 페이지의 게임 JS 변수 상태를 스캔 중…", style = MaterialTheme.typography.bodySmall, color = cs.primary)
                        }
                        is GameDevUiState.Generating -> {
                            Text("Gemini AI가 디버그 콘솔 스크립트를 생성 중…", style = MaterialTheme.typography.bodySmall, color = cs.primary)
                        }
                        is GameDevUiState.Ready -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.secondaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${uiState.statusLabel} · 대상: ${uiState.patch.detectedTarget}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(uiState.patch.summary, style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer)
                                    if (uiState.patch.jsCode.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = cs.surface,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = uiState.patch.jsCode.take(420),
                                                fontFamily = MonoFontFamily,
                                                fontSize = 10.sp,
                                                color = cs.onSurface,
                                                modifier = Modifier.padding(8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is GameDevUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.errorContainer.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(16.dp))
                                        Text(uiState.message, style = MaterialTheme.typography.bodySmall, color = cs.onErrorContainer)
                                    }
                                    if ("App Check" in uiState.message || "attestation" in uiState.message.lowercase() || "API 키" in uiState.message) {
                                        TextButton(onClick = onOpenAppCheckSetup) {
                                            Text("Gemini API 키 설정 열기", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Button(
                            onClick = { onGenerateAndRun(promptInput, true) },
                            enabled = !isStartPage && !isBusy && promptInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gamedev_apply_button"),
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI 생성·실행", fontSize = 12.sp, maxLines = 1)
                        }
                        if (lastPatch != null && lastPatch.revertJs.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onRevertPatch(lastPatch.revertJs) },
                                enabled = !isBusy,
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("복구", fontSize = 12.sp, maxLines = 1)
                            }
                        } else if (lastPatch != null && lastPatch.jsCode.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onRunPatch(lastPatch.jsCode) },
                                enabled = !isBusy,
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("재실행", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenGameLab,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("gamedev_lab_button"),
                        ) {
                            Text("실습실", fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppCheckSetupDialog(
    status: AppCheckDiagnosticStatus,
    onCopy: (String) -> Unit,
    onSaveAndRestart: (AppCheckUserMode, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var selectedMode by remember(status.userMode) { mutableStateOf(status.userMode) }
    var tokenInput by remember(status.debugSecret) { mutableStateOf(status.debugSecret) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = { Text("Firebase App Check 인증 설정") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("현재 활성 모드: ${status.activeMode}", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                        Text("패키지: ${status.packageName}", style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily, color = cs.onSurfaceVariant)
                        Text("프로젝트: ${status.projectId} · 키: ${status.siteKeyHint}", style = MaterialTheme.typography.bodySmall, fontFamily = MonoFontFamily, color = cs.onSurfaceVariant)
                        if (!status.lastRealError.isNullOrBlank()) {
                            Text(
                                text = "최근 오류: ${status.lastRealError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.error,
                            )
                        }
                    }
                }

                Text("인증 방식 선택", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppCheckUserMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) },
                        )
                    }
                }

                Text(
                    text = "기기에 APK를 직접 설치(사이드로드)한 경우 reCAPTCHA가 거절될 수 있습니다. " +
                        "'디버그 토큰' 모드를 선택하고 아래 UUID를 복사해 Firebase Console → App Check → DevShield 앱 → Manage debug tokens에 등록하거나, 이미 등록한 토큰을 입력한 뒤 재시작하세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("App Check 디버그 토큰 (UUID)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedButton(
                    onClick = { onCopy(tokenInput.ifBlank { status.debugSecret }) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("토큰 UUID 복사")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndRestart(selectedMode, tokenInput) },
                modifier = Modifier.testTag("appcheck_save_restart_button"),
            ) {
                Text("저장 후 앱 재시작")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiApiKeysDialog(
    snapshot: GeminiKeyStoreSnapshot,
    availableModels: List<GeminiModelOption>,
    isLoadingModels: Boolean,
    isTesting: Boolean,
    testResult: GeminiKeyTestResult?,
    onSave: (List<String>, Boolean, String) -> Unit,
    onTest: (List<String>, Boolean, String) -> Unit,
    onRefreshModels: (List<String>, Boolean, String) -> Unit,
    onClearAll: () -> Unit,
    onOpenAppCheckFallback: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    // Initialize drafts once when dialog opens so background slot rotations don't wipe user typing
    var keyInputs by remember {
        mutableStateOf(
            List(MAX_GEMINI_KEYS) { i -> snapshot.slots.getOrNull(i)?.apiKey.orEmpty() },
        )
    }
    var visibleFlags by remember { mutableStateOf(List(MAX_GEMINI_KEYS) { false }) }
    var useDirectKeys by remember { mutableStateOf(snapshot.useDirectKeys) }
    var selectedModel by remember { mutableStateOf(snapshot.selectedModel.ifBlank { GEMINI_MODEL_AUTO }) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val enteredCount = keyInputs.count { it.isNotBlank() }
    val modelChoices = remember(availableModels, selectedModel) {
        val base = if (availableModels.isNotEmpty()) availableModels else DEFAULT_GEMINI_MODELS
        if (base.any { it.id == selectedModel }) base else base + GeminiModelOption(selectedModel, selectedModel)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = null,
                    tint = cs.primary,
                )
                Text("Gemini API 키 설정 (최대 ${MAX_GEMINI_KEYS}개)")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "자동 순환(Failover) · 등록됨 ${snapshot.configuredCount}/${MAX_GEMINI_KEYS}개",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "한도 초과(429)·오류 발생 시 다음 키로 자동 전환합니다. 입력한 키는 Android Keystore(AES-256)로 기기에만 암호화 저장되며 외부로 전송되지 않습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onPrimaryContainer.copy(alpha = 0.88f),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "직접 API 키 우선 사용",
                                style = MaterialTheme.typography.labelLarge,
                                color = cs.onSurface,
                            )
                            Text(
                                text = if (useDirectKeys) {
                                    "Firebase App Check 오류 없이 직접 호출"
                                } else {
                                    "Firebase AI Logic 기본 경로 사용"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = useDirectKeys,
                            onCheckedChange = { useDirectKeys = it },
                            modifier = Modifier.testTag("gemini_use_direct_switch"),
                        )
                    }
                }

                // Gemini model selector + live refresh from API key
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "사용할 Gemini 모델",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = if (selectedModel == GEMINI_MODEL_AUTO) "자동 선택 (3.8 Flash → 3.5 Flash-Lite → 4 Hydrogen)" else "선택됨: $selectedModel",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = MonoFontFamily,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(
                                onClick = { onRefreshModels(keyInputs, useDirectKeys, selectedModel) },
                                enabled = !isLoadingModels && !isTesting && enteredCount > 0,
                                modifier = Modifier.testTag("gemini_models_refresh_button"),
                            ) {
                                Text(if (isLoadingModels) "조회 중…" else "목록 불러오기", fontSize = 11.sp)
                            }
                        }
                        if (isLoadingModels) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            modelChoices.forEach { option ->
                                FilterChip(
                                    selected = selectedModel == option.id,
                                    onClick = { selectedModel = option.id },
                                    label = {
                                        Text(
                                            text = option.label,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag("gemini_model_chip_${option.id}"),
                                )
                            }
                        }
                    }
                }

                for (i in 0 until MAX_GEMINI_KEYS) {
                    val slotInfo = snapshot.slots.getOrNull(i)
                    val isActive = slotInfo?.isActive == true
                    val isVisible = visibleFlags.getOrNull(i) == true
                    val value = keyInputs.getOrNull(i).orEmpty()
                    val statusText = slotInfo?.statusText.orEmpty().ifBlank { "미입력" }
                    val statusColor = when {
                        statusText.startsWith("정상") -> cs.primary
                        statusText.startsWith("오류") || statusText.contains("실패") || statusText.contains("한도") || statusText.contains("HTTP") -> cs.error
                        else -> cs.onSurfaceVariant
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "키 ${i + 1}" + if (isActive) " · 현재 활성" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) cs.primary else cs.onSurface,
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedTextField(
                            value = value,
                            onValueChange = { updated ->
                                keyInputs = keyInputs.toMutableList().also { it[i] = updated }
                            },
                            placeholder = { Text("AIza... (슬롯 ${i + 1})", fontSize = 12.sp) },
                            singleLine = true,
                            visualTransformation = if (isVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (value.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                keyInputs = keyInputs.toMutableList().also { it[i] = "" }
                                            },
                                            modifier = Modifier.testTag("gemini_key_clear_$i"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "키 ${i + 1} 지우기",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            visibleFlags = visibleFlags.toMutableList().also { it[i] = !isVisible }
                                        },
                                        modifier = Modifier.testTag("gemini_key_toggle_$i"),
                                    ) {
                                        Icon(
                                            imageVector = if (isVisible) {
                                                Icons.Filled.VisibilityOff
                                            } else {
                                                Icons.Filled.Visibility
                                            },
                                            contentDescription = if (isVisible) "키 ${i + 1} 숨기기" else "키 ${i + 1} 보기",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gemini_key_input_$i"),
                        )
                    }
                }

                if (isTesting) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "입력한 API 키 연결 상태를 순서대로 확인하는 중...",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                if (testResult != null) {
                    val ok = testResult.workingSlotIndex != null
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) cs.primaryContainer.copy(alpha = 0.65f) else cs.errorContainer.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = testResult.summaryMessage,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (ok) cs.onPrimaryContainer else cs.onErrorContainer,
                            )
                            testResult.slotDetails.forEach { detail ->
                                Text(
                                    text = "• $detail",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = MonoFontFamily,
                                    color = if (ok) cs.onPrimaryContainer else cs.onErrorContainer,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onTest(keyInputs, useDirectKeys, selectedModel) },
                        enabled = !isTesting && !isLoadingModels && enteredCount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gemini_keys_test_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("연결 테스트")
                    }
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        enabled = !isTesting && !isLoadingModels && (enteredCount > 0 || snapshot.configuredCount > 0),
                        modifier = Modifier.testTag("gemini_keys_clear_all_button"),
                    ) {
                        Text("전체 삭제")
                    }
                }

                TextButton(
                    onClick = onOpenAppCheckFallback,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_keys_open_appcheck_button"),
                ) {
                    Text("Firebase App Check 설정 열기")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(keyInputs, useDirectKeys, selectedModel)
                    onDismiss()
                },
                enabled = !isTesting,
                modifier = Modifier.testTag("gemini_keys_save_button"),
            ) {
                Text("저장")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("gemini_keys_dismiss_button"),
            ) {
                Text("닫기")
            }
        },
    )

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = cs.surface,
            title = { Text("저장된 API 키를 모두 삭제할까요?") },
            text = {
                Text(
                    "기기에 암호화 저장된 ${snapshot.configuredCount}개의 Gemini API 키가 모두 제거됩니다.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        keyInputs = List(MAX_GEMINI_KEYS) { "" }
                        onClearAll()
                    },
                    modifier = Modifier.testTag("gemini_keys_confirm_clear_button"),
                ) {
                    Text("삭제")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("취소") }
            },
        )
    }
}

@Composable
fun AppFeatureCheckDialog(
    nativeLibDir: String,
    keySnapshot: GeminiKeyStoreSnapshot,
    appCheckStatus: AppCheckDiagnosticStatus,
    torStatusLabel: String,
    onOpenGeminiKeys: () -> Unit,
    onCopySummary: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val supportedAbis = remember { Build.SUPPORTED_ABIS.joinToString(", ") }
    val hasTorLib = remember(nativeLibDir) {
        runCatching {
            val file = java.io.File(nativeLibDir, "libtor.so")
            file.exists() && file.length() > 0L
        }.getOrDefault(false)
    }
    val buildLabel = if (BuildConfig.DEBUG) "DEBUG (최적 축소)" else "RELEASE"
    val summaryText = remember(supportedAbis, hasTorLib, keySnapshot, appCheckStatus, torStatusLabel) {
        buildString {
            appendLine("DevShield 빌드·기능 점검")
            appendLine("패키지: ${BuildConfig.APPLICATION_ID}")
            appendLine("버전: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · $buildLabel")
            appendLine("기기 ABI: $supportedAbis")
            appendLine("내장 libtor.so: ${if (hasTorLib) "포함됨" else "확인 필요"} · 상태: $torStatusLabel")
            appendLine("Gemini API 키: ${keySnapshot.configuredCount}/$MAX_GEMINI_KEYS 등록 · 직접 키 우선=${keySnapshot.useDirectKeys} · 모델=${keySnapshot.selectedModel}")
            appendLine("App Check: ${appCheckStatus.activeMode}")
        }.trim()
    }

    val checks = listOf(
        Triple("내장 Tor 엔진 (libtor.so)", hasTorLib, if (hasTorLib) "정상 로드 가능" else "경로 확인 필요"),
        Triple("Gemini ${MAX_GEMINI_KEYS}키 자동 전환", true, "${keySnapshot.configuredCount}/$MAX_GEMINI_KEYS · ${keySnapshot.selectedModel}"),
        Triple("AI 퀴즈 모드 · 화면 제어", true, "탑재됨"),
        Triple("AI 웹사이트 요약", true, "탑재됨"),
        Triple("AI 게임 개발자 모드 (로컬/테스트)", true, "탑재됨"),
        Triple("4단계 광고 차단 · F12 DevTools", true, "탑재됨"),
        Triple("북마크 · 기록 로컬 DB", true, "탑재됨"),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = cs.primary)
                Text("앱 정보 · 기능 점검")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "DevShield ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                        )
                        Text(
                            text = BuildConfig.APPLICATION_ID,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = MonoFontFamily,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = "빌드: $buildLabel · ABI: $supportedAbis",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = MonoFontFamily,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = "App Check: ${appCheckStatus.activeMode} · Tor: $torStatusLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }

                checks.forEach { (label, ok, badge) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ok) cs.primaryContainer.copy(alpha = 0.42f) else cs.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (ok) cs.primary else cs.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ok) cs.primary else cs.error,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onCopySummary(summaryText) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("app_info_copy_button"),
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("결과 복사")
                    }
                    Button(
                        onClick = onOpenGeminiKeys,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("app_info_open_keys_button"),
                    ) {
                        Text("API 키 설정")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("app_info_close_button"),
            ) {
                Text("닫기")
            }
        },
    )
}



