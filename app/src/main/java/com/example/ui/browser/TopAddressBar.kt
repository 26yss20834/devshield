package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import com.example.data.TabState
import com.example.data.TorStatus
import com.example.engine.UrlUtils
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SecretAccent

@Composable
fun TopAddressBar(
    tab: TabState,
    urlInput: String,
    isUrlFocused: Boolean,
    isBookmarked: Boolean,
    isWhitelisted: Boolean,
    adBlockEnabled: Boolean,
    torEnabled: Boolean,
    torStatus: TorStatus,
    quizModeEnabled: Boolean,
    isInspectMode: Boolean,
    onUrlChange: (String) -> Unit,
    onUrlFocusChange: (Boolean) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShieldClick: () -> Unit,
    onTorClick: () -> Unit,
    onToggleQuizMode: () -> Unit,
    onCancelInspect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val cs = MaterialTheme.colorScheme
    val displayText = if (isUrlFocused) {
        urlInput
    } else if (tab.isStartPage) {
        ""
    } else {
        UrlUtils.extractDomain(tab.url).ifBlank { tab.url }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(cs.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Samsung Internet style rounded capsule address bar
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .border(
                        width = if (isUrlFocused) 1.5.dp else 1.dp,
                        color = when {
                            isUrlFocused -> cs.primary
                            tab.isSecret -> SecretAccent.copy(alpha = 0.6f)
                            else -> cs.outlineVariant
                        },
                        shape = RoundedCornerShape(24.dp),
                    ),
                shape = RoundedCornerShape(24.dp),
                color = if (tab.isSecret) SecretAccent.copy(alpha = 0.08f) else cs.surfaceVariant.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Security / search indicator
                    Icon(
                        imageVector = when {
                            tab.isStartPage || isUrlFocused -> Icons.Filled.Search
                            UrlUtils.isSecure(tab.url) -> Icons.Filled.Lock
                            else -> Icons.Outlined.LockOpen
                        },
                        contentDescription = null,
                        tint = when {
                            tab.isStartPage || isUrlFocused -> cs.onSurfaceVariant
                            UrlUtils.isSecure(tab.url) -> cs.secondary
                            else -> cs.tertiary
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))

                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (displayText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.url_bar_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                                .testTag("url_input"),
                        )
                    }

                    if (isUrlFocused && urlInput.isNotEmpty()) {
                        IconButton(
                            onClick = { onUrlChange("") },
                            modifier = Modifier.testTag("clear_url_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_clear_url),
                                tint = cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else if (!tab.isStartPage) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.testTag("bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = if (isBookmarked) cs.tertiary else cs.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }

            // Shield AdBlock badge (48dp touch target)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onShieldClick)
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("shield_button"),
                contentAlignment = Alignment.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val shieldOff = !adBlockEnabled || isWhitelisted
                    Icon(
                        imageVector = if (shieldOff) Icons.Outlined.Shield else Icons.Filled.Shield,
                        contentDescription = stringResource(R.string.cd_shield),
                        tint = if (shieldOff) cs.onSurfaceVariant else cs.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    if (tab.blockedCount > 0 && !shieldOff) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .background(cs.error, CircleShape)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = if (tab.blockedCount > 99) "99+" else tab.blockedCount.toString(),
                                color = cs.onError,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 9.sp,
                            )
                        }
                    }
                }
            }

            // Tor status/settings button (48dp touch target)
            IconButton(
                onClick = onTorClick,
                modifier = Modifier.testTag("tor_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.VpnLock,
                    contentDescription = stringResource(R.string.cd_tor),
                    tint = when {
                        !torEnabled -> cs.onSurfaceVariant
                        torStatus == TorStatus.CONNECTED -> SecretAccent
                        torStatus == TorStatus.PROXY_UNREACHABLE || torStatus == TorStatus.UNSUPPORTED -> cs.tertiary
                        else -> SecretAccent
                    },
                    modifier = Modifier.size(20.dp),
                )
            }

            // AI Quiz Mode toggle button (48dp touch target)
            IconButton(
                onClick = onToggleQuizMode,
                modifier = Modifier.testTag("quiz_mode_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = stringResource(R.string.cd_quiz_mode),
                    tint = if (quizModeEnabled) cs.primary else cs.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Reload / Stop button
            IconButton(
                onClick = onReloadOrStop,
                enabled = !tab.isStartPage,
                modifier = Modifier.testTag("reload_button"),
            ) {
                Icon(
                    imageVector = if (tab.isLoading) Icons.Filled.Close else Icons.Filled.Refresh,
                    contentDescription = stringResource(if (tab.isLoading) R.string.cd_stop else R.string.cd_reload),
                    tint = if (tab.isStartPage) cs.onSurfaceVariant.copy(alpha = 0.4f) else cs.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Element picker active banner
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
                    text = "요소 선택 모드 활성 — 페이지의 요소를 탭하세요",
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
                    Text(
                        text = "취소",
                        color = cs.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (tab.isLoading) {
            LinearProgressIndicator(
                progress = { (tab.progress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = cs.primary,
                trackColor = cs.surfaceVariant,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(cs.outlineVariant),
            )
        }
    }
}
