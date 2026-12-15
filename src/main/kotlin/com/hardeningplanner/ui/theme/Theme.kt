package com.hardeningplanner.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Paleta Pro Desktop (estilo Linear / Raycast / Xcode):
 * Superficies sólidas limpias, separación clara entre niveles y contraste alto para lectura cómoda.
 */
object AppColors {
    val Background = Color(0xFF0E1015)          // Fondo principal
    val Sidebar = Color(0xFF14171F)             // Barra lateral sólida
    val Surface = Color(0xFF1A1E28)             // Tarjetas principales
    val SurfaceElevated = Color(0xFF222736)     // Controles y cajas interiores
    val SurfaceVariant = Color(0xFF2A3042)      // Pistas de progreso y hover
    val Border = Color(0xFF2B3142)              // Borde nítido y discreto

    val Primary = Color(0xFF3B82F6)             // Azul limpio (Exacto / acción principal)
    val Secondary = Color(0xFFA855F7)           // Violeta (Heurística)
    val Success = Color(0xFF22C55E)             // Verde (incluido / óptimo)
    val Warning = Color(0xFFF59E0B)             // Ámbar (poda / aviso)
    val Danger = Color(0xFFEF4444)              // Rojo (crítico / ciclo)

    val TextPrimary = Color(0xFFF3F4F6)         // Blanco suave de alto contraste
    val TextSecondary = Color(0xFF9CA3AF)       // Gris medio legible
    val TextTertiary = Color(0xFF6B7280)        // Etiquetas de sección
}

private val ProDarkColors = darkColorScheme(
    primary = AppColors.Primary,
    onPrimary = Color.White,
    secondary = AppColors.Secondary,
    onSecondary = Color.White,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceVariant,
    onSurfaceVariant = AppColors.TextSecondary,
    error = AppColors.Danger,
    onError = Color.White,
    outline = AppColors.Border
)

private val ProTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp,
        color = AppColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        color = AppColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        color = AppColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        color = AppColors.TextSecondary
    )
)

@Composable
fun HardeningPlannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProDarkColors,
        typography = ProTypography,
        content = content
    )
}

/**
 * Control segmentado limpio y sólido de alto contraste.
 */
@Composable
fun <T> SegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(8.dp))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) AppColors.SurfaceVariant else Color.Transparent)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(item),
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) AppColors.TextPrimary else AppColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Badge compacto de alto contraste.
 */
@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
