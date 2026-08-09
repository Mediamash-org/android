package app.mediamash.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val MmRed = Color(0xFFE50914)
val MmBlack = Color(0xFF0B0B0B)
val MmSurface = Color(0xFF141414)
val MmMuted = Color(0xFFB3B3B3)

private val scheme = darkColorScheme(
    primary = MmRed,
    onPrimary = Color.White,
    background = MmBlack,
    onBackground = Color.White,
    surface = MmSurface,
    onSurface = Color.White,
    secondary = MmMuted,
    onSecondary = Color.White,
)

@Composable
fun MediaMashTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography.copy(
            displayLarge = TextStyle(fontWeight = FontWeight.Black, fontSize = 48.sp, color = Color.White),
            headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp, color = Color.White),
            titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White),
            bodyLarge = TextStyle(fontSize = 16.sp, color = Color.White),
            bodyMedium = TextStyle(fontSize = 14.sp, color = MmMuted),
        ),
        content = content,
    )
}
