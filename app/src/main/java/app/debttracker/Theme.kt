package app.debttracker

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF17694A), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFEBDC), onPrimaryContainer = Color(0xFF0B3A28),
    secondary = Color(0xFF4A6357), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E8DD), onSecondaryContainer = Color(0xFF14382A),
    background = Color(0xFFF3F6F3), onBackground = Color(0xFF17201B),
    surface = Color(0xFFF3F6F3), onSurface = Color(0xFF17201B),
    surfaceVariant = Color(0xFFE2E9E4), onSurfaceVariant = Color(0xFF55625B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE6ECE8),
    outline = Color(0xFF7B8981), outlineVariant = Color(0xFFD6DED9),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD6AD), onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF1F4D3A), onPrimaryContainer = Color(0xFFCFEBDC),
    secondary = Color(0xFFB2CCBE), onSecondary = Color(0xFF1D352A),
    secondaryContainer = Color(0xFF2B4739), onSecondaryContainer = Color(0xFFD5E8DD),
    background = Color(0xFF0F1412), onBackground = Color(0xFFE3E9E5),
    surface = Color(0xFF0F1412), onSurface = Color(0xFFE3E9E5),
    surfaceVariant = Color(0xFF2A332E), onSurfaceVariant = Color(0xFFA3B0A9),
    surfaceContainerLowest = Color(0xFF1A211D), surfaceContainerLow = Color(0xFF1A211D),
    surfaceContainer = Color(0xFF1F2723), surfaceContainerHigh = Color(0xFF242D28), surfaceContainerHighest = Color(0xFF303A34),
    outline = Color(0xFF7F8C85), outlineVariant = Color(0xFF333D38),
    error = Color(0xFFF2B8B5),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

/** Money coming to me, and money I have to pay. */
@Composable
fun incoming() = if (isSystemInDarkTheme()) Color(0xFF7FD6AD) else Color(0xFF17694A)

@Composable
fun outgoing() = if (isSystemInDarkTheme()) Color(0xFFF2A583) else Color(0xFFA8441F)

private val AvatarTints = listOf(
    Color(0xFFD3E4F7) to Color(0xFF1F4468),
    Color(0xFFF6DDCB) to Color(0xFF6B3413),
    Color(0xFFE4DCF5) to Color(0xFF47337A),
    Color(0xFFF5E6B8) to Color(0xFF594509),
    Color(0xFFF6D6E0) to Color(0xFF6E2443),
    Color(0xFFCDEBE8) to Color(0xFF124F4A),
)

/** A circle with the person's initials. The same name always gets the same colour. */
@Composable
fun Avatar(name: String, size: Dp = 44.dp) {
    val (light, dark) = AvatarTints[Math.floorMod(name.lowercase().hashCode(), AvatarTints.size)]
    val night = isSystemInDarkTheme()
    val initials = name.trim().split(Regex("\\s+")).take(2)
        .joinToString("") { String(Character.toChars(it.codePointAt(0))) }.uppercase()
    Box(
        Modifier.size(size).background(if (night) dark else light, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = if (night) light else dark, fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.36f).sp, maxLines = 1)
    }
}
