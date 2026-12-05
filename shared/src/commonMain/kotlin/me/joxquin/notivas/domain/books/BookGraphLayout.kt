package me.joxquin.notivas.domain.books

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Posición 2D en píxeles. */
data class GraphPoint(val x: Float, val y: Float)

/**
 * Layout **force-directed determinista** estilo Obsidian (sin azar; "semilla fija" trivial; iteraciones fijas).
 *
 * - Repulsión entre TODOS los nodos.
 * - Atracción en aristas (jerarquía + mención).
 * - Centrado hacia el hub.
 * - Hub anclado en el centro.
 * - Inicialización circular determinista por id.
 * Estable entre aperturas.
 */
fun layoutGraph(
    graph: BookGraph,
    width: Float,
    height: Float,
    nodeRadius: Float = 14f,
    iterations: Int = 140
): Map<String, GraphPoint> {
    val cx = width / 2f
    val cy = height / 2f
    val nodes = graph.nodes
    val n = nodes.size
    val result = LinkedHashMap<String, GraphPoint>()
    if (n == 0) return result

    val hubId = graph.hub.id

    // ---- inicialización circular determinista ----
    val margin = nodeRadius * 4f + 24f
    val initRadius = (min(width, height) / 2f - margin).coerceAtLeast(nodeRadius * 2f)
    val noteNodes = nodes.filter { it.id != hubId }
    val step = if (noteNodes.isEmpty()) 0.0 else (2.0 * PI / noteNodes.size)
    val baseAngle = -PI / 2.0

    result[hubId] = GraphPoint(cx, cy)
    for (i in noteNodes.indices) {
        val angle = baseAngle + i * step
        result[noteNodes[i].id] = GraphPoint(
            cx + (initRadius * cos(angle)).toFloat(),
            cy + (initRadius * sin(angle)).toFloat()
        )
    }

    // ---- grado por nodo (para tamaño + orden determinista) ----
    val ids = nodes.map { it.id } // ya ordenados hub + notas por id
    val idIndex = ids.withIndex().associate { (i, id) -> id to i }

    // buffers
    val px = FloatArray(n) { result[ids[it]]!!.x }
    val py = FloatArray(n) { result[ids[it]]!!.y }

    // aristas como pares de índices
    val edgePairs = ArrayList<IntArray>(graph.edges.size)
    for (e in graph.edges) {
        val a = idIndex[e.from] ?: continue
        val b = idIndex[e.to] ?: continue
        if (a == b) continue
        edgePairs.add(intArrayOf(a, b))
    }

    val area = width * height
    val k = sqrt(area / n.coerceAtLeast(1)).coerceAtLeast(nodeRadius * 2f) // distancia ideal
    val hubIndex = idIndex[hubId] ?: -1

    // fuerzas
    val dispX = FloatArray(n)
    val dispY = FloatArray(n)

    val startTemp = (min(width, height) / 10f).coerceAtLeast(1f)
    val endTemp = 0.5f

    for (iter in 0 until iterations) {
        val t = iter.toFloat() / iterations.coerceAtLeast(1)
        val temp = startTemp + (endTemp - startTemp) * t

        dispX.fill(0f)
        dispY.fill(0f)

        // repulsión (todos los pares)
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                var dx = px[i] - px[j]
                var dy = py[i] - py[j]
                var distSq = dx * dx + dy * dy
                if (distSq < 0.01f) {
                    // desempate determinista
                    dx = 0.01f * ((i - j) % 3)
                    dy = 0.01f * ((i + j) % 3)
                    distSq = dx * dx + dy * dy + 0.0001f
                }
                val dist = sqrt(distSq)
                val force = (k * k) / dist
                val fx = dx / dist * force
                val fy = dy / dist * force
                dispX[i] += fx; dispY[i] += fy
                dispX[j] -= fx; dispY[j] -= fy
            }
        }

        // atracción en aristas
        for (e in edgePairs) {
            val a = e[0]; val b = e[1]
            val dx = px[a] - px[b]
            val dy = py[a] - py[b]
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
            val force = (dist * dist) / k
            val fx = dx / dist * force
            val fy = dy / dist * force
            dispX[a] -= fx; dispY[a] -= fy
            dispX[b] += fx; dispY[b] += fy
        }

        // centrado hacia el hub + hub anclado en centro
        val hubCenterStrength = 0.08f
        for (i in 0 until n) {
            if (i == hubIndex) continue
            // hacia centro del canvas
            dispX[i] += (cx - px[i]) * 0.01f
            dispY[i] += (cy - py[i]) * 0.01f
            // hacia hub
            if (hubIndex >= 0) {
                dispX[i] += (px[hubIndex] - px[i]) * hubCenterStrength
                dispY[i] += (py[hubIndex] - py[i]) * hubCenterStrength
            }
        }

        // aplicar con temperatura, limitar paso; hub fijo en centro
        for (i in 0 until n) {
            if (i == hubIndex) {
                px[i] = cx; py[i] = cy; continue
            }
            val dx = dispX[i]; val dy = dispY[i]
            val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.01f)
            val limited = min(len, temp)
            px[i] += dx / len * limited
            py[i] += dy / len * limited
            // mantener dentro de márgenes
            px[i] = px[i].coerceIn(margin, max(margin, width - margin))
            py[i] = py[i].coerceIn(margin, max(margin, height - margin))
        }
    }

    for (i in ids.indices) {
        result[ids[i]] = GraphPoint(px[i], py[i])
    }
    return result
}

