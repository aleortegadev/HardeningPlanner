package com.hardeningplanner.solver

import com.hardeningplanner.domain.AlgorithmStep
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.HardeningScenario
import com.hardeningplanner.domain.PlanResult
import com.hardeningplanner.domain.StepType
import com.hardeningplanner.graph.DependencyGraph

/**
 * Algoritmo Heurístico: Construcción Voraz (Greedy con lookahead de dependencias) + Búsqueda Local.
 *
 * Fase 1 — Voraz (Greedy):
 *   En cada iteración selecciona la acción disponible (dependencias satisfechas y cabe en tiempo restante)
 *   con mayor puntuación heurística:
 *       score(u) = (riesgo(u) / tiempo(u)) + alpha * bonusDesbloqueo(u)
 *   donde bonusDesbloqueo valora las acciones dependientes que u desbloquea y que aún caben en la ventana.
 *
 * Fase 2 — Búsqueda Local (Hill Climbing sobre el DAG):
 *   Parte de la solución voraz y busca mejoras válidas en su vecindario:
 *   - Eliminar una acción seleccionada (y sus dependientes seleccionados si los tiene) y rellenar
 *     el tiempo liberado con la mejor combinación disponible no seleccionada.
 *   Repite hasta alcanzar un óptimo local (ningún cambio mejora el riesgo total).
 *
 * Ventaja: resuelve inventarios grandes en milisegundos.
 * Limitación: no garantiza matemáticamente el óptimo global en todos los casos.
 */
