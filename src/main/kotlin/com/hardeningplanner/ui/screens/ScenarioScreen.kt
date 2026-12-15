package com.hardeningplanner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.Severity
import com.hardeningplanner.ui.components.ActionEditorDialog
import com.hardeningplanner.ui.components.DependencyGraphCanvas
import com.hardeningplanner.ui.state.NavTab
import com.hardeningplanner.ui.state.PlannerState
import com.hardeningplanner.ui.theme.AppColors
import com.hardeningplanner.ui.theme.StatusBadge
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenarioScreen(state: PlannerState) {
    var editingAction by remember { mutableStateOf<HardeningAction?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val scenario = state.scenario
    val maxSlider = (scenario.totalRequiredMinutes.coerceAtLeast(60)).toFloat()

    Row(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Columna izquierda: Configuración de escenario e inventario
        Column(
            modifier = Modifier.weight(0.46f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Escenario", fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                    Text("Inventario, dependencias y ventana de mantenimiento", color = AppColors.TextSecondary, fontSize = 12.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickJsonFile(saveMode = false)?.let { state.importFromFile(it) } },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Icon(Icons.Default.FileUpload, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Importar", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { pickJsonFile(saveMode = true)?.let { state.exportToFile(it) } },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, AppColors.Border)
                    ) {
                        Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Exportar", fontSize = 12.sp)
                    }
                }
            }

            // Tarjeta de presets + ventana
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "ESCENARIOS PREDEFINIDOS",
                    color = AppColors.TextTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.presets.forEach { preset ->
                        val isSelected = scenario.name == preset.name
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (isSelected) AppColors.Primary else AppColors.SurfaceElevated)
                                .border(
                                    1.dp,
                                    if (isSelected) AppColors.Primary else AppColors.Border,
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { state.selectPreset(preset) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                preset.name,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) Color.White else AppColors.TextSecondary
                            )
                        }
                    }
                }

                if (scenario.description.isNotBlank()) {
                    Text(scenario.description, color = AppColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ventana de mantenimiento", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        StatusBadge(
                            text = "${scenario.maxWindowMinutes} / ${scenario.totalRequiredMinutes} min",
                            color = AppColors.Primary
                        )
                    }
                    Slider(
                        value = scenario.maxWindowMinutes.toFloat().coerceIn(5f, maxSlider),
                        onValueChange = { state.updateWindowMinutes(it.toInt()) },
                        valueRange = 5f..maxSlider,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = AppColors.Primary,
                            inactiveTrackColor = AppColors.SurfaceVariant
                        )
                    )
                }
            }

            state.validationError?.let { err ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF33151A))
                        .border(1.dp, AppColors.Danger, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, null, tint = AppColors.Danger, modifier = Modifier.size(18.dp))
                    Text(err, color = AppColors.TextPrimary, fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Inventario (${scenario.actions.size} acciones)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.SurfaceElevated, contentColor = AppColors.TextPrimary)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = AppColors.Primary)
                    Spacer(Modifier.width(4.dp))
                    Text("Nueva acción", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(scenario.actions, key = { it.id }) { action ->
                    ActionRowCard(
                        action = action,
                        isSelected = action.id in (state.comparisonReport?.exactResult?.selectedIds ?: emptySet()),
                        onEdit = { editingAction = action },
                        onDelete = { state.deleteAction(action.id) }
                    )
                }
            }
        }

        // Columna derecha: Grafo DAG + resumen
        Column(
            modifier = Modifier.weight(0.54f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Grafo de Dependencias (DAG)", fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
                    Text("Ordenado por niveles topológicos (Algoritmo de Kahn · O(V + E))", color = AppColors.TextSecondary, fontSize = 12.sp)
                }
                Button(
                    enabled = state.validationError == null,
                    onClick = {
                        state.activeTab = NavTab.COMPARISON
                        state.runComparison()
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Planificar y Comparar", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }

            DependencyGraphCanvas(
                actions = scenario.actions,
                graph = state.graph,
                topoResult = state.topoResult,
                selectedIds = state.comparisonReport?.exactResult?.selectedIds ?: emptySet(),
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Riesgo total: ${scenario.totalPossibleRisk} pts", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Duración acumulada: ${scenario.totalRequiredMinutes} min", fontSize = 12.sp, color = AppColors.TextSecondary)
                }
                val topoText = state.topoResult?.let { topo ->
                    if (topo.hasCycle) {
                        "Bloqueado por ciclo en: ${topo.cycleNodes.joinToString(", ")}"
                    } else {
                        "Orden topológico: ${topo.orderedIds.joinToString(" → ")}"
                    }
                } ?: "Sin validar"
                Text(topoText, fontSize = 11.sp, color = AppColors.TextSecondary)
            }
        }
    }

    if (showCreateDialog) {
        ActionEditorDialog(
            initialAction = null,
            existingActions = scenario.actions,
            onDismiss = { showCreateDialog = false },
            onSave = { newAction ->
                state.addOrUpdateAction(newAction)
                showCreateDialog = false
            }
        )
    }

    editingAction?.let { target ->
        ActionEditorDialog(
            initialAction = target,
            existingActions = scenario.actions,
            onDismiss = { editingAction = null },
            onSave = { updated ->
                state.addOrUpdateAction(updated, originalId = target.id)
                editingAction = null
            }
        )
    }
}

@Composable
private fun ActionRowCard(
    action: HardeningAction,
    isSelected: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sevColor = when (action.severity) {
        Severity.CRITICAL -> AppColors.Danger
        Severity.HIGH -> AppColors.Warning
        Severity.MEDIUM -> AppColors.Primary
        Severity.LOW -> AppColors.TextSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) Color(0xFF152920) else AppColors.Surface)
            .border(
                1.dp,
                if (isSelected) AppColors.Success.copy(alpha = 0.5f) else AppColors.Border,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(action.id, fontWeight = FontWeight.Bold, color = AppColors.Primary, fontSize = 13.sp)
                Text(action.name, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(text = action.severity.name, color = sevColor)
                Text("${action.asset} · -${action.riskReduction} pts · ${action.durationMinutes}m", color = AppColors.TextSecondary, fontSize = 11.sp)
            }
            if (action.dependencies.isNotEmpty()) {
                Text("Depende de: ${action.dependencies.joinToString(", ")}", color = AppColors.Warning, fontSize = 11.sp)
            }
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Edit, "Editar", tint = AppColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.DeleteOutline, "Eliminar", tint = AppColors.Danger, modifier = Modifier.size(17.dp))
        }
    }
}

private fun pickJsonFile(saveMode: Boolean): File? {
    val chooser = JFileChooser(File("data").takeIf { it.exists() } ?: File(".")).apply {
        fileFilter = FileNameExtensionFilter("Escenarios JSON (*.json)", "json")
    }
    val result = if (saveMode) chooser.showSaveDialog(null) else chooser.showOpenDialog(null)
    if (result != JFileChooser.APPROVE_OPTION) return null
    val selected = chooser.selectedFile ?: return null
    return if (saveMode && !selected.name.endsWith(".json", ignoreCase = true)) {
        File(selected.parentFile, "${selected.name}.json")
    } else {
        selected
    }
}
