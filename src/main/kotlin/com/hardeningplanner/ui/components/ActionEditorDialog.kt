package com.hardeningplanner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardeningplanner.domain.AssetCategory
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.Severity
import com.hardeningplanner.ui.theme.AppColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionEditorDialog(
    initialAction: HardeningAction?,
    existingActions: List<HardeningAction>,
    onDismiss: () -> Unit,
    onSave: (HardeningAction) -> Unit
) {
    var id by remember { mutableStateOf(initialAction?.id ?: "A${existingActions.size + 1}") }
    var name by remember { mutableStateOf(initialAction?.name ?: "") }
    var asset by remember { mutableStateOf(initialAction?.asset ?: "Servidor-01") }
    var durationText by remember { mutableStateOf((initialAction?.durationMinutes ?: 15).toString()) }
    var riskText by remember { mutableStateOf((initialAction?.riskReduction ?: 30).toString()) }
    var severity by remember { mutableStateOf(initialAction?.severity ?: Severity.HIGH) }
    var category by remember { mutableStateOf(initialAction?.category ?: AssetCategory.OS) }
    var selectedDeps by remember { mutableStateOf(initialAction?.dependencies?.toSet() ?: emptySet()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableDeps = existingActions.filter { it.id != initialAction?.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialAction == null) "Nueva acción de hardening" else "Editar acción ${initialAction.id}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = { id = it.trim().uppercase() },
                        label = { Text("ID") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = asset,
                        onValueChange = { asset = it },
                        label = { Text("Activo / Servidor") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f)
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Descripción de la medida") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit) },
                        label = { Text("Duración (min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = riskText,
                        onValueChange = { riskText = it.filter(Char::isDigit) },
                        label = { Text("Riesgo mitigado (pts)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Severidad", fontSize = 12.sp, color = AppColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Severity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.name, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Categoría", fontSize = 12.sp, color = AppColors.TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssetCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.name, fontSize = 11.sp) }
                        )
                    }
                }

                if (availableDeps.isNotEmpty()) {
                    Text(
                        "Dependencias previas (deben ejecutarse antes):",
                        fontSize = 12.sp,
                        color = AppColors.TextSecondary
                    )
                    Column {
                        availableDeps.forEach { dep ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
                            ) {
                                Checkbox(
                                    checked = dep.id in selectedDeps,
                                    onCheckedChange = { checked ->
                                        selectedDeps = if (checked) selectedDeps + dep.id else selectedDeps - dep.id
                                    }
                                )
                                Text("${dep.id} — ${dep.name}", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(errorMsg!!, color = AppColors.Danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dur = durationText.toIntOrNull()
                    val risk = riskText.toIntOrNull()
                    when {
                        id.isBlank() -> errorMsg = "El ID es obligatorio."
                        name.isBlank() -> errorMsg = "La descripción es obligatoria."
                        dur == null || dur <= 0 -> errorMsg = "La duración debe ser un número > 0."
                        risk == null || risk < 0 -> errorMsg = "El riesgo debe ser un número >= 0."
                        id in selectedDeps -> errorMsg = "Una acción no puede depender de sí misma."
                        else -> {
                            onSave(
                                HardeningAction(
                                    id = id,
                                    name = name.trim(),
                                    asset = asset.trim().ifBlank { "General" },
                                    category = category,
                                    severity = severity,
                                    durationMinutes = dur,
                                    riskReduction = risk,
                                    dependencies = selectedDeps.sorted()
                                )
                            )
                        }
                    }
                }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
