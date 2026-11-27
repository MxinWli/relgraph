package com.diy.relgraph.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 全应用唯一的颜色定义处（开发说明 9.1）。
 * 其他文件禁止出现十六进制颜色；图谱配色见 domain/ColorPalette.kt（R7/R8 需要纯函数）。
 */
@Immutable
data class RelColors(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val line: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val warning: Color,
    val danger: Color,
    /** 抽屉遮罩：黑色 40%。 */
    val scrim: Color,
    /** 底部人物卡允许的极淡阴影。 */
    val cardShadow: Color,
    /** 节点首字在亮色环上的颜色（不随主题变化）。 */
    val onRingDark: Color,
    /** 节点首字在暗色环上的颜色（不随主题变化）。 */
    val onRingLight: Color,
    val isDark: Boolean,
)

val LightRelColors = RelColors(
    background = Color(0xFFF5F3EE),
    surface = Color(0xFFFBFAF7),
    surfaceAlt = Color(0xFFECE9E1),
    line = Color(0xFFDDD9CE),
    textPrimary = Color(0xFF2B2A27),
    textSecondary = Color(0xFF6F6B61),
    textTertiary = Color(0xFF9A958A),
    accent = Color(0xFFAC5D3E),
    onAccent = Color(0xFFFFFFFF),
    warning = Color(0xFFC98A2B),
    danger = Color(0xFFB5483A),
    scrim = Color(0x66000000),
    cardShadow = Color(0x1F000000),
    onRingDark = Color(0xFF2B2A27),
    onRingLight = Color(0xFFFFFFFF),
    isDark = false,
)

val DarkRelColors = RelColors(
    background = Color(0xFF1F1E1B),
    surface = Color(0xFF2A2926),
    surfaceAlt = Color(0xFF353430),
    line = Color(0xFF3F3D38),
    textPrimary = Color(0xFFECE9E1),
    textSecondary = Color(0xFFA8A397),
    textTertiary = Color(0xFF7C786E),
    accent = Color(0xFFD98B6A),
    onAccent = Color(0xFF1F1E1B),
    warning = Color(0xFFE0A64A),
    danger = Color(0xFFE07A6A),
    scrim = Color(0x66000000),
    cardShadow = Color(0x33FFFFFF),
    onRingDark = Color(0xFF2B2A27),
    onRingLight = Color(0xFFFFFFFF),
    isDark = true,
)

val LocalRelColors = staticCompositionLocalOf { LightRelColors }

object RelTheme {
    val colors: RelColors
        @Composable get() = LocalRelColors.current

    val typography: Typography
        @Composable get() = MaterialTheme.typography

    val shapes: Shapes
        @Composable get() = MaterialTheme.shapes
}

/** 字体与字号（9.3）：标题与人物名用衬线，正文默认字体，只用 Regular / Medium。 */
private val RelTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 30.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 25.5.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 25.5.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.5.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.5.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.5.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 19.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
)

/** 形状（9.4）：卡片 12dp、输入框 10dp、按钮 12dp、标签全圆角。 */
private val RelShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun RelGraphTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkRelColors else LightRelColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.line,
            error = colors.danger,
            scrim = colors.scrim,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceAlt,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.line,
            error = colors.danger,
            scrim = colors.scrim,
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalRelColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = RelTypography,
            shapes = RelShapes,
            content = content,
        )
    }
}
