package com.example.batterytest

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppColors {
    val Background = Color(0xFF060A12)
    val BarSurface = Color(0xFF0A101B)
    val BarDivider = Color(0xFF172235)
    val CardSurface = Color(0xFF0D1422)
    val CardBorder = Color(0xFF1C283C)
    val ChamberBg = Color(0xFF05080F)
    val ChamberBorder = Color(0xFF111A29)
    val PillSurface = Color(0xFF131C2C)
    val TrackBg = Color(0xFF1E2A3D)

    val AccentCyan = Color(0xFF00B4FF)
    val AccentCyanSoft = Color(0xFF122B43)
    val AccentAmber = Color(0xFFFF9A2E)
    val AccentAmberGlow = Color(0xFFF59E0B)
    val AccentLeft = Color(0xFF29C5F6)
    val AccentRight = Color(0xFFFF8A34)

    val OnlineText = Color(0xFF2EE58B)
    val OnlineBg = Color(0xFF0C2A1E)
    val OnlineBorder = Color(0xFF184D37)

    val OfflineText = Color(0xFFF85149)
    val OfflineBg = Color(0xFF2C1317)
    val OfflineBorder = Color(0xFF4D1E25)

    val TextPrimary = Color(0xFFF0F4FA)
    val TextSecondary = Color(0xFF8393AC)
    val TextMuted = Color(0xFF54647C)
}

private val TelemetryColorScheme = darkColorScheme(
    primary = AppColors.AccentCyan,
    onPrimary = Color(0xFF001829),
    primaryContainer = AppColors.AccentCyanSoft,
    onPrimaryContainer = AppColors.AccentCyan,
    secondary = AppColors.AccentAmber,
    onSecondary = Color(0xFF231100),
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.CardSurface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.PillSurface,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.CardBorder,
    error = AppColors.OfflineText,
    onError = Color(0xFF2A0505)
)

private val TelemetryTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
        color = AppColors.TextPrimary,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = AppColors.TextPrimary,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = AppColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = AppColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = AppColors.TextMuted
    )
)

@Composable
fun BatteryTestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TelemetryColorScheme,
        typography = TelemetryTypography,
        content = content
    )
}

