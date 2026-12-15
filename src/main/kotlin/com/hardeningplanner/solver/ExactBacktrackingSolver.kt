package com.hardeningplanner.solver

import com.hardeningplanner.domain.AlgorithmStep
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.HardeningScenario
import com.hardeningplanner.domain.PlanResult
import com.hardeningplanner.domain.StepType
import com.hardeningplanner.graph.DependencyGraph

/**
 * Algoritmo Exacto: Backtracking con doble poda (Branch & Bound).
 *
 * Explora el árbol de decisiones binario ("incluir" vs. "no incluir" cada acción en orden topológico)
 * aplicando dos podas que recortan ramas sin perder nunca la garantía del óptimo global:
 * 1. Poda por restricciones: si faltan dependencias previas o se supera la ventana de mantenimiento.
 * 2. Poda por cota superior (Branch & Bound): si el riesgo actual + el máximo riesgo aún alcanzable
 *    no supera al mejor plan encontrado hasta el momento.
 *
 * Complejidad en el peor caso: O(2^V), reducida en la práctica por las podas.
 * Si finaliza sin superar [SolverConfig.timeoutMs], garantiza el óptimo matemático global.
 */
class ExactBacktrackingSolver(
    private val enableUpperBoundPruning: Boolean = true
) : HardeningSolver {

    override val name: String = if (enableUpperBoundPruning) {
        "Exacto (Backtracking + Poda)"
    } else {
        "Exacto (Backtracking sin cota)"
    }

    override fun solve(scenario: HardeningScenario, config: SolverConfig): PlanResult {
        val startNanos = System.nanoTime()
        val graph = DependencyGraph(scenario.actions)
        val topo = graph.topologicalSort()

        require(!topo.hasCycle) {
            "No se puede planificar: existen dependencias circulares en ${topo.cycleNodes.joinToString(", ")}."
        }

        // Trabajamos en orden topológico: así, al decidir sobre la acción `i`,
        // todas sus dependencias tienen índice < i y su estado ya está fijado.
        val orderedActions: List<HardeningAction> = topo.orderedIds.map { graph.actionsById.getValue(it) }
        val n = orderedActions.size
        val indexById: Map<String, Int> = orderedActions.withIndex().associate { it.value.id to it.index }

        // Precalculamos los índices de prerrequisitos para comprobarlos en O(grado) con arrays primitivos
        val prereqIndices: Array<IntArray> = Array(n) { i ->
            orderedActions[i].dependencies.map { indexById.getValue(it) }.toIntArray()
        }

        // Estado mutable ligero durante el backtracking (evita crear colecciones en cada nodo)
        val currentSelection = BooleanArray(n)
        var bestSelection = BooleanArray(n)
        var bestRisk = 0
        var bestTime = 0

        var nodesExplored = 0L
        var branchesPruned = 0L
        var timedOut = false
        val deadlineNanos = if (config.timeoutMs > 0) {
            startNanos + config.timeoutMs * 1_000_000L
        } else {
            Long.MAX_VALUE
        }

        val steps = mutableListOf<AlgorithmStep>()
        var stepCounter = 0

        fun snapshotIds(flags: BooleanArray): Set<String> {
            val result = linkedSetOf<String>()
            for (k in 0 until n) {
                if (flags[k]) result.add(orderedActions[k].id)
            }
            return result
        }

        fun record(
            type: StepType,
            actionId: String?,
            message: String,
            currentTime: Int,
            currentRisk: Int
        ) {
            if (!config.recordSteps || steps.size >= config.maxRecordedSteps) return
            stepCounter++
            steps.add(
                AlgorithmStep(
                    stepNumber = stepCounter,
                    type = type,
                    actionId = actionId,
                    message = message,
                    selectedIds = snapshotIds(currentSelection),
                    bestIds = snapshotIds(bestSelection),
                    currentTime = currentTime,
                    currentRisk = currentRisk,
                    bestRisk = bestRisk
                )
            )
        }

        /**
         * Comprueba si todas las dependencias previas de la acción [idx] han sido seleccionadas.
         */
        fun prereqsSatisfied(idx: Int): Boolean {
            for (reqIdx in prereqIndices[idx]) {
                if (!currentSelection[reqIdx]) return false
            }
            return true
        }

        /**
         * Calcula una cota superior optimista del riesgo adicional alcanzable a partir de [startIdx].
         * Solo suma acciones que aún caben en [remainingTime] y cuyos prerrequisitos ya decididos (< startIdx)
         * no hayan sido descartados.
         */
        fun computeUpperBound(startIdx: Int, remainingTime: Int): Int {
            var bound = 0
            for (k in startIdx until n) {
                val candidate = orderedActions[k]
                if (candidate.durationMinutes > remainingTime) continue
                var stillPossible = true
                for (reqIdx in prereqIndices[k]) {
                    if (reqIdx < startIdx && !currentSelection[reqIdx]) {
                        stillPossible = false
                        break
                    }
                }
                if (stillPossible) {
                    bound += candidate.riskReduction
                }
            }
            return bound
        }

        fun dfs(idx: Int, currentTime: Int, currentRisk: Int) {
            if (timedOut) return
            nodesExplored++

            // Comprobamos timeout cada 1024 nodos para no penalizar el rendimiento
            if ((nodesExplored and 1023L) == 0L && System.nanoTime() > deadlineNanos) {
                timedOut = true
                return
            }

            // Caso base: hemos decidido sobre todas las acciones
            if (idx == n) {
                if (currentRisk > bestRisk || (currentRisk == bestRisk && currentTime < bestTime)) {
                    bestRisk = currentRisk
                    bestTime = currentTime
                    bestSelection = currentSelection.copyOf()
                    record(
                        type = StepType.NEW_BEST,
                        actionId = null,
                        message = "Nuevo óptimo encontrado: $bestRisk pts de riesgo en $bestTime min.",
                        currentTime = currentTime,
                        currentRisk = currentRisk
                    )
                }
                return
            }

            // Poda 2 — Cota superior (Branch & Bound)
            if (enableUpperBoundPruning) {
                val remainingTime = scenario.maxWindowMinutes - currentTime
                val upperBound = computeUpperBound(idx, remainingTime)
                if (currentRisk + upperBound <= bestRisk) {
                    branchesPruned++
                    record(
                        type = StepType.PRUNE_BOUND,
                        actionId = orderedActions[idx].id,
                        message = "Poda por cota en ${orderedActions[idx].id}: riesgo actual ($currentRisk) + cota ($upperBound) <= mejor ($bestRisk).",
                        currentTime = currentTime,
                        currentRisk = currentRisk
                    )
                    return
                }
            }

            val action = orderedActions[idx]
            val remainingTime = scenario.maxWindowMinutes - currentTime
            val depsOk = prereqsSatisfied(idx)
            val fitsInTime = action.durationMinutes <= remainingTime

            // Rama 1: intentar INCLUIR la acción (se explora primero para elevar bestRisk rápido)
            if (depsOk && fitsInTime) {
                currentSelection[idx] = true
                record(
                    type = StepType.INCLUDE,
                    actionId = action.id,
                    message = "Incluir ${action.id} (+${action.riskReduction} riesgo, +${action.durationMinutes} min).",
                    currentTime = currentTime + action.durationMinutes,
                    currentRisk = currentRisk + action.riskReduction
                )
                dfs(
                    idx = idx + 1,
                    currentTime = currentTime + action.durationMinutes,
                    currentRisk = currentRisk + action.riskReduction
                )
                currentSelection[idx] = false
            } else {
                // Poda 1 — Restricciones incumplidas
                branchesPruned++
                val reason = when {
                    !depsOk -> "faltan dependencias previas (${action.dependencies.joinToString()})"
                    else -> "requiere ${action.durationMinutes} min y solo quedan $remainingTime min"
                }
                record(
                    type = StepType.PRUNE_CONSTRAINT,
                    actionId = action.id,
                    message = "Rama incluir ${action.id} descartada: $reason.",
                    currentTime = currentTime,
                    currentRisk = currentRisk
                )
            }

            if (timedOut) return

            // Rama 2: NO incluir la acción
            record(
                type = StepType.EXCLUDE,
                actionId = action.id,
                message = "Explorar rama sin ${action.id}.",
                currentTime = currentTime,
                currentRisk = currentRisk
            )
            dfs(
                idx = idx + 1,
                currentTime = currentTime,
                currentRisk = currentRisk
            )
        }

        dfs(idx = 0, currentTime = 0, currentRisk = 0)

        val selectedActions = buildList {
            for (i in 0 until n) {
                if (bestSelection[i]) add(orderedActions[i])
            }
        }

        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        record(
            type = StepType.FINISHED,
            actionId = null,
            message = if (timedOut) {
                "Límite de tiempo alcanzado (${config.timeoutMs} ms). Mejor solución parcial: $bestRisk pts en $bestTime min."
            } else {
                "Búsqueda exacta finalizada. Óptimo garantizado: $bestRisk pts en $bestTime min ($nodesExplored nodos, $branchesPruned podas)."
            },
            currentTime = bestTime,
            currentRisk = bestRisk
        )

        return PlanResult(
            algorithmName = name,
            selectedActions = selectedActions,
            totalRiskReduced = bestRisk,
            totalTimeUsed = bestTime,
            maxWindowMinutes = scenario.maxWindowMinutes,
            executionTimeMs = elapsedMs,
            nodesExplored = nodesExplored,
            branchesPruned = branchesPruned,
            isProvenOptimal = !timedOut,
            timedOut = timedOut,
            steps = steps
        )
    }
}
