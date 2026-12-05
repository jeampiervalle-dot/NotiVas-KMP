package me.joxquin.notivas.domain.books

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Parámetros de la simulación. Valores iniciales razonables; fáciles de ajustar. */
data class SimulationConfig(
    /** Fuerza de repulsión tipo Coulomb. Más alto = más dispersión. */
    val repulsion: Float = 3600f, // mas alto = mas dispersion
    /** Distancia mínima (evita división por cero / explosiones). */
    val minDistance: Float = 36f, // separacion minima anti-solape
    /** Longitud de reposo del resorte hub->nota / jerarquía. */
    val hubRestLength: Float = 240f, // distancia hub->nota mas holgada
    /** Longitud de reposo del resorte de mención. */
    val mentionRestLength: Float = 160f, // menciones mas separadas
    /** Rigidez del resorte hub/jerarquía. */
    val hubStrength: Float = 0.05f,
    /** Rigidez del resorte de mención (más suave). */
    val mentionStrength: Float = 0.02f,
    /** Gravedad suave hacia el centro. */
    val gravity: Float = 0.012f, // menos gravedad = red mas extendida
    /** Distancia mínima dura entre centros de nodos (anti-solape, independiente de alpha). */
    val minSeparation: Float = 110f,
    /** Amortiguación de velocidad por paso (0.8..0.9). */
    val damping: Float = 0.85f,
    /** Factor de temperatura alpha inicial. */
    val alphaStart: Float = 1f,
    /** Decaimiento de alpha por paso. */
    val alphaDecay: Float = 0.02f,
    /** Umbral para detener. */
    val alphaThreshold: Float = 0.01f,
    /** Paso máximo por frame (estabilidad). */
    val maxStep: Float = 30f,
    /** Masa del hub (se mueve menos). */
    val hubMass: Float = 8f,
    /** Masa de nota. */
    val noteMass: Float = 1f,
    /** Radio de dispersión inicial (nunca círculo/linea). */
    val initialSpread: Float = 400f // nunca circulo/linea; mas separado al empezar
)

/** `note` -> `note`, etc. `isHierarchy`. */
enum class SimEdgeKind { HIERARCHY, MENTION }

data class SimEdge(
    val from: String,
    val to: String,
    val kind: SimEdgeKind
)

class SimNode(
    val id: String,
    val isHub: Boolean,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var mass: Float = 1f,
    var pinned: Boolean = false,
    /** grado (número de conexiones) para tamaño. */
    var degree: Int = 0
)

/**
 * Simulación de fuerzas pura, sin dependencias de Compose. `step()`.
 *
 * - Repulsión entre TODOS los pares (Coulomb `k/dist^2`, `minDistance`).
 * - Resorte (Hooke) por arista hacia `restLength`; hub/jerarquía mayor + más rígido; mención menor + más suave.
 * - Gravedad suave hacia el centro.
 * - Amortiguación `damping`. `alpha` decae; se detiene si `alpha < alphaThreshold`.
 * - Hub más masa (se mueve menos) + empieza en centro. 
 * - Posiciones iniciales aleatorias en radio, **semilla fija derivada del id del libro**; NUNCA círculo/linea.
 *
 * O(n^2); con hasta ~200 nodos aceptable. (Hook para cuadrícula/Barnes-Hut si n>200.)
 * Garantiza **sin NaN/infinito**.
 */
