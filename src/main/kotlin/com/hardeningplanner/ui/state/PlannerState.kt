package com.hardeningplanner.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hardeningplanner.data.PresetScenarios
import com.hardeningplanner.data.ScenarioRepository
import com.hardeningplanner.domain.ComparisonReport
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.HardeningScenario
import com.hardeningplanner.domain.PlanResult
import com.hardeningplanner.domain.TopologicalOrderResult
import com.hardeningplanner.graph.DependencyGraph
import com.hardeningplanner.solver.ComparisonEngine
import com.hardeningplanner.solver.ExactBacktrackingSolver
import com.hardeningplanner.solver.HeuristicSolver
import com.hardeningplanner.solver.SolverConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

enum class NavTab(val label: String) {
    SCENARIO("Escenario y Grafo"),
    COMPARISON("Comparativa RA2 vs RA3"),
    VISUALIZER("Paso a Paso")
}

enum class VisualizerMode(val label: String) {
    EXACT("Exacto (Backtracking + Poda)"),
    HEURISTIC("Heurística (Voraz + Búsqueda Local)")
}

/**
 * Estado central reactivo de la aplicación HardeningPlanner.
 * Desacopla la lógica de ejecución de algoritmos y persistencia respecto a las vistas Compose.
 */
class PlannerState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val comparisonEngine = ComparisonEngine()

    val presets: List<HardeningScenario> = PresetScenarios.all()

    var activeTab by mutableStateOf(NavTab.SCENARIO)
    var scenario by mutableStateOf(presets.first())
        private set

    var graph by mutableStateOf<DependencyGraph?>(null)
        private set
    var topoResult by mutableStateOf<TopologicalOrderResult?>(null)
        private set
    var validationError by mutableStateOf<String?>(null)
        private set

    // Resultados de comparativa
    var comparisonReport by mutableStateOf<ComparisonReport?>(null)
        private set
    var isRunningComparison by mutableStateOf(false)
        private set

    // Benchmark multi-escenario
    var benchmarkReports by mutableStateOf<List<ComparisonReport>>(emptyList())
        private set
    var isRunningBenchmark by mutableStateOf(false)
        private set

    // Visualizador paso a paso
    var visualizerMode by mutableStateOf(VisualizerMode.EXACT)
    var visualizerResult by mutableStateOf<PlanResult?>(null)
        private set
    var currentStepIndex by mutableIntStateOf(0)
    var isPlaying by mutableStateOf(false)
    var playbackDelayMs by mutableStateOf(600L)
    var isRecordingTrace by mutableStateOf(false)
        private set

    // Feedback al usuario (importación/exportación)
    var statusMessage by mutableStateOf<String?>(null)

    init {
        rebuildGraph()
    }

    private fun rebuildGraph() {
        try {
            val g = DependencyGraph(scenario.actions)
            val topo = g.topologicalSort()
            graph = g
            topoResult = topo
            validationError = if (topo.hasCycle) {
                "Ciclo detectado en las dependencias: ${topo.cycleNodes.joinToString(", ")}. Elimina la dependencia circular para planificar."
            } else {
                null
            }
        } catch (e: Exception) {
            graph = null
            topoResult = null
            validationError = e.message ?: "Error al validar el escenario."
        }
    }

    fun selectPreset(preset: HardeningScenario) {
        scenario = preset
        comparisonReport = null
        visualizerResult = null
        currentStepIndex = 0
        isPlaying = false
        statusMessage = "Escenario cargado: ${preset.name}"
        rebuildGraph()
    }

    fun updateWindowMinutes(minutes: Int) {
        val clamped = minutes.coerceAtLeast(1)
        scenario = scenario.copy(maxWindowMinutes = clamped)
        comparisonReport = null
        visualizerResult = null
        currentStepIndex = 0
        isPlaying = false
    }

    fun addOrUpdateAction(action: HardeningAction, originalId: String? = null) {
        val updatedList = scenario.actions.toMutableList()
        if (originalId != null) {
            val idx = updatedList.indexOfFirst { it.id == originalId }
            if (idx >= 0) {
                updatedList[idx] = action
            }
            // Si cambió el ID, actualizamos referencias en otras acciones
            if (originalId != action.id) {
                for (i in updatedList.indices) {
                    val a = updatedList[i]
                    if (originalId in a.dependencies) {
                        updatedList[i] = a.copy(
                            dependencies = a.dependencies.map { if (it == originalId) action.id else it }
                        )
                    }
                }
            }
        } else {
            if (updatedList.any { it.id == action.id }) {
                statusMessage = "Ya existe una acción con el ID '${action.id}'."
                return
            }
            updatedList.add(action)
        }
        scenario = scenario.copy(actions = updatedList)
        comparisonReport = null
        visualizerResult = null
        statusMessage = "Acción '${action.id}' guardada."
        rebuildGraph()
    }

    fun deleteAction(actionId: String) {
        val updatedList = scenario.actions
            .filterNot { it.id == actionId }
            .map { a -> a.copy(dependencies = a.dependencies.filterNot { it == actionId }) }
        scenario = scenario.copy(actions = updatedList)
        comparisonReport = null
        visualizerResult = null
        statusMessage = "Acción '$actionId' eliminada."
        rebuildGraph()
    }

    fun importFromFile(file: File) {
        runCatching {
            val loaded = ScenarioRepository.loadFromFile(file)
            selectPreset(loaded)
            statusMessage = "Importado correctamente desde ${file.name}"
        }.onFailure { err ->
            statusMessage = "Error al importar JSON: ${err.message}"
        }
    }

    fun exportToFile(file: File) {
        runCatching {
            ScenarioRepository.saveToFile(scenario, file)
            statusMessage = "Escenario exportado a ${file.name}"
        }.onFailure { err ->
            statusMessage = "Error al exportar JSON: ${err.message}"
        }
    }

    fun runComparison() {
        if (validationError != null || isRunningComparison) return
        val currentScenario = scenario
        isRunningComparison = true
        statusMessage = "Ejecutando Exacto (RA2) vs. Heurística (RA3)..."

        scope.launch {
            val report = comparisonEngine.compare(
                scenario = currentScenario,
                exactConfig = SolverConfig(recordSteps = false, timeoutMs = 4_000L),
                heuristicConfig = SolverConfig(recordSteps = false)
            )
            comparisonReport = report
            isRunningComparison = false
            statusMessage = "Comparativa completada."
        }
    }

    fun runBenchmark() {
        if (isRunningBenchmark) return
        isRunningBenchmark = true
        statusMessage = "Ejecutando benchmark sobre los 4 escenarios..."

        scope.launch {
            val reports = comparisonEngine.runBenchmark(presets, exactTimeoutMs = 2_500L)
            benchmarkReports = reports
            isRunningBenchmark = false
            statusMessage = "Benchmark multi-escenario completado."
        }
    }

    fun recordTraceForVisualizer() {
        if (validationError != null || isRecordingTrace) return
        val currentScenario = scenario
        val mode = visualizerMode
        isRecordingTrace = true
        isPlaying = false
        currentStepIndex = 0
        statusMessage = "Generando traza paso a paso (${mode.label})..."

        scope.launch {
            val solver = when (mode) {
                VisualizerMode.EXACT -> ExactBacktrackingSolver(enableUpperBoundPruning = true)
                VisualizerMode.HEURISTIC -> HeuristicSolver(enableLocalSearch = true)
            }
            val result = solver.solve(
                scenario = currentScenario,
                config = SolverConfig(recordSteps = true, maxRecordedSteps = 500, timeoutMs = 3_000L)
            )
            visualizerResult = result
            currentStepIndex = 0
            isRecordingTrace = false
            statusMessage = "Traza lista: ${result.steps.size} pasos registrados."
        }
    }
}
