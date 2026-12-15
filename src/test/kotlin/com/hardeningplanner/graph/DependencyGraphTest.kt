package com.hardeningplanner.graph

import com.hardeningplanner.domain.HardeningAction
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class DependencyGraphTest {

    private fun action(id: String, deps: List<String> = emptyList()) = HardeningAction(
        id = id,
        name = "Acción $id",
        durationMinutes = 10,
        riskReduction = 20,
        dependencies = deps
    )

    @Test
    fun `construye correctamente el mapa inverso dependents`() {
        // Grafo: A -> B, A -> C, B -> D, C -> D
        val actions = listOf(
            action("A"),
            action("B", listOf("A")),
            action("C", listOf("A")),
            action("D", listOf("B", "C"))
        )

        val graph = DependencyGraph(actions)

        assertEquals(listOf("B", "C"), graph.dependentsOf("A"))
        assertEquals(listOf("D"), graph.dependentsOf("B"))
        assertEquals(listOf("D"), graph.dependentsOf("C"))
        assertEquals(emptyList<String>(), graph.dependentsOf("D"))
    }

    @Test
    fun `kahn devuelve un orden topologico valido sin ciclos`() {
        val actions = listOf(
            action("D", listOf("B", "C")),
            action("B", listOf("A")),
            action("C", listOf("A")),
            action("A")
        )

        val graph = DependencyGraph(actions)
        val result = graph.topologicalSort()

        assertFalse(result.hasCycle, "No debería detectar ciclo en un DAG válido")
        assertEquals(4, result.orderedIds.size)
        assertTrue(result.cycleNodes.isEmpty())

        // Comprobamos que A aparece antes que B y C, y ambos antes que D
        val pos = result.orderedIds.withIndex().associate { it.value to it.index }
        assertTrue(pos["A"]!! < pos["B"]!!)
        assertTrue(pos["A"]!! < pos["C"]!!)
        assertTrue(pos["B"]!! < pos["D"]!!)
        assertTrue(pos["C"]!! < pos["D"]!!)
    }

    @Test
    fun `kahn detecta un ciclo y senala los nodos atascados`() {
        // A no está en el ciclo, pero B <-> C forman un ciclo y D depende de C
        val actions = listOf(
            action("A"),
            action("B", listOf("A", "C")),
            action("C", listOf("B")),
            action("D", listOf("C"))
        )

        val graph = DependencyGraph(actions)
        val result = graph.topologicalSort()

        assertTrue(result.hasCycle, "Debería detectar el ciclo entre B y C")
        assertEquals(listOf("A"), result.orderedIds)
        assertEquals(setOf("B", "C", "D"), result.cycleNodes.toSet())
    }

    @Test
    fun `lanza excepcion si una dependencia no existe`() {
        val actions = listOf(
            action("A", listOf("NO_EXISTE"))
        )

        assertThrows(IllegalArgumentException::class.java) {
            DependencyGraph(actions)
        }
    }
}