/** Grado (número de conexiones, jerarquía + mención, contando ambas puntas) por id. */
fun nodeDegrees(graph: BookGraph): Map<String, Int> {
    val deg = HashMap<String, Int>()
    for (n in graph.nodes) deg[n.id] = 0
    for (e in graph.edges) {
        deg[e.from] = (deg[e.from] ?: 0) + 1
        deg[e.to] = (deg[e.to] ?: 0) + 1
    }
    return deg
}

/**
 * Layout **jerárquico de árbol** determinista (estilo árbol, NO lineal). NO es árbol binario: N-ario.
 * Árbol N-ario por `PARENT`; raíz = hub; `HUB` notas sin padre cuelgan del hub.
 * Hub arriba; hijas en niveles; `subtreeWidth`; orden por id; sin azar.
 */
fun layoutTree(
    graph: BookGraph,
    width: Float,
    height: Float,
    nodeRadius: Float = 14f,
    horizontalSpacing: Float = 28f,
    verticalSpacing: Float = 90f
): Map<String, GraphPoint> {
    val result = LinkedHashMap<String, GraphPoint>()
    val hubId = graph.hub.id
    val noteIds = graph.nodes.filter { it.id != hubId }.map { it.id }.sorted()
    if (noteIds.isEmpty()) {
        result[hubId] = GraphPoint(width / 2f, height / 2f)
        return result
    }

    // children map (jerarquía real) + raíz
    val children = HashMap<String, MutableList<String>>()
    val parentOf = HashMap<String, String?>()
    children[hubId] = mutableListOf()
    for (id in noteIds) children[id] = mutableListOf()
    for (e in graph.edges) {
        if (e.type == BookGraphEdgeType.PARENT) {
            children[e.from]?.add(e.to)
            parentOf[e.to] = e.from
        }
    }
    // notas sin padre cuelgan del hub
    for (id in noteIds) {
        if (parentOf[id] == null) children[hubId]?.add(id)
    }
    // orden determinista
    children.values.forEach { it.sort() }

    val visited = HashSet<String>()

    // ancho de subárbol (robusto ante ciclos; no infinito)
    fun subtreeWidth(id: String, seen: Set<String> = emptySet()): Float {
        if (id in seen) return (nodeRadius * 2f + horizontalSpacing)
        val kids = children[id].orEmpty()
        if (kids.isEmpty()) return (nodeRadius * 2f + horizontalSpacing)
        val nextSeen = seen + id
        return kids.sumOf { subtreeWidth(it, nextSeen).toDouble() }.toFloat()
    }

    // asignación recursiva: x por leaf, y por profundidad
    fun assign(id: String, left: Float, depth: Float, out: MutableMap<String, GraphPoint>) {
        if (!visited.add(id)) return
        val kids = children[id].orEmpty().filter { it !in visited }
        val myWidth = subtreeWidth(id)
        val centerX = left + myWidth / 2f
        val y = depth
        out[id] = GraphPoint(centerX, y)
        if (kids.isEmpty()) return
        var childLeft = left
        for (k in kids) {
            val w = subtreeWidth(k)
            assign(k, childLeft, y + verticalSpacing, out)
            childLeft += w
        }
    }

    val totalWidth = subtreeWidth(hubId).coerceAtLeast(width)
    val raw = LinkedHashMap<String, GraphPoint>()
    assign(hubId, 0f, 0f, raw)

    // escalar/centrar al canvas, hub arriba con margen
    val usedWidth = raw.values.maxOfOrNull { it.x } ?: totalWidth
    val usedHeight = raw.values.maxOfOrNull { it.y } ?: verticalSpacing
    val scaleX = if (usedWidth > 0f) (width - nodeRadius * 4f).coerceAtLeast(width / 2f) / usedWidth.coerceAtLeast(1f) else 1f
    val scaleY = if (usedHeight > 0f) (height - nodeRadius * 4f - verticalSpacing).coerceAtLeast(height / 2f) / usedHeight.coerceAtLeast(1f) else 1f
    val scale = kotlin.math.min(scaleX, scaleY).coerceIn(0.4f, 1.5f)
    val topMargin = nodeRadius * 3f

    val minX = raw.values.minOfOrNull { it.x } ?: 0f
    val contentW = ((raw.values.maxOfOrNull { it.x } ?: 0f) - minX)
    val xOffset = (width - contentW * scale) / 2f - minX * scale

    for ((id, p) in raw) {
        result[id] = GraphPoint(x = p.x * scale + xOffset, y = p.y * scale + topMargin)
    }
    return result
}
