package com.hardeningplanner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardeningplanner.domain.ComparisonReport
import com.hardeningplanner.domain.PlanResult
import com.hardeningplanner.ui.state.PlannerState
import com.hardeningplanner.ui.theme.AppColors
import com.hardeningplanner.ui.theme.StatusBadge

@Composable
fun ComparisonScreen(state: PlannerState) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Comparativa RA2 vs. RA3", fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                Text(
                    "${state.scenario.name} · ${state.scenario.actions.size} acciones · Ventana de ${state.scenario.maxWindowMinutes} min",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    enabled = state.validationError == null && !state.isRunningComparison,
                    onClick = { state.runComparison() },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = Color.White)
                ) {
                    if (state.isRunningComparison) {
                        CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Ejecutar Comparativa", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                OutlinedButton(
                    enabled = !state.isRunningBenchmark,
                    onClick = { state.runBenchmark() },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AppColors.Border)
                ) {
                    if (state.isRunningBenchmark) {
                        CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Speed, null, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Benchmark 4 Escenarios", fontSize = 13.sp)
                }
            }
        }

        val report = state.comparisonReport
        if (report == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                    .padding(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Pulsa \"Ejecutar Comparativa\" para comparar Backtracking con Poda (RA2) frente a Heurística Voraz + Búsqueda Local (RA3).",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                KpiCard(
                    title = "CALIDAD VS. ÓPTIMO",
                    value = "${"%.1f".format(report.heuristicQualityPercent)}%",
                    subtitle = "${report.heuristicResult.totalRiskReduced} de ${report.exactResult.totalRiskReduced} pts de riesgo",
                    accent = if (report.heuristicQualityPercent >= 95.0) AppColors.Success else AppColors.Warning,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "ACELERACIÓN",
                    value = "${"%.1f".format(report.speedupFactor)}×",
                    subtitle = "${"%.2f".format(report.exactResult.executionTimeMs)} ms vs ${"%.2f".format(report.heuristicResult.executionTimeMs)} ms",
                    accent = AppColors.Primary,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = "MEJORA BÚSQUEDA LOCAL",
                    value = "+${report.heuristicResult.totalRiskReduced - (report.heuristicResult.greedyOnlyRisk ?: report.heuristicResult.totalRiskReduced)} pts",
                    subtitle = "Voraz: ${report.heuristicResult.greedyOnlyRisk ?: "-"} → Local: ${report.heuristicResult.totalRiskReduced} (${report.heuristicResult.localSearchImprovements} cambios)",
                    accent = AppColors.Secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ResultDetailCard(
                    title = "Algoritmo Exacto (RA2)",
                    result = report.exactResult,
                    totalScenarioRisk = report.totalScenarioRisk,
                    accent = AppColors.Primary,
                    modifier = Modifier.weight(1f)
                )
                ResultDetailCard(
                    title = "Algoritmo Heurístico (RA3)",
                    result = report.heuristicResult,
                    totalScenarioRisk = report.totalScenarioRisk,
                    accent = AppColors.Secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (state.benchmarkReports.isNotEmpty()) {
            BenchmarkTable(reports = state.benchmarkReports)
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = AppColors.TextTertiary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
        Text(value, color = accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = AppColors.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun ResultDetailCard(
    title: String,
    result: PlanResult,
    totalScenarioRisk: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val riskFraction = if (totalScenarioRisk > 0) {
        (result.totalRiskReduced.toFloat() / totalScenarioRisk.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(result.algorithmName, color = AppColors.TextSecondary, fontSize = 12.sp)
            }
            val (badgeText, badgeColor) = when {
                result.timedOut -> "TIMEOUT" to AppColors.Danger
                result.isProvenOptimal -> "ÓPTIMO" to AppColors.Success
                else -> "APROXIMADO" to AppColors.Secondary
            }
            StatusBadge(text = badgeText, color = badgeColor)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Riesgo eliminado", fontSize = 12.sp, color = AppColors.TextSecondary)
                Text(
                    "${result.totalRiskReduced} / $totalScenarioRisk pts (${"%.1f".format(riskFraction * 100)}%)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(AppColors.SurfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(riskFraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(AppColors.SurfaceElevated)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricLine("Ventana utilizada", "${result.totalTimeUsed} / ${result.maxWindowMinutes} min")
            MetricLine("Tiempo de ejecución", "${"%.3f".format(result.executionTimeMs)} ms")
            MetricLine("Nodos / evaluaciones", "${result.nodesExplored}")
            if (result.branchesPruned > 0) MetricLine("Ramas podadas", "${result.branchesPruned}")
            if (result.greedyOnlyRisk != null) {
                MetricLine("Voraz → Búsqueda Local", "${result.greedyOnlyRisk} → ${result.totalRiskReduced} pts")
            }
        }

        HorizontalDivider(color = AppColors.Border)

        Text("Plan de ejecución (${result.selectedActions.size} acciones)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AppColors.TextSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            result.selectedActions.forEachIndexed { idx, action ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${idx + 1}. ${action.id} · ${action.name}", fontSize = 12.sp)
                    Text("${action.durationMinutes}m · -${action.riskReduction}r", fontSize = 11.sp, color = AppColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = AppColors.TextSecondary, fontSize = 12.sp)
        Text(value, color = AppColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun BenchmarkTable(reports: List<ComparisonReport>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Surface)
            .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Benchmark Multi-Escenario", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            TableCell("ESCENARIO", 0.27f, bold = true, color = AppColors.TextTertiary)
            TableCell("V", 0.06f, bold = true, color = AppColors.TextTertiary)
            TableCell("EXACTO", 0.13f, bold = true, color = AppColors.Primary)
            TableCell("HEURÍSTICA", 0.14f, bold = true, color = AppColors.Secondary)
            TableCell("CALIDAD", 0.10f, bold = true, color = AppColors.Success)
            TableCell("T. EXACTO", 0.15f, bold = true, color = AppColors.Primary)
            TableCell("T. HEUR.", 0.15f, bold = true, color = AppColors.Secondary)
        }
        HorizontalDivider(color = AppColors.Border)
        reports.forEach { r ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                TableCell(r.scenarioName, 0.27f)
                TableCell("${r.actionCount}", 0.06f, color = AppColors.TextSecondary)
                val exactLabel = if (r.exactResult.timedOut) "${r.exactResult.totalRiskReduced}*" else "${r.exactResult.totalRiskReduced} pts"
                TableCell(exactLabel, 0.13f, color = if (r.exactResult.timedOut) AppColors.Warning else AppColors.TextPrimary)
                TableCell("${r.heuristicResult.totalRiskReduced} pts", 0.14f)
                TableCell("${"%.1f".format(r.heuristicQualityPercent)}%", 0.10f, bold = true, color = AppColors.Success)
                TableCell("${"%.2f".format(r.exactResult.executionTimeMs)} ms", 0.15f)
                TableCell("${"%.2f".format(r.heuristicResult.executionTimeMs)} ms", 0.15f)
            }
            HorizontalDivider(color = AppColors.Border.copy(alpha = 0.5f))
        }
        Text(
            "* Si aparece asterisco, el algoritmo exacto alcanzó el límite de tiempo por explosión exponencial O(2^V).",
            color = AppColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TableCell(
    text: String,
    weight: Float,
    bold: Boolean = false,
    color: Color = AppColors.TextPrimary
) {
    Text(
        text = text,
        color = color,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        fontSize = 12.sp,
        modifier = Modifier.weight(weight)
    )
}
