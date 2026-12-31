package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Chrome Desktop (PC) Refresh inspired browser shell palette
val OneUiBlueLight = Color(0xFF0B57D0)
val OneUiBlueDark = Color(0xFFA8C7FA)
val OneUiBlueContainerLight = Color(0xFFD3E3FD)
val OneUiBlueContainerDark = Color(0xFF0842A0)

val BrowserBgLight = Color(0xFFFFFFFF)
val BrowserSurfaceLight = Color(0xFFFFFFFF)
val BrowserSurfaceHighLight = Color(0xFFEDF2FA)
val BrowserOutlineLight = Color(0xFFDADCE0)
val BrowserTextLight = Color(0xFF1F1F1F)
val BrowserSubtextLight = Color(0xFF5F6368)

val BrowserBgDark = Color(0xFF202124)
val BrowserSurfaceDark = Color(0xFF292A2D)
val BrowserSurfaceHighDark = Color(0xFF1F1F1F)
val BrowserOutlineDark = Color(0xFF3C4043)
val BrowserTextDark = Color(0xFFE8EAED)
val BrowserSubtextDark = Color(0xFF9AA0A6)

// Chrome Tab Frame colors
val ChromeTabStripLight = Color(0xFFD3E3FD)
val ChromeTabStripDark = Color(0xFF1F1F1F)
val ChromeOmniboxLight = Color(0xFFF1F3F4)
val ChromeOmniboxDark = Color(0xFF202124)

// Secret / Incognito accent
val SecretAccent = Color(0xFF8B5CF6)

// Semantic status accents
val ShieldSafeLight = Color(0xFF15803D)
val ShieldSafeDark = Color(0xFF4ADE80)
val ShieldWarnLight = Color(0xFFB45309)
val ShieldWarnDark = Color(0xFFFBBF24)
val ShieldBlockLight = Color(0xFFDC2626)
val ShieldBlockDark = Color(0xFFF87171)

// Chrome Desktop (PC) DevTools faithful palette
@Immutable
data class DevToolsColors(
    val isDark: Boolean,
    val background: Color,
    val toolbar: Color,
    val subToolbar: Color,
    val border: Color,
    val activeTab: Color,
    val activeRow: Color,
    val hoverRow: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    // DOM / Code syntax colors
    val domTag: Color,
    val domAttrName: Color,
    val domAttrValue: Color,
    val domComment: Color,
    val domPunctuation: Color,
    // Console status rows
    val errorBg: Color,
    val errorText: Color,
    val errorBorder: Color,
    val warnBg: Color,
    val warnText: Color,
    val warnBorder: Color,
    val infoAccent: Color,
    val successAccent: Color,
    // Network waterfall & badges
    val waterfallFetch: Color,
    val waterfallScript: Color,
    val waterfallStyle: Color,
    val waterfallImg: Color,
    val waterfallBlocked: Color,
    // Chrome Box Model exact visual colors
    val boxMargin: Color,
    val boxBorder: Color,
    val boxPadding: Color,
    val boxContent: Color,
    val boxLabel: Color,
)

val LightDevToolsColors = DevToolsColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    toolbar = Color(0xFFF1F3F4),
    subToolbar = Color(0xFFF8F9FA),
    border = Color(0xFFDADCE0),
    activeTab = Color(0xFF1A73E8),
    activeRow = Color(0xFFCFE8FC),
    hoverRow = Color(0xFFF1F3F4),
    textPrimary = Color(0xFF202124),
    textSecondary = Color(0xFF5F6368),
    textMuted = Color(0xFF80868B),
    domTag = Color(0xFF881280),
    domAttrName = Color(0xFF994500),
    domAttrValue = Color(0xFF1A1AA6),
    domComment = Color(0xFF236E25),
    domPunctuation = Color(0xFF5F6368),
    errorBg = Color(0xFFFFF0F0),
    errorText = Color(0xFFC80000),
    errorBorder = Color(0xFFFFD6D6),
    warnBg = Color(0xFFFFFBE5),
    warnText = Color(0xFF8A6500),
    warnBorder = Color(0xFFFFF1B0),
    infoAccent = Color(0xFF1A73E8),
    successAccent = Color(0xFF188038),
    waterfallFetch = Color(0xFF1A73E8),
    waterfallScript = Color(0xFFE37400),
    waterfallStyle = Color(0xFF188038),
    waterfallImg = Color(0xFF9334E6),
    waterfallBlocked = Color(0xFFD93025),
    boxMargin = Color(0xFFF9CC9D),
    boxBorder = Color(0xFFFDDD9B),
    boxPadding = Color(0xFFC3DFB6),
    boxContent = Color(0xFFA0C6E8),
    boxLabel = Color(0xFF202124),
)

val DarkDevToolsColors = DevToolsColors(
    isDark = true,
    background = Color(0xFF202124),
    toolbar = Color(0xFF292A2D),
    subToolbar = Color(0xFF242628),
    border = Color(0xFF3C4043),
    activeTab = Color(0xFF8AB4F8),
    activeRow = Color(0xFF1F385B),
    hoverRow = Color(0xFF2D2F33),
    textPrimary = Color(0xFFE8EAED),
    textSecondary = Color(0xFF9AA0A6),
    textMuted = Color(0xFF70757A),
    domTag = Color(0xFF5DB0D7),
    domAttrName = Color(0xFF9BBBDC),
    domAttrValue = Color(0xFFF29766),
    domComment = Color(0xFF78A36D),
    domPunctuation = Color(0xFF9AA0A6),
    errorBg = Color(0xFF290000),
    errorText = Color(0xFFFF8080),
    errorBorder = Color(0xFF5C0000),
    warnBg = Color(0xFF332B00),
    warnText = Color(0xFFFFD666),
    warnBorder = Color(0xFF594900),
    infoAccent = Color(0xFF8AB4F8),
    successAccent = Color(0xFF81C995),
    waterfallFetch = Color(0xFF8AB4F8),
    waterfallScript = Color(0xFFFDD663),
    waterfallStyle = Color(0xFF81C995),
    waterfallImg = Color(0xFFC58AF9),
    waterfallBlocked = Color(0xFFF28B82),
    boxMargin = Color(0xFF9E6E3B),
    boxBorder = Color(0xFFA68D45),
    boxPadding = Color(0xFF587C4B),
    boxContent = Color(0xFF426E96),
    boxLabel = Color(0xFFF1F3F4),
)

val LocalDevToolsColors = staticCompositionLocalOf { LightDevToolsColors }
