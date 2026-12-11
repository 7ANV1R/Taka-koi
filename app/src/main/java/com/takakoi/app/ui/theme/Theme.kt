package com.takakoi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.takakoi.app.core.Bank

// Fixed deep-green brand (money), not wallpaper colours: the owner chose a fixed identity.
private val Light = lightColorScheme(
    primary = Color(0xFF0F6B47), onPrimary = Color.White,
    primaryContainer = Color(0xFFA6F2C6), onPrimaryContainer = Color(0xFF002112),
    secondary = Color(0xFF4E6355), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8D6), onSecondaryContainer = Color(0xFF0B1F14),
    tertiary = Color(0xFF4F5BA8), onTertiary = Color.White, tertiaryContainer = Color(0xFFDDE1FF), onTertiaryContainer = Color(0xFF07164F),
    background = Color(0xFFF6FBF5), onBackground = Color(0xFF171D19),
    surface = Color(0xFFF6FBF5), onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DC), onSurfaceVariant = Color(0xFF404943),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F5EF),
    surfaceContainer = Color(0xFFEAEFE9), surfaceContainerHigh = Color(0xFFE5EAE3), surfaceContainerHighest = Color(0xFFDFE4DE),
    outline = Color(0xFF707972), outlineVariant = Color(0xFFC0C9C1),
    error = Color(0xFFBA1A1A), errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8BD5AB), onPrimary = Color(0xFF003822),
    primaryContainer = Color(0xFF005234), onPrimaryContainer = Color(0xFFA6F2C6),
    secondary = Color(0xFFB4CCBA), onSecondary = Color(0xFF203528),
    secondaryContainer = Color(0xFF364B3E), onSecondaryContainer = Color(0xFFD0E8D6),
    tertiary = Color(0xFFB9C3FF), onTertiary = Color(0xFF1F2B77), tertiaryContainer = Color(0xFF36428E), onTertiaryContainer = Color(0xFFDDE1FF),
    background = Color(0xFF0F1511), onBackground = Color(0xFFDFE4DE),
    surface = Color(0xFF0F1511), onSurface = Color(0xFFDFE4DE),
    surfaceVariant = Color(0xFF404943), onSurfaceVariant = Color(0xFFC0C9C1),
    surfaceContainerLowest = Color(0xFF0A0F0C), surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D), surfaceContainerHigh = Color(0xFF252B27), surfaceContainerHighest = Color(0xFF303632),
    outline = Color(0xFF8A938B), outlineVariant = Color(0xFF404943),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

@Immutable
data class MoneyColors(val income: Color, val expense: Color, val transfer: Color)

private val LightMoney = MoneyColors(income = Color(0xFF0F7A4C), expense = Color(0xFFB3261E), transfer = Color(0xFF4F5BA8))
private val DarkMoney = MoneyColors(income = Color(0xFF8BD5AB), expense = Color(0xFFFFB4AB), transfer = Color(0xFFB9C3FF))
private val LocalMoney = staticCompositionLocalOf { LightMoney }

object AppTheme {
    val money: MoneyColors @Composable @ReadOnlyComposable get() = LocalMoney.current
}

fun Bank.accent(): Color = when (this) {
    Bank.CITY -> Color(0xFFC8102E)
    Bank.STANCHART -> Color(0xFF0072AA)
    Bank.EBL -> Color(0xFFE8A317)
    Bank.IBBL -> Color(0xFF00843D)
    Bank.BKASH -> Color(0xFFE2136E)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TakaKoiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalMoney provides if (dark) DarkMoney else LightMoney) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) Dark else Light,
            motionScheme = MotionScheme.expressive(),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp),
            ),
            typography = MaterialTheme.typography,
            content = content,
        )
    }
}