/** Crisp zero-dependency vector icons matching the dark IoT reference aesthetic. */
object AppIcons {
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(19.14f, 12.94f)
                curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
                curveTo(19.2f, 11.67f, 19.18f, 11.36f, 19.13f, 11.06f)
                lineTo(21.16f, 9.48f)
                curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
                lineTo(19.36f, 5.55f)
                curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
                lineTo(16.38f, 6.29f)
                curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
                lineTo(14.4f, 2.81f)
                curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
                horizontalLineTo(10.08f)
                curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
                lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                lineTo(5.24f, 5.33f)
                curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
                lineTo(2.74f, 8.87f)
                curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                lineTo(4.89f, 11.06f)
                curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
                curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
                lineTo(2.84f, 14.52f)
                curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
                lineTo(4.64f, 18.45f)
                curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
                lineTo(7.62f, 17.71f)
                curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
                lineTo(9.6f, 21.19f)
                curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
                horizontalLineTo(13.92f)
                curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
                lineTo(14.75f, 18.65f)
                curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
                lineTo(18.76f, 18.67f)
                curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
                lineTo(21.27f, 15.13f)
                curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
                lineTo(19.14f, 12.94f)
                close()
                moveTo(12f, 15.6f)
                curveTo(10.01f, 15.6f, 8.4f, 13.99f, 8.4f, 12f)
                curveTo(8.4f, 10.01f, 10.01f, 8.4f, 12f, 8.4f)
                curveTo(13.99f, 8.4f, 15.6f, 10.01f, 15.6f, 12f)
                curveTo(15.6f, 13.99f, 13.99f, 15.6f, 12f, 15.6f)
                close()
            }
        }.build()
    }

    val Dashboard: ImageVector by lazy {
        ImageVector.Builder(
            name = "Dashboard",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2.5f)
                curveTo(12f, 2.5f, 5.5f, 9.8f, 5.5f, 14.6f)
                curveTo(5.5f, 18.2f, 8.4f, 21.1f, 12f, 21.1f)
                curveTo(15.6f, 21.1f, 18.5f, 18.2f, 18.5f, 14.6f)
                curveTo(18.5f, 9.8f, 12f, 2.5f, 12f, 2.5f)
                close()
                // Subtle inner bolt/wave cutout feel using a small bright pulse inside handled if needed
            }
        }.build()
    }

    val BatteryBolt: ImageVector by lazy {
        ImageVector.Builder(
            name = "BatteryBolt",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(15.67f, 4f)
                horizontalLineTo(14f)
                verticalLineTo(2f)
                horizontalLineTo(10f)
                verticalLineTo(4f)
                horizontalLineTo(8.33f)
                curveTo(7.6f, 4f, 7f, 4.6f, 7f, 5.33f)
                verticalLineTo(20.67f)
                curveTo(7f, 21.4f, 7.6f, 22f, 8.33f, 22f)
                horizontalLineTo(15.67f)
                curveTo(16.4f, 22f, 17f, 21.4f, 17f, 20.67f)
                verticalLineTo(5.33f)
                curveTo(17f, 4.6f, 16.4f, 4f, 15.67f, 4f)
                close()
                moveTo(11f, 20f)
                verticalLineTo(14.5f)
                horizontalLineTo(9f)
                lineTo(13f, 7f)
                verticalLineTo(12.5f)
                horizontalLineTo(15f)
                lineTo(11f, 20f)
                close()
            }
        }.build()
    }

    val Waveform: ImageVector by lazy {
        ImageVector.Builder(
            name = "Waveform",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 12f)
                horizontalLineTo(5.5f)
                lineTo(8f, 6f)
                lineTo(11.5f, 18f)
                lineTo(14.5f, 8.5f)
                lineTo(17f, 14f)
                lineTo(18.5f, 12f)
                horizontalLineTo(22f)
            }
        }.build()
    }

    val WifiOn: ImageVector by lazy {
        ImageVector.Builder(
            name = "WifiOn",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(2f, 9f)
                curveTo(7.5f, 4f, 16.5f, 4f, 22f, 9f)
                moveTo(5.5f, 12.8f)
                curveTo(9.1f, 9.5f, 14.9f, 9.5f, 18.5f, 12.8f)
                moveTo(9f, 16.3f)
                curveTo(10.7f, 14.8f, 13.3f, 14.8f, 15f, 16.3f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 18.2f)
                arcTo(1.4f, 1.4f, 0f, true, true, 11.99f, 18.2f)
                close()
            }
        }.build()
    }

    val WifiOff: ImageVector by lazy {
        ImageVector.Builder(
            name = "WifiOff",
            defaultWidth = 18.dp,
            defaultHeight = 18.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(2.5f, 8.8f)
                curveTo(4.2f, 7.2f, 6.2f, 6.1f, 8.3f, 5.5f)
                moveTo(12.2f, 5f)
                curveTo(15.7f, 5.1f, 19.2f, 6.5f, 21.6f, 8.8f)
                moveTo(6f, 12.6f)
                curveTo(7.1f, 11.6f, 8.4f, 10.9f, 9.8f, 10.6f)
                moveTo(14.5f, 10.7f)
                curveTo(15.8f, 11f, 17f, 11.7f, 18f, 12.6f)
                moveTo(9.3f, 16.1f)
                curveTo(10.8f, 14.8f, 13.2f, 14.8f, 14.7f, 16.1f)
                moveTo(3f, 3f)
                lineTo(21f, 21f)
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder(
            name = "Share",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                verticalLineTo(15f)
                moveTo(7.5f, 7.5f)
                lineTo(12f, 3f)
                lineTo(16.5f, 7.5f)
                moveTo(5f, 14f)
                verticalLineTo(19f)
                curveTo(5f, 19.8f, 5.7f, 20.5f, 6.5f, 20.5f)
                horizontalLineTo(17.5f)
                curveTo(18.3f, 20.5f, 19f, 19.8f, 19f, 19f)
                verticalLineTo(14f)
            }
        }.build()
    }

    val Headphones: ImageVector by lazy {
        ImageVector.Builder(
            name = "Headphones",
            defaultWidth = 20.dp,
            defaultHeight = 20.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 14f)
                verticalLineTo(12f)
                curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
                verticalLineTo(14f)
                moveTo(4f, 14f)
                horizontalLineTo(6.5f)
                curveTo(7.3f, 14f, 8f, 14.7f, 8f, 15.5f)
                verticalLineTo(18.5f)
                curveTo(8f, 19.3f, 7.3f, 20f, 6.5f, 20f)
                horizontalLineTo(5.5f)
                curveTo(4.7f, 20f, 4f, 19.3f, 4f, 18.5f)
                verticalLineTo(14f)
                close()
                moveTo(20f, 14f)
                horizontalLineTo(17.5f)
                curveTo(16.7f, 14f, 16f, 14.7f, 16f, 15.5f)
                verticalLineTo(18.5f)
                curveTo(16f, 19.3f, 16.7f, 20f, 17.5f, 20f)
                horizontalLineTo(18.5f)
                curveTo(19.3f, 20f, 20f, 19.3f, 20f, 18.5f)
                verticalLineTo(14f)
                close()
            }
        }.build()
    }
}
