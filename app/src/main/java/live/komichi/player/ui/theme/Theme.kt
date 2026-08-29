package live.komichi.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * komichi.live 全站都是强制深色, 因此我们固定 darkColorScheme,
 * 把网站 CSS 的品牌色平移过来.
 */
private val KomichiDarkScheme = darkColorScheme(
    primary = KomichiRed,
    onPrimary = TextPrimary,
    primaryContainer = KomichiRedBright,
    secondary = KomichiBlue,
    onSecondary = TextPrimary,
    secondaryContainer = KomichiBlueBright,
    tertiary = KomichiYellow,
    background = Asphalt,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = CardDark,
    onSurfaceVariant = TextSecondary,
    outline = NavyDark,
    error = KomichiRedBright
)

@Composable
fun KomichiPlayerTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KomichiDarkScheme,
        typography = Typography,
        content = content
    )
}
