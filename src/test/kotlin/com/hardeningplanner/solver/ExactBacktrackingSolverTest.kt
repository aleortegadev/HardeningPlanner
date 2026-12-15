package com.hardeningplanner.solver

import com.hardeningplanner.data.PresetScenarios
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.HardeningScenario
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ExactBacktrackingSolverTest {

    @Test
    fun `encuentra el optimo matematico respetando dependencias y tiempo`() {
        val scenario = HardeningScenario(
            name = "Mini test",
            maxWindowMinutes = 60,
            actions = listOf(
                HardeningAction("A", "OpenSSL", durationMinutes = 20, riskReduction = 10),
                HardeningAction("B", "Web", durationMinutes = 30, riskReduction = 50, dependencies = listOf("A")),
                HardeningAction("C", "SSH", durationMinutes = 15, riskReduction = 25),
                HardeningAction("D", "Firewall", durationMinutes = 40, riskReduction = 45)
            )
        )

        val result = ExactBacktrackingSolver().solve(scenario, SolverConfig(recordSteps = true))

        assertTrue(result.isProvenOptimal)
        assertFalse(result.timedOut)
        assertEquals(70, result.totalRiskReduced) // C (25) + D (45) = 70 en 55 min
        assertEquals(55, result.totalTimeUsed)
        assertEquals(setOf("C", "D"), result.selectedIds)
        assertTrue(result.steps.isNotEmpty(), "Debe registrar pasos para el visualizador")
    }

    @Test
    fun `la poda por cota superior da el mismo optimo explorando menos nodos`() {
        val scenario = PresetScenarios.mediumEnterprise()

        val withPruning = ExactBacktrackingSolver(enableUpperBoundPruning = true).solve(scenario)
        val withoutPruning = ExactBacktrackingSolver(enableUpperBoundPruning = false).solve(scenario)

        assertTrue(withPruning.isProvenOptimal)
        assertTrue(withoutPruning.isProvenOptimal)
        assertEquals(withoutPruning.totalRiskReduced, withPruning.totalRiskReduced)
        assertTrue(
            withPruning.nodesExplored < withoutPruning.nodesExplored,
            "La poda por cota (${withPruning.nodesExplored}) debe explorar menos nodos que sin cota (${withoutPruning.nodesExplored})"
        )
    }

    @Test
    fun `respeta estrictamente las dependencias en el plan devuelto`() {
        val scenario = PresetScenarios.smallOffice()
        val result = ExactBacktrackingSolver().solve(scenario)

        assertTrue(result.totalTimeUsed <= scenario.maxWindowMinutes)
        val executed = mutableSetOf<String>()
        for (action in result.selectedActions) {
            for (dep in action.dependencies) {
                assertTrue(dep in executed, "La dependencia '$dep' de '${action.id}' debería ejecutarse antes")
            }
            executed.add(action.id)
        }
    }

    @Test
    fun `lanza excepcion ante dependencias circulares`() {
        val cyclic = HardeningScenario(
            name = "Ciclo",
            maxWindowMinutes = 60,
            actions = listOf(
                HardeningAction("A", "A", durationMinutes = 10, riskReduction = 10, dependencies = listOf("B")),
                HardeningAction("B", "B", durationMinutes = 10, riskReduction = 10, dependencies = listOf("A"))
            )
        )

        assertThrows(IllegalArgumentException::class.java) {
            ExactBacktrackingSolver().solve(cyclic)
        }
    }
}