class GraphSimulation(
    val nodeIds: List<String>,
    val edges: List<SimEdge>,
    val hubId: String,
    val width: Float,
    val height: Float,
    val seed: Long,
    val config: SimulationConfig = SimulationConfig()
) {
    // rng ANTES de `nodes` (initNodes usa rng).
    private val rng: Random = Random(seed)

    val nodes: List<SimNode> = initNodes()
    val nodeById: Map<String, SimNode> = nodes.associateBy { it.id }

    var alpha: Float = config.alphaStart
        private set

    val cx: Float get() = width / 2f
    val cy: Float get() = height / 2f

    private fun initNodes(): List<SimNode> {
        val out = ArrayList<SimNode>(nodeIds.size)
        val sortedIds = nodeIds.sorted()
        // grado
        val degree = HashMap<String, Int>()
        for (id in sortedIds) degree[id] = 0
        for (e in edges) {
            if (e.from != e.to) {
                degree[e.from] = (degree[e.from] ?: 0) + 1
                degree[e.to] = (degree[e.to] ?: 0) + 1
            }
        }

        val cx = width / 2f
        val cy = height / 2f
        val spread = config.initialSpread

        for (id in sortedIds) {
            val isHub = id == hubId
            if (isHub) {
                out.add(SimNode(id = id, isHub = true, x = cx, y = cy, mass = config.hubMass, degree = degree[id] ?: 0))
            } else {
                // aleatorio en radio, NUNCA círculo/linea
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val r = sqrt(rng.nextFloat()) * spread
                val x = cx + r * cos(angle)
                val y = cy + r * sin(angle)
                out.add(SimNode(id = id, isHub = false, x = x, y = y, mass = config.noteMass, degree = degree[id] ?: 0))
            }
        }
        return out
    }

    fun pin(id: String, x: Float, y: Float) {
        nodeById[id]?.apply { this.x = x; this.y = y; this.vx = 0f; this.vy = 0f; this.pinned = true }
    }

    fun dragTo(id: String, x: Float, y: Float) {
        nodeById[id]?.apply { this.x = x; this.y = y; this.vx = 0f; this.vy = 0f }
    }

    fun release(id: String) {
        nodeById[id]?.pinned = false
    }

    /** Sube `alpha` (re-activar). */
    fun reheat(amount: Float = 0.6f) {
        alpha = max(alpha, amount).coerceAtMost(config.alphaStart)
    }

    /** Un paso de simulación. */
    fun step(dt: Float = 1f) {
        val n = nodes.size
        if (n <= 1) { alpha *= (1f - config.alphaDecay); return }

        // buffers de fuerza
        val fx = FloatArray(n)
        val fy = FloatArray(n)

        val list = nodes // lista estable
        val idx = HashMap<String, Int>(n * 2)
        for (i in list.indices) idx[list[i].id] = i

        // ---- repulsión todos los pares ----
        val k = config.repulsion
        for (i in 0 until n) {
            val a = list[i]
            for (j in i + 1 until n) {
                val b = list[j]
                var dx = a.x - b.x
                var dy = a.y - b.y
                var d2 = dx * dx + dy * dy
                if (d2 < config.minDistance * config.minDistance) {
                    // desempate determinista
                    dx = config.minDistance * ((i - j) % 3).let { if (it == 0) 1 else it }
                    dy = config.minDistance * ((i + j) % 3).let { if (it == 0) 1 else it }
                    d2 = dx * dx + dy * dy + 0.0001f
                }
                val dist = sqrt(d2).coerceAtLeast(config.minDistance)
                val force = k / (dist * dist)
                val ux = dx / dist
                val uy = dy / dist
                fx[i] += ux * force
                fy[i] += uy * force
                fx[j] -= ux * force
                fy[j] -= uy * force
            }
        }

        // ---- resortes ----
        for (e in edges) {
            if (e.from == e.to) continue
            val ai = idx[e.from] ?: continue
            val bi = idx[e.to] ?: continue
            val a = list[ai]; val b = list[bi]
            var dx = a.x - b.x
            var dy = a.y - b.y
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(config.minDistance)
            val rest = if (e.kind == SimEdgeKind.MENTION) config.mentionRestLength else config.hubRestLength
            val strength = if (e.kind == SimEdgeKind.MENTION) config.mentionStrength else config.hubStrength
            // Hooke: F = -strength * (dist - rest)
            val force = strength * (dist - rest)
            val ux = dx / dist
            val uy = dy / dist
            // atraer si dist>rest
            fx[ai] -= ux * force
            fy[ai] -= uy * force
            fx[bi] += ux * force
            fy[bi] += uy * force
        }

        // ---- gravedad hacia centro ----
        val g = config.gravity
        for (i in 0 until n) {
            val a = list[i]
            fx[i] += (cx - a.x) * g
            fy[i] += (cy - a.y) * g
        }

        // ---- integrar ----
        val alphaNow = alpha
        for (i in 0 until n) {
            val a = list[i]
            if (a.pinned) continue
            val mass = a.mass.coerceAtLeast(0.01f)
            var nvx = (a.vx + (fx[i] / mass) * dt * alphaNow) * config.damping
            var nvy = (a.vy + (fy[i] / mass) * dt * alphaNow) * config.damping
            // limitar paso
            val speed = sqrt(nvx * nvx + nvy * nvy)
            if (speed > config.maxStep) {
                val s = config.maxStep / speed
                nvx *= s; nvy *= s
            }
            a.vx = nvx
            a.vy = nvy
            a.x += nvx * dt
            a.y += nvy * dt
            // sanitizar NaN/inf
            if (a.x.isNaN() || a.x.isInfinite()) a.x = cx
            if (a.y.isNaN() || a.y.isInfinite()) a.y = cy
            if (a.vx.isNaN() || a.vx.isInfinite()) a.vx = 0f
            if (a.vy.isNaN() || a.vy.isInfinite()) a.vy = 0f
        }

        // ---- separación dura anti-solape (independiente de alpha) ----
        // Garantiza que los nodos nunca queden pegados aunque la simulación se enfríe.
        val sep = config.minSeparation
        if (sep > 0f) {
            for (i in 0 until n) {
                val a = list[i]
                for (j in i + 1 until n) {
                    val b = list[j]
                    var dx = a.x - b.x
                    var dy = a.y - b.y
                    var d2 = dx * dx + dy * dy
                    if (d2 >= sep * sep) continue
                    var d = sqrt(d2)
                    if (d < 0.0001f) {
                        dx = sep * ((i - j) % 3).let { if (it == 0) 1 else it }
                        dy = sep * ((i + j) % 3).let { if (it == 0) 1 else it }
                        d = sqrt(dx * dx + dy * dy)
                    }
                    val ux = dx / d
                    val uy = dy / d
                    val overlap = sep - d
                    // reparto ponderado por masa inversa; los nodos fijados (arrastre) no se mueven
                    val invA = if (a.pinned) 0f else 1f / a.mass.coerceAtLeast(0.01f)
                    val invB = if (b.pinned) 0f else 1f / b.mass.coerceAtLeast(0.01f)
                    val invSum = invA + invB
                    if (invSum <= 0f) continue
                    val shareA = invA / invSum
                    val shareB = invB / invSum
                    a.x += ux * overlap * shareA
                    a.y += uy * overlap * shareA
                    b.x -= ux * overlap * shareB
                    b.y -= uy * overlap * shareB
                }
            }
        }

        // ---- alpha decae ----
        alpha = (alpha * (1f - config.alphaDecay * dt)).coerceIn(0f, config.alphaStart)
    }

    fun isSettled(): Boolean = alpha <= config.alphaThreshold

    /** Semilla determinista derivada del id del libro. */
    companion object {
        fun seedForBook(bookId: String): Long {
            // hash estable determinista (no `hashCode` de plataforma-dependiente semántica; ok)
            var h = 1125899906842597L
            for (c in bookId) h = 31L * h + c.code
            // mezcla
            h = h xor (h ushr 32)
            return h
        }
    }
}
