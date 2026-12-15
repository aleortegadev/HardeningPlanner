package com.hardeningplanner.solver

import com.hardeningplanner.domain.ComparisonReport
import com.hardeningplanner.domain.HardeningScenario

/**
 * Motor comparativo: ejecuta el algoritmo exacto y la heurística
 * sobre exactamente el mismo escenario para medir calidad de solución, tiempo y nodos.
 */
class ComparisonEngine(
    private val exactSolver: HardeningSolver = ExactBacktrackingSolver(enableUpperBoundPruning = true),
    private val heuristicSolver: HardeningSolver = HeuristicSolver(enableLocalSearch = true)
) {

    fun compare(
        scenario: HardeningScenario,
        exactConfig: SolverConfig = SolverConfig(recordSteps = false, timeoutMs = 4_000L),
        heuristicConfig: SolverConfig = SolverConfig(recordSteps = false)
    ): ComparisonReport {
        val exactResult = exactSolver.solve(scenario, exactConfig)
        val heuristicResult = heuristicSolver.solve(scenario, heuristicConfig)

        return ComparisonReport(
            scenarioName = scenario.name,
            actionCount = scenario.actions.size,
            maxWindowMinutes = scenario.maxWindowMinutes,
            totalScenarioRisk = scenario.totalPossibleRisk,
            exactResult = exactResult,
            heuristicResult = heuristicResult
        )
    }

    /**
     * Ejecuta una batería de escenarios (Benchmark multi-escenario para la defensa).
     */
    fun runBenchmark(
        scenarios: List<HardeningScenario>,
        exactTimeoutMs: Long = 2_500L
    ): List<ComparisonReport> {
        return scenarios.map { scenario ->
            compare(
                scenario = scenario,
                exactConfig = SolverConfig(recordSteps = false, timeoutMs = exactTimeoutMs),
                heuristicConfig = SolverConfig(recordSteps = false)
            )
        }
    }
}
