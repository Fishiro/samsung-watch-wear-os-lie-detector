package dev.wearpolygraph.watch.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

/**
 * Bảng màu AMOLED: nền đen tuyệt đối (điểm ảnh tắt), ô rất tối, một màu nhấn xanh dịu.
 * Màu đỏ chỉ dùng cho hành động dừng/lỗi.
 */
private val Accent = Color(0xFF9CC3F5)
private val OnAccent = Color(0xFF0B1B2E)
private val Tile = Color(0xFF141416)
private val TileHigh = Color(0xFF1E1E21)
private val TextMain = Color(0xFFE8E8EA)
private val TextDim = Color(0xFFA6A6A6)
private val Danger = Color(0xFFF28B82)
private val OnDanger = Color(0xFF3A0B07)

private val AppColors = ColorScheme(
    primary = Accent,
    primaryDim = Accent,
    primaryContainer = Accent,
    onPrimary = OnAccent,
    onPrimaryContainer = OnAccent,
    secondary = TextMain,
    secondaryDim = TextDim,
    secondaryContainer = TileHigh,
    onSecondary = Color.Black,
    onSecondaryContainer = TextMain,
    tertiary = Accent,
    tertiaryDim = Accent,
    tertiaryContainer = TileHigh,
    onTertiary = OnAccent,
    onTertiaryContainer = TextMain,
    surfaceContainerLow = Tile,
    surfaceContainer = Tile,
    surfaceContainerHigh = TileHigh,
    onSurface = TextMain,
    onSurfaceVariant = TextDim,
    outline = TextDim,
    outlineVariant = TileHigh,
    background = Color.Black,
    onBackground = TextMain,
    error = Danger,
    errorDim = Danger,
    errorContainer = Danger,
    onError = OnDanger,
    onErrorContainer = OnDanger,
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, content = content)
}