class HeuristicSolver(
    private val downstreamWeight: Double = 0.55,
    private val enableLocalSearch: Boolean = true
) : HardeningSolver {

    override val name: String = if (enableLocalSearch) {
        "Heurística (Voraz + Búsqueda Local)"
    } else {
        "Heurística (Voraz puro)"
    }

    override fun solve(scenario: HardeningScenario, config: SolverConfig): PlanResult {
        val startNanos = System.nanoTime()
        val graph = DependencyGraph(scenario.actions)
        val topo = graph.topologicalSort()

        require(!topo.hasCycle) {
            "No se puede planificar: existen dependencias circulares en ${topo.cycleNodes.joinToString(", ")}."
        }

        val topoOrder = topo.orderedIds
        val actionsById = graph.actionsById
        val descendantsCache: Map<String, Set<String>> = topoOrder.associateWith { graph.allDescendantsOf(it) }

        var evaluations = 0L
        val steps = mutableListOf<AlgorithmStep>()
        var stepCounter = 0

        fun totalRiskOf(ids: Set<String>): Int = ids.sumOf { actionsById.getValue(it).riskReduction }
        fun totalTimeOf(ids: Set<String>): Int = ids.sumOf { actionsById.getValue(it).durationMinutes }

        fun record(
            type: StepType,
            actionId: String?,
            message: String,
            selected: Set<String>,
            best: Set<String>
        ) {
            if (!config.recordSteps || steps.size >= config.maxRecordedSteps) return
            stepCounter++
            steps.add(
                AlgorithmStep(
                    stepNumber = stepCounter,
                    type = type,
                    actionId = actionId,
                    message = message,
                    selectedIds = selected.toSet(),
                    bestIds = best.toSet(),
                    currentTime = totalTimeOf(selected),
                    currentRisk = totalRiskOf(selected),
                    bestRisk = totalRiskOf(best)
                )
            )
        }

        fun isAvailable(actionId: String, selected: Set<String>, remainingTime: Int): Boolean {
            if (actionId in selected) return false
            val action = actionsById.getValue(actionId)
            if (action.durationMinutes > remainingTime) return false
            return graph.prerequisitesOf(actionId).all { it in selected }
        }

        /**
         * Función heurística: combina la eficiencia directa (riesgo / tiempo) con el potencial
         * de los descendientes que esta acción ayuda a desbloquear dentro del tiempo restante.
         */
        fun heuristicScore(actionId: String, selected: Set<String>, remainingTime: Int): Double {
            evaluations++
            val action = actionsById.getValue(actionId)
            val directRatio = action.riskReduction.toDouble() / action.durationMinutes.toDouble()

            val timeAfter = remainingTime - action.durationMinutes
            if (timeAfter <= 0 || downstreamWeight <= 0.0) return directRatio

            var unlockedRisk = 0
            var unlockedTime = 0
            for (descId in descendantsCache.getValue(actionId)) {
                if (descId in selected) continue
                val desc = actionsById.getValue(descId)
                if (desc.durationMinutes <= timeAfter) {
                    unlockedRisk += desc.riskReduction
                    unlockedTime += desc.durationMinutes
                }
            }

            if (unlockedRisk == 0) return directRatio

            val combinedRatio = (action.riskReduction + unlockedRisk).toDouble() /
                (action.durationMinutes + unlockedTime).toDouble()
            return directRatio + downstreamWeight * combinedRatio
        }

        /**
         * Rellena de forma voraz un conjunto [baseSelection] usando acciones disponibles
         * (evitando las excluidas en [forbidden]) hasta que ninguna más quepa en el tiempo restante.
         */
        fun greedyFill(
            baseSelection: Set<String>,
            forbidden: Set<String> = emptySet(),
            recordGreedySteps: Boolean = false
        ): MutableSet<String> {
            val selected = baseSelection.toMutableSet()
            var remainingTime = scenario.maxWindowMinutes - totalTimeOf(selected)

            while (true) {
                var bestCandidate: String? = null
                var bestScore = Double.NEGATIVE_INFINITY

                for (id in topoOrder) {
                    if (id in forbidden) continue
                    if (!isAvailable(id, selected, remainingTime)) continue
                    val score = heuristicScore(id, selected, remainingTime)
                    if (score > bestScore) {
                        bestScore = score
                        bestCandidate = id
                    }
                }

                if (bestCandidate == null) break

                val chosen = actionsById.getValue(bestCandidate)
                selected.add(bestCandidate)
                remainingTime -= chosen.durationMinutes

                if (recordGreedySteps) {
                    record(
                        type = StepType.GREEDY_SELECT,
                        actionId = chosen.id,
                        message = "Voraz selecciona ${chosen.id} (score=${"%.2f".format(bestScore)}, +${chosen.riskReduction} riesgo, ${chosen.durationMinutes} min).",
                        selected = selected,
                        best = selected
                    )
                }
            }

            return selected
        }

        // =========================================================================
        // FASE 1: Construcción Voraz (Greedy con lookahead de dependencias)
        // =========================================================================
        var bestSelection = greedyFill(emptySet(), recordGreedySteps = true)
        val greedyOnlyRisk = totalRiskOf(bestSelection)
        var bestRisk = greedyOnlyRisk
        var bestTime = totalTimeOf(bestSelection)
        var localImprovements = 0

        // =========================================================================
        // FASE 2: Búsqueda Local (Hill Climbing respetando el DAG)
        // =========================================================================
        if (enableLocalSearch) {
            var improved = true
            while (improved) {
                improved = false
                var bestNeighbor: MutableSet<String>? = null
                var bestNeighborRisk = bestRisk
                var bestNeighborTime = bestTime
                var swapDescription = ""
                var swapTargetId: String? = null

                // Vecindario 1: quitar una acción (y sus dependientes seleccionados) y rellenar con el resto
                for (removedId in bestSelection.toList()) {
                    val toRemove = buildSet {
                        add(removedId)
                        for (desc in descendantsCache.getValue(removedId)) {
                            if (desc in bestSelection) add(desc)
                        }
                    }
                    val reduced = bestSelection - toRemove

                    // Probamos a rellenar prohibiendo lo eliminado (para forzar explorar alternativas)
                    val candidate = greedyFill(reduced, forbidden = toRemove, recordGreedySteps = false)
                    val candRisk = totalRiskOf(candidate)
                    val candTime = totalTimeOf(candidate)

                    if (candRisk > bestNeighborRisk || (candRisk == bestNeighborRisk && candTime < bestNeighborTime)) {
                        bestNeighbor = candidate
                        bestNeighborRisk = candRisk
                        bestNeighborTime = candTime
                        val added = candidate - reduced
                        swapTargetId = added.firstOrNull() ?: removedId
                        swapDescription = "Búsqueda local sustituye ${toRemove.joinToString("+")} por ${added.joinToString("+")} " +
                            "($bestRisk -> $candRisk pts, +${candRisk - bestRisk} riesgo)."
                    }
                }

                // Vecindario 2: forzar la inclusión de una acción no seleccionada (junto con sus ancestros)
                // eliminando acciones hoja de menor eficiencia si hace falta para hacerle sitio
                for (targetId in topoOrder) {
                    if (targetId in bestSelection) continue
                    val fullChain = graph.allAncestorsOf(targetId) + targetId
                    val neededChain = fullChain.filterTo(linkedSetOf()) { it !in bestSelection }
                    val chainTime = totalTimeOf(neededChain)
                    if (chainTime > scenario.maxWindowMinutes) continue

                    val candidate = bestSelection.toMutableSet()
                    var currentTime = totalTimeOf(candidate)

                    // Eliminamos acciones hoja (sin dependientes seleccionados) de menor ratio hasta hacer hueco,
                    // protegiendo siempre toda la cadena de ancestros de targetId
                    while (currentTime + chainTime > scenario.maxWindowMinutes) {
                        val leaves = candidate.filter { id ->
                            graph.dependentsOf(id).none { it in candidate } && id !in fullChain
                        }
                        if (leaves.isEmpty()) break
                        val weakestLeaf = leaves.minBy { id ->
                            val a = actionsById.getValue(id)
                            a.riskReduction.toDouble() / a.durationMinutes.toDouble()
                        }
                        candidate.remove(weakestLeaf)
                        currentTime -= actionsById.getValue(weakestLeaf).durationMinutes
                    }

                    if (currentTime + chainTime <= scenario.maxWindowMinutes) {
                        candidate.addAll(neededChain)
                        val filled = greedyFill(candidate, recordGreedySteps = false)
                        val candRisk = totalRiskOf(filled)
                        val candTime = totalTimeOf(filled)

                        if (candRisk > bestNeighborRisk || (candRisk == bestNeighborRisk && candTime < bestNeighborTime)) {
                            bestNeighbor = filled
                            bestNeighborRisk = candRisk
                            bestNeighborTime = candTime
                            swapTargetId = targetId
                            val removed = bestSelection - filled
                            val added = filled - bestSelection
                            swapDescription = "Búsqueda local incorpora cadena ${neededChain.joinToString("+")} " +
                                "(quita ${removed.joinToString("+")}, añade ${added.joinToString("+")}): $bestRisk -> $candRisk pts."
                        }
                    }
                }

                if (bestNeighbor != null) {
                    bestSelection = bestNeighbor
                    bestRisk = bestNeighborRisk
                    bestTime = bestNeighborTime
                    localImprovements++
                    improved = true
                    record(
                        type = StepType.LOCAL_SEARCH_SWAP,
                        actionId = swapTargetId,
                        message = swapDescription,
                        selected = bestSelection,
                        best = bestSelection
                    )
                }
            }
        }

        // Ordenamos el plan final en orden topológico para garantizar ejecución segura
        val orderedPlan: List<HardeningAction> = topoOrder
            .filter { it in bestSelection }
            .map { actionsById.getValue(it) }

        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000.0
        record(
            type = StepType.FINISHED,
            actionId = null,
            message = "Heurística finalizada: $bestRisk pts en $bestTime min " +
                "(Voraz: $greedyOnlyRisk pts, mejoras locales: $localImprovements).",
            selected = bestSelection,
            best = bestSelection
        )

        return PlanResult(
            algorithmName = name,
            selectedActions = orderedPlan,
            totalRiskReduced = bestRisk,
            totalTimeUsed = bestTime,
            maxWindowMinutes = scenario.maxWindowMinutes,
            executionTimeMs = elapsedMs,
            nodesExplored = evaluations,
            localSearchImprovements = localImprovements,
            greedyOnlyRisk = greedyOnlyRisk,
            isProvenOptimal = false,
            steps = steps
        )
    }
}
