package com.hardeningplanner.domain

import kotlinx.serialization.Serializable

/**
 * Severidad de la vulnerabilidad o medida de hardening.
 */
@Serializable
enum class Severity {
    LOW, MEDIUM, HIGH, CRITICAL
}

/**
 * Categoría del activo sobre el que se aplica la acción.
 */
@Serializable
enum class AssetCategory {
    OS, NETWORK, DATABASE, WEB_SERVICE, AUTH, CONTAINER
}

/**
 * Representa una acción de hardening o remediación de vulnerabilidad.
 *
 * @property id Identificador único (ej. "A1", "PATCH_OPENSSL").
 * @property name Nombre legible de la acción.
 * @property asset Nombre del servidor, servicio o componente afectado.
 * @property category Tipo de activo.
 * @property severity Gravedad de la vulnerabilidad que corrige.
 * @property durationMinutes Minutos de ventana de mantenimiento que consume.
 * @property riskReduction Puntos de riesgo que elimina al aplicarse.
 * @property dependencies Lista de IDs de acciones que DEBEN completarse antes que esta.
 */
@Serializable
data class HardeningAction(
    val id: String,
    val name: String,
    val asset: String = "General",
    val category: AssetCategory = AssetCategory.OS,
    val severity: Severity = Severity.MEDIUM,
    val durationMinutes: Int,
    val riskReduction: Int,
    val dependencies: List<String> = emptyList()
) {
    init {
        require(id.isNotBlank()) { "El id de la acción no puede estar vacío." }
        require(durationMinutes > 0) { "La duración de '$id' debe ser mayor que 0." }
        require(riskReduction >= 0) { "El riesgo de '$id' no puede ser negativo." }
    }
}

/**
 * Escenario completo: inventario de acciones y tiempo máximo disponible.
 */
@Serializable
data class HardeningScenario(
    val name: String,
    val description: String = "",
    val maxWindowMinutes: Int,
    val actions: List<HardeningAction>
) {
    init {
        require(maxWindowMinutes >= 0) { "La ventana de mantenimiento no puede ser negativa." }
    }

    /** Riesgo total mitigable si se pudieran aplicar todas las acciones sin límite de tiempo. */
    val totalPossibleRisk: Int
        get() = actions.sumOf { it.riskReduction }

    /** Tiempo total necesario para aplicar todas las acciones del escenario. */
    val totalRequiredMinutes: Int
        get() = actions.sumOf { it.durationMinutes }
}

/**
 * Resultado de la ordenación topológica (algoritmo de Kahn).
 * - Si [hasCycle] es false, [orderedIds] contiene un orden válido de ejecución.
 * - Si [hasCycle] es true, [cycleNodes] contiene los IDs atascados por dependencias circulares.
 */
data class TopologicalOrderResult(
    val orderedIds: List<String>,
    val hasCycle: Boolean,
    val cycleNodes: List<String> = emptyList()
)

/**
 * Tipo de decisión registrada durante la ejecución de un algoritmo (para visualización paso a paso).
 */
enum class StepType {
    EVALUATE,
    INCLUDE,
    EXCLUDE,
    PRUNE_CONSTRAINT,
    PRUNE_BOUND,
    NEW_BEST,
    GREEDY_SELECT,
    LOCAL_SEARCH_SWAP,
    FINISHED
}

/**
 * Instantánea de una decisión tomada por un algoritmo para reproducirla en el visualizador paso a paso.
 */
data class AlgorithmStep(
    val stepNumber: Int,
    val type: StepType,
    val actionId: String?,
    val message: String,
    val selectedIds: Set<String>,
    val bestIds: Set<String>,
    val currentTime: Int,
    val currentRisk: Int,
    val bestRisk: Int
)

/**
 * Resultado completo producido por cualquier solver (Exacto, Voraz o Heurística completa).
 */
data class PlanResult(
    val algorithmName: String,
    val selectedActions: List<HardeningAction>,
    val totalRiskReduced: Int,
    val totalTimeUsed: Int,
    val maxWindowMinutes: Int,
    val executionTimeMs: Double,
    val nodesExplored: Long,
    val branchesPruned: Long = 0L,
    val localSearchImprovements: Int = 0,
    val greedyOnlyRisk: Int? = null,
    val isProvenOptimal: Boolean,
    val timedOut: Boolean = false,
    val steps: List<AlgorithmStep> = emptyList()
) {
    val selectedIds: Set<String>
        get() = selectedActions.mapTo(linkedSetOf()) { it.id }
}

/**
 * Informe comparativo entre el algoritmo exacto y la heurística sobre el mismo escenario.
 */
data class ComparisonReport(
    val scenarioName: String,
    val actionCount: Int,
    val maxWindowMinutes: Int,
    val totalScenarioRisk: Int,
    val exactResult: PlanResult,
    val heuristicResult: PlanResult
) {
    /**
     * Porcentaje de riesgo conseguido por la heurística frente al exacto.
     * Si el exacto no obtuvo riesgo > 0, devuelve 100.0.
     */
    val heuristicQualityPercent: Double
        get() = if (exactResult.totalRiskReduced == 0) {
            100.0
        } else {
            (heuristicResult.totalRiskReduced.toDouble() / exactResult.totalRiskReduced.toDouble()) * 100.0
        }

    /** Aceleración (cuántas veces más rápida es la heurística frente al exacto). */
    val speedupFactor: Double
        get() = if (heuristicResult.executionTimeMs <= 0.0001) {
            exactResult.executionTimeMs / 0.0001
        } else {
            exactResult.executionTimeMs / heuristicResult.executionTimeMs
        }
}
