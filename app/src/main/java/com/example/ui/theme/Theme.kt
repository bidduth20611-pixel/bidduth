package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerExtendedColors(
    val headerGradientStart: Color,
    val headerGradientEnd: Color,
    val creditColor: Color,
    val creditContainer: Color,
    val creditBorder: Color,
    val paymentColor: Color,
    val paymentContainer: Color,
    val paymentBorder: Color,
    val whatsappButton: Color,
    val whatsappOnButton: Color,
    val cardBorder: Color
)

private val LightExtendedColors = LedgerExtendedColors(
    headerGradientStart = EmeraldPrimary,
    headerGradientEnd = EmeraldDeep,
    creditColor = CreditCrimson,
    creditContainer = CreditCrimsonContainer,
    creditBorder = CreditCrimsonBorder,
    paymentColor = PaymentGreen,
    paymentContainer = PaymentGreenContainer,
    paymentBorder = PaymentGreenBorder,
    whatsappButton = WhatsAppTeal,
    whatsappOnButton = PureWhite,
    cardBorder = DividerSubtle
)

private val DarkExtendedColors = LedgerExtendedColors(
    headerGradientStart = EmeraldDeep,
    headerGradientEnd = Color(0xFF003324),
    creditColor = DarkCreditCrimson,
    creditContainer = DarkCreditContainer,
    creditBorder = Color(0xFF752929),
    paymentColor = Color(0xFF66E2A2),
    paymentContainer = Color(0xFF123B26),
    paymentBorder = Color(0xFF1F5D3D),
    whatsappButton = WhatsAppTeal,
    whatsappOnButton = PureWhite,
    cardBorder = Color(0xFF284034)
)

val LocalLedgerColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldDeep,
    secondary = EmeraldMid,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldContainerStrong,
    onSecondaryContainer = EmeraldDeep,
    tertiary = PaymentGreen,
    onTertiary = PureWhite,
    tertiaryContainer = PaymentGreenContainer,
    onTertiaryContainer = EmeraldDeep,
    error = CreditCrimson,
    onError = PureWhite,
    errorContainer = CreditCrimsonContainer,
    onErrorContainer = CreditCrimsonDark,
    background = LedgerPaperBg,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = EmeraldOutline,
    outlineVariant = DividerSubtle
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkPrimary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFF66E2A2),
    onTertiary = DarkOnPrimary,
    error = DarkCreditCrimson,
    onError = Color(0xFF4A0808),
    errorContainer = DarkCreditContainer,
    onErrorContainer = Color(0xFFFFDAD6),
    background = DarkSurface,
    onBackground = DarkInk,
    surface = DarkSurfaceCard,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = Color(0xFF39594A),
    outlineVariant = Color(0xFF253B30)
)

val LedgerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BakirKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalLedgerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = LedgerShapes,
            content = content
        )
    }
}
