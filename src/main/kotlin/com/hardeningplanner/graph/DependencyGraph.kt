package com.hardeningplanner.graph

import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.TopologicalOrderResult

/**
 * Grafo Dirigido Acíclico (DAG) que modela las dependencias técnicas entre acciones de hardening.
 *
 * Representación elegida: Listas de adyacencia con Map (espacio O(V + E), consultas O(1)).
 * - [prerequisites]: para cada acción, qué acciones necesita ANTES.
 * - [dependents]:    para cada acción, qué acciones DESBLOQUEA después.
 */
class DependencyGraph(actions: List<HardeningAction>) {

    /** Acceso O(1) a cada acción por su ID, conservando el orden de inserción. */
    val actionsById: Map<String, HardeningAction> = actions.associateBy { it.id }

    /**
     * Mapa: idAccion -> lista de IDs que deben completarse ANTES que idAccion.
     */
    val prerequisites: Map<String, List<String>>

    /**
     * Mapa inverso: idAccion -> lista de IDs que dependen de idAccion (a quién desbloquea).
     */
    val dependents: Map<String, List<String>>

    init {
        require(actionsById.size == actions.size) {
            "Hay acciones con IDs duplicados en el escenario."
        }

        // Validamos que todas las dependencias existan en el escenario y no haya auto-dependencias
        for (action in actions) {
            for (depId in action.dependencies) {
                require(depId in actionsById) {
                    "La acción '${action.id}' depende de '$depId', que no existe en el escenario."
                }
            }
        }

        prerequisites = actions.associate { it.id to it.dependencies }

        // Precalculamos el mapa inverso (a quién desbloquea cada acción) una sola vez en O(V + E)
        dependents = buildDependentsMap(actions)
    }

    /**
     * Construye el mapa inverso: para cada acción, lista las acciones que dependen de ella.
     * Coste: O(V + E), donde V = número de acciones y E = número de dependencias.
     */
    private fun buildDependentsMap(actions: List<HardeningAction>): Map<String, List<String>> {
        val map = mutableMapOf<String, MutableList<String>>()
        // 1. Inicializamos una lista vacía para cada acción (incluidas las que no desbloquean a nadie)
        for (action in actions) {
            map[action.id] = mutableListOf()
        }
        // 2. Invertimos cada flecha: si `action` depende de `depId`, entonces `depId` desbloquea a `action`
        for (action in actions) {
            for (depId in action.dependencies) {
                map[depId]?.add(action.id)
            }
        }
        return map
    }

    /**
     * Calcula el orden topológico del grafo usando el Algoritmo de Kahn (coste O(V + E)).
     * También detecta si existe algún ciclo (dependencia circular).
     */
    fun topologicalSort(): TopologicalOrderResult {
        // Paso 1: calcular el grado de entrada (inDegree) de cada acción = nº de requisitos previos
        val inDegree = mutableMapOf<String, Int>()
        for ((id, reqs) in prerequisites) {
            inDegree[id] = reqs.size
        }

        // Paso 2: meter en la cola FIFO (ArrayDeque, O(1) en ambos extremos) las acciones sin requisitos
        val queue = ArrayDeque<String>()
        for ((id, degree) in inDegree) {
            if (degree == 0) {
                queue.addLast(id)
            }
        }

        // Paso 3: procesar la cola liberando dependencias sucesivas
        val ordered = mutableListOf<String>()
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            ordered.add(current)

            for (next in dependents[current].orEmpty()) {
                val updatedDegree = inDegree.getValue(next) - 1
                inDegree[next] = updatedDegree
                if (updatedDegree == 0) {
                    queue.addLast(next)
                }
            }
        }

        // Paso 4: si no se han procesado todos los nodos, existe al menos un ciclo
        return if (ordered.size == actionsById.size) {
            TopologicalOrderResult(orderedIds = ordered, hasCycle = false)
        } else {
            val stuckNodes = inDegree.filterValues { it > 0 }.keys.toList()
            TopologicalOrderResult(orderedIds = ordered, hasCycle = true, cycleNodes = stuckNodes)
        }
    }

    /**
     * Calcula el nivel topológico (profundidad) de cada acción para posicionar el DAG visualmente.
     * Nivel 0 = sin dependencias; nivel k = 1 + max(nivel de sus requisitos).
     */
    fun computeLevels(topologicalOrder: List<String>): Map<String, Int> {
        val levels = mutableMapOf<String, Int>()
        for (id in topologicalOrder) {
            val reqs = prerequisitesOf(id)
            levels[id] = if (reqs.isEmpty()) {
                0
            } else {
                reqs.maxOf { levels[it] ?: 0 } + 1
            }
        }
        return levels
    }

    /**
     * Devuelve todos los descendientes (directos e indirectos) que dependen de [actionId] usando BFS.
     */
    fun allDescendantsOf(actionId: String): Set<String> {
        val visited = linkedSetOf<String>()
        val queue = ArrayDeque<String>()
        for (dep in dependentsOf(actionId)) {
            if (visited.add(dep)) queue.addLast(dep)
        }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (next in dependentsOf(current)) {
                if (visited.add(next)) queue.addLast(next)
            }
        }
        return visited
    }

    /**
     * Devuelve todos los ancestros (requisitos directos e indirectos) de [actionId] usando BFS.
     */
    fun allAncestorsOf(actionId: String): Set<String> {
        val visited = linkedSetOf<String>()
        val queue = ArrayDeque<String>()
        for (req in prerequisitesOf(actionId)) {
            if (visited.add(req)) queue.addLast(req)
        }
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (req in prerequisitesOf(current)) {
                if (visited.add(req)) queue.addLast(req)
            }
        }
        return visited
    }

    /** Devuelve los requisitos directos de una acción en O(1). */
    fun prerequisitesOf(actionId: String): List<String> =
        prerequisites[actionId].orEmpty()

    /** Devuelve las acciones que dependen directamente de esta acción en O(1). */
    fun dependentsOf(actionId: String): List<String> =
        dependents[actionId].orEmpty()
}
