package com.kkabi.korealivetv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 앱 공통 색. 채널 목록·상태 표시가 같은 색을 쓰도록 한곳에 둔다. */
object KoreaLiveTvColors {
    val Background = Color(0xFF0E1620)
    val Surface = Color(0xFF1B232D)
    val Accent = Color(0xFF4FC3F7)
    val TextPrimary = Color(0xFFF2F5F8)
    val TextSecondary = Color(0xFF9AA7B4)
    val StatusOk = Color(0xFF6FCF97)
    val StatusCheck = Color(0xFFE0A458)
    val StatusLocked = Color(0xFFF2994A)
}

private val DarkColors = darkColorScheme(
    primary = KoreaLiveTvColors.Accent,
    onPrimary = Color(0xFF06121A),
    background = KoreaLiveTvColors.Background,
    onBackground = KoreaLiveTvColors.TextPrimary,
    surface = KoreaLiveTvColors.Surface,
    onSurface = KoreaLiveTvColors.TextPrimary,
    surfaceVariant = KoreaLiveTvColors.Surface,
    onSurfaceVariant = KoreaLiveTvColors.TextSecondary,
)

@Composable
fun KoreaLiveTvTheme(content: @Composable () -> Unit) {
    // 재생 화면과 톤을 맞추기 위해 목록도 어두운 테마로 고정한다.
    MaterialTheme(colorScheme = DarkColors, content = content)
}
