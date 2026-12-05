package me.joxquin.notivas.domain.books

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GraphSimulationTest {

    private fun sim(
        ids: List<String>,
        edges: List<SimEdge> = emptyList(),
        hub: String = "book",
        seed: Long = 42L,
        config: SimulationConfig = SimulationConfig()
    ) = GraphSimulation(ids, edges, hub, 800f, 600f, seed, config)

    @Test
    fun sameSeedSamePositionsAfterNSteps() {
        val ids = listOf("book") + (1..10).map { "n$it" }
        val edges = (1..10).map { SimEdge("book", "n$it", SimEdgeKind.HIERARCHY) } +
            listOf(SimEdge("n1", "n2", SimEdgeKind.MENTION), SimEdge("n2", "n3", SimEdgeKind.MENTION))
        val a = sim(ids, edges, seed = 1234L)
        val b = sim(ids, edges, seed = 1234L)
        repeat(50) { a.step(); b.step() }
        assertEquals(a.nodes.size, b.nodes.size)
        for (i in a.nodes.indices) {
            assertEquals(a.nodes[i].x, b.nodes[i].x, 0.0001f)
            assertEquals(a.nodes[i].y, b.nodes[i].y, 0.0001f)
            assertEquals(a.nodes[i].id, b.nodes[i].id)
        }
        // semilla distinta -> (casi seguro) posiciones distintas
        val c = sim(ids, edges, seed = 999L)
        repeat(50) { c.step() }
        val anyDiff = a.nodes.zip(c.nodes).any { (x, y) -> kotlin.math.abs(x.x - y.x) > 0.001f }
        assertTrue(anyDiff)
    }

    @Test
    fun seedDerivedFromBookIdStable() {
        assertEquals(GraphSimulation.seedForBook("book-1"), GraphSimulation.seedForBook("book-1"))
        assertTrue(GraphSimulation.seedForBook("book-1") != GraphSimulation.seedForBook("book-2"))
    }

    @Test
    fun convergesAlphaBelowThreshold() {
        val ids = listOf("book", "n1", "n2", "n3")
        val edges = listOf(SimEdge("book", "n1", SimEdgeKind.HIERARCHY), SimEdge("n1", "n2", SimEdgeKind.MENTION))
        val s = sim(ids, edges)
        var iterations = 0
        while (!s.isSettled() && iterations < 5000) { s.step(); iterations++ }
        assertTrue(s.alpha <= s.config.alphaThreshold)
        assertTrue(s.isSettled())
    }

    @Test
    fun noNaNOrInfinity() {
        val ids = listOf("book", "n1", "n2", "n3", "n4")
        // nodos solapados al inicio para forzar distancia ~0
        val s = GraphSimulation(ids, listOf(SimEdge("n1", "n2", SimEdgeKind.MENTION)), "book", 800f, 600f, 7L, SimulationConfig(minDistance = 0.5f))
        repeat(200) { s.step() }
        for (n in s.nodes) {
            assertFalse(n.x.isNaN()); assertFalse(n.y.isNaN())
            assertFalse(n.x.isInfinite()); assertFalse(n.y.isInfinite())
            assertFalse(n.vx.isNaN()); assertFalse(n.vy.isNaN())
            assertFalse(n.vx.isInfinite()); assertFalse(n.vy.isInfinite())
        }
    }

    @Test
    fun emptyAndSingleNode() {
        val empty = sim(emptyList())
        empty.step()
        assertEquals(0, empty.nodes.size)

        val single = sim(listOf("book"))
        single.step(); single.step()
        assertEquals(1, single.nodes.size)
        assertFalse(single.nodes[0].x.isNaN())
        // hub empieza en centro
        assertEquals(400f, single.nodes[0].x, 0.0001f)
        assertEquals(300f, single.nodes[0].y, 0.0001f)
    }

    @Test
    fun hubStartsAtCenterAndHasMoreMass() {
        val s = sim(listOf("book", "n1"))
        val hub = s.nodeById["book"]!!
        assertTrue(hub.isHub)
        assertEquals(400f, hub.x, 0.0001f)
        assertEquals(300f, hub.y, 0.0001f)
        assertTrue(hub.mass > s.nodeById["n1"]!!.mass)
    }

    @Test
    fun initialPositionsNotCircleOrLine() {
        val ids = listOf("book") + (1..15).map { "n$it" }
        val s = sim(ids, emptyList(), seed = 5L)
        val notes = s.nodes.filter { !it.isHub }
        // no todos a la misma y (no linea) ni mismo radio (no circulo)
        val ys = notes.map { it.y }.toSet()
        assertTrue(ys.size > 1)
        val radii = notes.map { kotlin.math.sqrt((it.x - 400f) * (it.x - 400f) + (it.y - 300f) * (it.y - 300f)) }
        assertTrue(radii.toSet().size > 1)
    }

    @Test
    fun nodesNeverCloserThanMinSeparation() {
        val ids = listOf("book") + (1..10).map { "n$it" }
        val edges = (1..10).map { SimEdge("book", "n$it", SimEdgeKind.HIERARCHY) } +
            listOf(
                SimEdge("n1", "n2", SimEdgeKind.MENTION),
                SimEdge("n2", "n3", SimEdgeKind.MENTION),
                SimEdge("n4", "n5", SimEdgeKind.MENTION),
                SimEdge("n6", "n7", SimEdgeKind.MENTION),
                SimEdge("n8", "n9", SimEdgeKind.MENTION)
            )
        val s = sim(ids, edges)
        var iterations = 0
        while (!s.isSettled() && iterations < 5000) { s.step(); iterations++ }
        val sep = s.config.minSeparation
        for (i in s.nodes.indices) {
            for (j in i + 1 until s.nodes.size) {
                val a = s.nodes[i]
                val b = s.nodes[j]
                val dx = a.x - b.x
                val dy = a.y - b.y
                val d = kotlin.math.sqrt(dx * dx + dy * dy)
                assertTrue(d >= sep - 1f, "nodos $i y $j demasiado cerca: $d < $sep")
            }
        }
    }
}
