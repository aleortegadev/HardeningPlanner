package com.hardeningplanner.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hardeningplanner.domain.StepType
import com.hardeningplanner.ui.components.DependencyGraphCanvas
import com.hardeningplanner.ui.state.PlannerState
import com.hardeningplanner.ui.state.VisualizerMode
import com.hardeningplanner.ui.theme.AppColors
import com.hardeningplanner.ui.theme.SegmentedControl
import com.hardeningplanner.ui.theme.StatusBadge
import kotlinx.coroutines.delay

@Composable
fun StepVisualizerScreen(state: PlannerState) {
    val result = state.visualizerResult
    val steps = result?.steps.orEmpty()
    val currentStep = steps.getOrNull(state.currentStepIndex)

    LaunchedEffect(state.isPlaying, state.currentStepIndex, state.playbackDelayMs, steps.size) {
        if (state.isPlaying && steps.isNotEmpty()) {
            if (state.currentStepIndex < steps.lastIndex) {
                delay(state.playbackDelayMs)
                state.currentStepIndex++
            } else {
                state.isPlaying = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Visualizador Paso a Paso", fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                Text("Inspecciona cada decisión, poda o intercambio en tiempo real", color = AppColors.TextSecondary, fontSize = 12.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SegmentedControl(
                    items = VisualizerMode.entries,
                    selectedItem = state.visualizerMode,
                    labelOf = { if (it == VisualizerMode.EXACT) "Exacto (RA2)" else "Heurística (RA3)" },
                    onSelect = { state.visualizerMode = it }
                )
                Button(
                    enabled = state.validationError == null && !state.isRecordingTrace,
                    onClick = { state.recordTraceForVisualizer() },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = Color.White)
                ) {
                    Text("Generar Traza", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        if (currentStep == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Pulsa \"Generar Traza\" para reproducir paso a paso el algoritmo sobre '${state.scenario.name}'.",
                    color = AppColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
            return
        }

        val stepColor = when (currentStep.type) {
            StepType.INCLUDE, StepType.GREEDY_SELECT -> AppColors.Success
            StepType.PRUNE_BOUND, StepType.PRUNE_CONSTRAINT -> AppColors.Warning
            StepType.NEW_BEST, StepType.LOCAL_SEARCH_SWAP -> AppColors.Secondary
            StepType.FINISHED -> AppColors.Primary
            else -> AppColors.TextSecondary
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.Surface)
                .border(1.dp, stepColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(text = currentStep.type.name, color = stepColor)
                    Text("Paso ${state.currentStepIndex + 1} de ${steps.size}", color = AppColors.TextSecondary, fontSize = 12.sp)
                }
                Text(currentStep.message, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "Rama actual: ${currentStep.currentRisk} pts · ${currentStep.currentTime}/${state.scenario.maxWindowMinutes} min",
                    fontSize = 12.sp
                )
                Text(
                    "Mejor récord: ${currentStep.bestRisk} pts (${currentStep.bestIds.joinToString(", ")})",
                    fontSize = 12.sp,
                    color = AppColors.Warning,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        DependencyGraphCanvas(
            actions = state.scenario.actions,
            graph = state.graph,
            topoResult = state.topoResult,
            selectedIds = currentStep.selectedIds,
            bestIds = currentStep.bestIds,
            activeActionId = currentStep.actionId,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.Surface)
                .border(1.dp, AppColors.Border, RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Slider(
                value = state.currentStepIndex.toFloat(),
                onValueChange = {
                    state.isPlaying = false
                    state.currentStepIndex = it.toInt().coerceIn(0, steps.lastIndex)
                },
                valueRange = 0f..steps.lastIndex.coerceAtLeast(1).toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = AppColors.Primary,
                    inactiveTrackColor = AppColors.SurfaceVariant
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        state.isPlaying = false
                        state.currentStepIndex = 0
                    }) {
                        Icon(Icons.Default.Replay, "Reiniciar", tint = AppColors.TextSecondary)
                    }
                    IconButton(
                        enabled = state.currentStepIndex > 0,
                        onClick = {
                            state.isPlaying = false
                            state.currentStepIndex--
                        }
                    ) {
                        Icon(Icons.Default.SkipPrevious, "Anterior")
                    }
                    Button(
                        onClick = { state.isPlaying = !state.isPlaying },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Primary, contentColor = Color.White)
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(if (state.isPlaying) "Pausar" else "Reproducir", fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(
                        enabled = state.currentStepIndex < steps.lastIndex,
                        onClick = {
                            state.isPlaying = false
                            state.currentStepIndex++
                        }
                    ) {
                        Icon(Icons.Default.SkipNext, "Siguiente")
                    }
                }

                val speeds = listOf("Lento" to 1000L, "Normal" to 450L, "Rápido" to 120L)
                val currentSpeed = speeds.find { it.second == state.playbackDelayMs } ?: speeds[1]
                SegmentedControl(
                    items = speeds,
                    selectedItem = currentSpeed,
                    labelOf = { it.first },
                    onSelect = { state.playbackDelayMs = it.second }
                )
            }
        }
    }
}
