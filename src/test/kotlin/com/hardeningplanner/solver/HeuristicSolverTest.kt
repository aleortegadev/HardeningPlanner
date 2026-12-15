package com.hardeningplanner.solver

import com.hardeningplanner.data.PresetScenarios
import com.hardeningplanner.data.ScenarioRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class HeuristicSolverTest {

    @Test
    fun `la heuristica respeta ventana de tiempo y dependencias en todos los presets`() {
        val solver = HeuristicSolver(enableLocalSearch = true)

        for (scenario in PresetScenarios.all()) {
            val result = solver.solve(scenario, SolverConfig(recordSteps = true))

            assertTrue(result.totalTimeUsed <= scenario.maxWindowMinutes, "Excede tiempo en ${scenario.name}")
            assertTrue(result.steps.isNotEmpty(), "Debe registrar pasos en ${scenario.name}")

            val executed = mutableSetOf<String>()
            for (action in result.selectedActions) {
                for (dep in action.dependencies) {
                    assertTrue(
                        dep in executed,
                        "Dependencia '$dep' de '${action.id}' no respetada en ${scenario.name}"
                    )
                }
                executed.add(action.id)
            }
        }
    }

    @Test
    fun `la busqueda local mejora o iguala siempre al voraz puro y se acerca al optimo`() {
        val exact = ExactBacktrackingSolver()
        val heuristic = HeuristicSolver(enableLocalSearch = true)

        for (scenario in listOf(PresetScenarios.smallOffice(), PresetScenarios.greedyTrap(), PresetScenarios.mediumEnterprise())) {
            val exactRes = exact.solve(scenario)
            val heurRes = heuristic.solve(scenario)

            assertNotNull(heurRes.greedyOnlyRisk)
            assertTrue(
                heurRes.totalRiskReduced >= heurRes.greedyOnlyRisk!!,
                "La búsqueda local nunca debe empeorar al voraz puro en ${scenario.name}"
            )
            assertTrue(
                heurRes.totalRiskReduced <= exactRes.totalRiskReduced,
                "La heurística no puede superar al óptimo matemático en ${scenario.name}"
            )
            val quality = heurRes.totalRiskReduced.toDouble() / exactRes.totalRiskReduced.toDouble()
            assertTrue(quality >= 0.90, "Calidad esperada >= 90% en ${scenario.name}, obtenida: $quality")
        }
    }

    @Test
    fun `el motor comparativo y la serializacion JSON funcionan correctamente`() {
        val engine = ComparisonEngine()
        val reports = engine.runBenchmark(PresetScenarios.all(), exactTimeoutMs = 1_500L)

        assertEquals(4, reports.size)
        for (report in reports) {
            println(
                "BENCHMARK | ${report.scenarioName} | n=${report.actionCount} | " +
                    "Exact=${report.exactResult.totalRiskReduced}${if (report.exactResult.timedOut) "*" else ""} " +
                    "(${"%.2f".format(report.exactResult.executionTimeMs)}ms, nodes=${report.exactResult.nodesExplored}, pruned=${report.exactResult.branchesPruned}) | " +
                    "Heur=${report.heuristicResult.totalRiskReduced} (greedy=${report.heuristicResult.greedyOnlyRisk}, swaps=${report.heuristicResult.localSearchImprovements}, " +
                    "${"%.2f".format(report.heuristicResult.executionTimeMs)}ms) | " +
                    "Quality=${"%.1f".format(report.heuristicQualityPercent)}%"
            )
        }

        // Comprobamos ida y vuelta JSON
        val original = PresetScenarios.smallOffice()
        val serialized = ScenarioRepository.toJson(original)
        val restored = ScenarioRepository.fromJson(serialized)
        assertEquals(original, restored)

        // Comprobamos que todos los escenarios JSON de /data cargan correctamente
        val loadedFromDisk = ScenarioRepository.loadAllFromDirectory(java.io.File("data"))
        assertEquals(4, loadedFromDisk.size, "Deben cargarse los 4 escenarios JSON de la carpeta data/")
    }
}
