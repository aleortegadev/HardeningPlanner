package com.hardeningplanner.solver

import com.hardeningplanner.domain.HardeningScenario
import com.hardeningplanner.domain.PlanResult

/**
 * Configuración común de ejecución para los algoritmos de planificación.
 *
 * @property recordSteps Si es true, guarda una traza de decisiones para el visualizador paso a paso.
 * @property maxRecordedSteps Límite de pasos guardados en memoria para evitar desbordar la UI en escenarios grandes.
 * @property timeoutMs Tiempo máximo de ejecución (ms) antes de detener el algoritmo exacto en escenarios grandes.
 */
data class SolverConfig(
    val recordSteps: Boolean = false,
    val maxRecordedSteps: Int = 600,
    val timeoutMs: Long = 4_000L
)

/**
 * Interfaz común para todas las estrategias algorítmicas (Exacta y Heurística).
 * Permite ejecutarlas y compararlas de forma uniforme sobre exactamente los mismos escenarios.
 */
interface HardeningSolver {
    val name: String
    fun solve(scenario: HardeningScenario, config: SolverConfig = SolverConfig()): PlanResult
}
