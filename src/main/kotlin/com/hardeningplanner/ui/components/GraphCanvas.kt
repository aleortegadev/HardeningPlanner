package com.hardeningplanner.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.TopologicalOrderResult
import com.hardeningplanner.graph.DependencyGraph
import com.hardeningplanner.ui.theme.AppColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Visualización limpia y de alto contraste del Grafo Dirigido Acíclico (DAG).
 * Nodos sólidos por niveles topológicos (izquierda -> derecha) unidos mediante curvas Bézier suaves.
 */
@Composable
fun DependencyGraphCanvas(
    actions: List<HardeningAction>,
    graph: DependencyGraph?,
    topoResult: TopologicalOrderResult?,
    selectedIds: Set<String> = emptySet(),
    bestIds: Set<String> = emptySet(),
    activeActionId: String? = null,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(AppColors.Success, "Incluida")
            LegendDot(AppColors.Primary, "Evaluando")
            LegendDot(AppColors.Warning, "Mejor plan")
            LegendDot(AppColors.Danger, "Ciclo")
            LegendDot(AppColors.TextTertiary, "Pendiente")
        }

        if (actions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No hay acciones en el escenario.", color = AppColors.TextSecondary)
            }
            return
        }

        val cycleSet = topoResult?.cycleNodes?.toSet().orEmpty()
        val levelMap: Map<String, Int> = if (graph != null && topoResult != null && !topoResult.hasCycle) {
            graph.computeLevels(topoResult.orderedIds)
        } else {
            val base = if (graph != null && topoResult != null) {
                graph.computeLevels(topoResult.orderedIds).toMutableMap()
            } else {
                mutableMapOf()
            }
            val nextLevel = (base.values.maxOrNull() ?: -1) + 1
            for (action in actions) {
                base.putIfAbsent(action.id, nextLevel)
            }
            base
        }

        val columns: Map<Int, List<HardeningAction>> = actions.groupBy { levelMap[it.id] ?: 0 }
        val maxCol = (columns.keys.maxOrNull() ?: 0) + 1
        val maxRows = columns.values.maxOfOrNull { it.size } ?: 1

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF11141C))
        ) {
            val paddingX = 24f
            val paddingY = 18f
            val usableW = (size.width - paddingX * 2).coerceAtLeast(100f)
            val usableH = (size.height - paddingY * 2).coerceAtLeast(100f)

            val colSpacing = usableW / maxCol.coerceAtLeast(1)
            val nodeW = (colSpacing * 0.68f).coerceIn(72f, 130f)
            val rowSpacing = usableH / maxRows.coerceAtLeast(1)
            val nodeH = (rowSpacing * 0.66f).coerceIn(36f, 54f)

            val centers = mutableMapOf<String, Offset>()
            for ((colIdx, colActions) in columns.toSortedMap()) {
                val x = paddingX + colIdx * colSpacing + colSpacing / 2f
                val stepY = usableH / colActions.size.coerceAtLeast(1)
                colActions.forEachIndexed { rowIdx, action ->
                    val y = paddingY + rowIdx * stepY + stepY / 2f
                    centers[action.id] = Offset(x, y)
                }
            }

            // 1. Curvas Bézier suaves entre dependencias
            for (action in actions) {
                val targetCenter = centers[action.id] ?: continue
                for (depId in action.dependencies) {
                    val sourceCenter = centers[depId] ?: continue
                    val start = Offset(sourceCenter.x + nodeW / 2f, sourceCenter.y)
                    val end = Offset(targetCenter.x - nodeW / 2f, targetCenter.y)

                    val isCycleEdge = action.id in cycleSet && depId in cycleSet
                    val isSelectedEdge = action.id in selectedIds && depId in selectedIds
                    val lineColor = when {
                        isCycleEdge -> AppColors.Danger
                        isSelectedEdge -> AppColors.Success
                        else -> Color(0xFF3A4256)
                    }
                    val strokeW = if (isSelectedEdge || isCycleEdge) 2.2f else 1.4f

                    val dx = ((end.x - start.x) * 0.45f).coerceAtLeast(20f)
                    val c1 = Offset(start.x + dx, start.y)
                    val c2 = Offset(end.x - dx, end.y)

                    val curve = Path().apply {
                        moveTo(start.x, start.y)
                        cubicTo(c1.x, c1.y, c2.x, c2.y, end.x - 4f, end.y)
                    }
                    drawPath(
                        path = curve,
                        color = lineColor,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )

                    val angle = atan2((end.y - c2.y).toDouble(), (end.x - c2.x).toDouble())
                    val arrowLen = 8f
                    val arrowAngle = Math.toRadians(28.0)
                    val p1 = Offset(
                        (end.x - arrowLen * cos(angle - arrowAngle)).toFloat(),
                        (end.y - arrowLen * sin(angle - arrowAngle)).toFloat()
                    )
                    val p2 = Offset(
                        (end.x - arrowLen * cos(angle + arrowAngle)).toFloat(),
                        (end.y - arrowLen * sin(angle + arrowAngle)).toFloat()
                    )
                    val arrowPath = Path().apply {
                        moveTo(end.x, end.y)
                        lineTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        close()
                    }
                    drawPath(arrowPath, color = lineColor)
                }
            }

            // 2. Nodos sólidos nítidos con excelente contraste
            for (action in actions) {
                val center = centers[action.id] ?: continue
                val topLeft = Offset(center.x - nodeW / 2f, center.y - nodeH / 2f)

                val fillColor = when {
                    action.id in cycleSet -> Color(0xFF3B181E)
                    action.id == activeActionId -> Color(0xFF1A2E4D)
                    action.id in selectedIds -> Color(0xFF163224)
                    else -> Color(0xFF1E2330)
                }
                val borderColor = when {
                    action.id in cycleSet -> AppColors.Danger
                    action.id == activeActionId -> AppColors.Primary
                    action.id in bestIds && action.id !in selectedIds -> AppColors.Warning
                    action.id in selectedIds -> AppColors.Success
                    else -> Color(0xFF343C50)
                }

                drawRoundRect(
                    color = fillColor,
                    topLeft = topLeft,
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    color = borderColor,
                    topLeft = topLeft,
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(10f, 10f),
                    style = Stroke(width = if (action.id == activeActionId || action.id in bestIds) 2.2f else 1.3f)
                )

                val titleLayout = textMeasurer.measure(
                    text = action.id,
                    style = TextStyle(
                        color = AppColors.TextPrimary,
                        fontSize = if (nodeH < 42f) 11.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                val subLayout = textMeasurer.measure(
                    text = "${action.riskReduction}r · ${action.durationMinutes}m",
                    style = TextStyle(
                        color = AppColors.TextSecondary,
                        fontSize = if (nodeH < 42f) 9.sp else 10.sp
                    )
                )

                drawText(
                    textLayoutResult = titleLayout,
                    topLeft = Offset(
                        center.x - titleLayout.size.width / 2f,
                        center.y - titleLayout.size.height + 1f
                    )
                )
                drawText(
                    textLayoutResult = subLayout,
                    topLeft = Offset(
                        center.x - subLayout.size.width / 2f,
                        center.y + 2f
                    )
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = AppColors.TextSecondary, fontSize = 11.sp)
    }
}
