package me.joxquin.notivas.ui.libros

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.joxquin.notivas.data.local.AppThemeStyle
import me.joxquin.notivas.domain.books.BookGraph
import me.joxquin.notivas.domain.books.BookGraphEdgeType
import me.joxquin.notivas.domain.books.GraphSimulation
import me.joxquin.notivas.domain.books.SimEdge
import me.joxquin.notivas.domain.books.SimEdgeKind
import me.joxquin.notivas.domain.books.SimNode
import me.joxquin.notivas.domain.books.GraphPoint
import me.joxquin.notivas.domain.books.BookGraphNodeKind
import me.joxquin.notivas.domain.books.MAX_NOTES_FOR_SCAN
import me.joxquin.notivas.domain.books.layoutGraph
import me.joxquin.notivas.domain.books.layoutTree
import me.joxquin.notivas.domain.books.nodeDegrees
import me.joxquin.notivas.shared.resources.Res
import me.joxquin.notivas.shared.resources.back
import me.joxquin.notivas.shared.resources.graph_empty
import me.joxquin.notivas.shared.resources.graph_title
import me.joxquin.notivas.shared.resources.graph_warning_many
import me.joxquin.notivas.ui.components.BackHandler
import me.joxquin.notivas.ui.components.miuix.BackNavigationIcon
import me.joxquin.notivas.ui.components.miuix.MiuixBlurredBar
import me.joxquin.notivas.ui.components.miuix.MiuixPageTopAppBar
import me.joxquin.notivas.ui.components.miuix.miuixBackdropModifier
import me.joxquin.notivas.ui.components.miuix.miuixPageContentPadding
import me.joxquin.notivas.ui.components.miuix.rememberMiuixBlurBackdrop
import org.jetbrains.compose.resources.stringResource
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Pantalla 4 — Grafo del libro. Generado automáticamente; zoom/drag; tap en nota abre Nota. */
@Composable
fun BookGraphScreen(
    bookId: String,
    viewModel: BookGraphViewModel,
    themeStyle: AppThemeStyle,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = false, onBack = onBack)
    LaunchedEffect(bookId) { viewModel.selectBook(bookId) }

    val state by viewModel.state.collectAsState()
    val graph = state.graph
    val title = stringResource(Res.string.graph_title)
    val emptyLabel = stringResource(Res.string.graph_empty)
    val warningLabel = stringResource(Res.string.graph_warning_many, MAX_NOTES_FOR_SCAN)
    val isMiuix = themeStyle == AppThemeStyle.MIUIX

    // Colores leídos de los tokens del tema FUERA del lambda de dibujo. Sin hex.
    val hubColor: Color
    val noteColor: Color
    val noteBorderColor: Color
    val edgeHubColor: Color
    val edgeMentionColor: Color
    val labelColor: Color
    val hubLabelColor: Color
    val warningColor: Color
    if (isMiuix) {
        hubColor = MiuixTheme.colorScheme.primary
        noteColor = MiuixTheme.colorScheme.surfaceContainerHighest
        noteBorderColor = MiuixTheme.colorScheme.outline
        edgeHubColor = MiuixTheme.colorScheme.outline
        edgeMentionColor = MiuixTheme.colorScheme.primary
        labelColor = MiuixTheme.colorScheme.onSurface
        hubLabelColor = MiuixTheme.colorScheme.primary
        warningColor = MiuixTheme.colorScheme.error
    } else {
        hubColor = MaterialTheme.colorScheme.primary
        noteColor = MaterialTheme.colorScheme.surfaceContainerHighest
        noteBorderColor = MaterialTheme.colorScheme.outline
        edgeHubColor = MaterialTheme.colorScheme.outline
        edgeMentionColor = MaterialTheme.colorScheme.primary
        labelColor = MaterialTheme.colorScheme.onSurface
        hubLabelColor = MaterialTheme.colorScheme.primary
        warningColor = MaterialTheme.colorScheme.error
    }

    val backdrop = rememberMiuixBlurBackdrop()
    val scrollBehavior = MiuixScrollBehavior()

    val content: @Composable () -> Unit = {
        val notesOnly = graph?.nodes?.filter { it.kind == BookGraphNodeKind.NOTE }.orEmpty()
        when {
            graph == null || state.loading -> {
                // cargando
            }
            notesOnly.isEmpty() -> {
                if (isMiuix) MiuixText(text = emptyLabel, color = labelColor, modifier = Modifier.padding(24.dp))
                else Text(text = emptyLabel, color = labelColor, modifier = Modifier.padding(24.dp))
            }
            else -> {
                val warnings = state.warnings
                Column(modifier = Modifier.fillMaxSize()) {
                    if (warnings.isNotEmpty()) {
                        if (isMiuix) MiuixText(text = warningLabel, color = warningColor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        else Text(text = warningLabel, color = warningColor, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                    BookGraphCanvas(
                        graph = graph,
                        bookId = bookId,
                        hubColor = hubColor,
                        noteColor = noteColor,
                        noteBorderColor = noteBorderColor,
                        edgeHubColor = edgeHubColor,
                        edgeMentionColor = edgeMentionColor,
                        labelColor = labelColor,
                        hubLabelColor = hubLabelColor,
                        onOpenNote = onOpenNote,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }

    if (isMiuix) {
        MiuixScaffold(
            popupHost = {},
            topBar = {
                MiuixBlurredBar(backdrop = backdrop, scrollBehavior = scrollBehavior) {
                    MiuixPageTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        navigationIcon = { BackNavigationIcon(onClick = onBack) }
                    )
                }
            },
            modifier = modifier.fillMaxSize()
        ) { innerPadding ->
            val contentPadding = miuixPageContentPadding(innerPadding)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixBackdropModifier(backdrop)
                    .padding(contentPadding)
            ) { content() }
        }
    } else {
        Scaffold(
            topBar = {
                @OptIn(ExperimentalMaterial3Api::class)
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back), tint = MaterialTheme.colorScheme.onSurface)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer)
                )
            },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = modifier.fillMaxSize()
        ) { paddingValues ->
            androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) { content() }
        }
    }
}

@Composable
private fun BookGraphCanvas(
    graph: BookGraph,
    bookId: String,
    hubColor: Color,
    noteColor: Color,
    noteBorderColor: Color,
    edgeHubColor: Color,
    edgeMentionColor: Color,
    labelColor: Color,
    hubLabelColor: Color,
    onOpenNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val nodeRadiusPx = with(density) { 10.dp.toPx() }
    val hubRadiusPx = with(density) { 16.dp.toPx() }
    // Las aristas y bordes se dibujan en px de canvas: usar dp para que se vean en pantallas densas.
    val edgeHubWidthPx = with(density) { 1.6.dp.toPx() }
    val edgeMentionWidthPx = with(density) { 1.3.dp.toPx() }
    val nodeBorderWidthPx = with(density) { 1.6.dp.toPx() }

    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // ---- Simulación de fuerzas EN VIVO ----
        var sim by remember(graph, widthPx, heightPx) { mutableStateOf<GraphSimulation?>(null) }
        var frame by remember { mutableLongStateOf(0L) }
        // Señal para despertar el bucle de simulación cuando está dormido (enfriado).
        val wake = remember { Channel<Unit>(Channel.CONFLATED) }

        // vecinos directos por id (para resaltar)
        val neighbors = remember(graph) {
            val map = HashMap<String, MutableSet<String>>()
            for (n in graph.nodes) map[n.id] = mutableSetOf()
            for (e in graph.edges) {
                map[e.from]?.add(e.to)
                map[e.to]?.add(e.from)
            }
            map
        }

        LaunchedEffect(graph, widthPx, heightPx) {
            val nodeIds = graph.nodes.map { it.id }
            val simEdges = graph.edges.map { e ->
                SimEdge(
                    from = e.from,
                    to = e.to,
                    kind = if (e.type == BookGraphEdgeType.MENTION) SimEdgeKind.MENTION else SimEdgeKind.HIERARCHY
                )
            }
            val s = GraphSimulation(
                nodeIds = nodeIds,
                edges = simEdges,
                hubId = graph.hub.id,
                width = widthPx,
                height = heightPx,
                seed = GraphSimulation.seedForBook(bookId),
                config = me.joxquin.notivas.domain.books.SimulationConfig()
            )
            sim = s
            s.reheat(1f)
            // Bucle con withFrameNanos: un step por frame MIENTRAS la simulación está caliente.
            // Cuando se enfría (isSettled) el bucle se DUERME (no gasta batería) y se despierta
            // al arrastrar un nodo (wake). Se cancela al salir de pantalla.
            while (isActive) {
                if (s.isSettled()) {
                    wake.receive()
                    s.reheat(0.8f)
                }
                withFrameNanos { /* timestamp */ }
                s.step()
                frame++
            }
        }

        // ---- pan/zoom ----
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var highlighted by remember { mutableStateOf<String?>(null) }

        val s = sim

        fun world(screen: Offset): Offset = Offset((screen.x - offset.x) / scale, (screen.y - offset.y) / scale)
        fun screen(w: Offset): Offset = Offset(w.x * scale + offset.x, w.y * scale + offset.y)

        fun nodeRadiusFor(node: SimNode, nodeRadiusPx: Float, hubRadiusPx: Float): Float {
            if (node.isHub) return hubRadiusPx
            val d = node.degree
            return nodeRadiusPx + (kotlin.math.sqrt(d.toFloat()) * nodeRadiusPx * 0.35f).coerceAtMost(nodeRadiusPx * 1.8f)
        }

        fun nodeAt(w: Offset): String? {
            val simulation = s ?: return null
            return simulation.nodes.firstOrNull { node ->
                val r = (nodeRadiusFor(node, nodeRadiusPx, hubRadiusPx) * 1.8f + 8f / scale).coerceAtLeast(12f / scale)
                val dx = w.x - node.x
                val dy = w.y - node.y
                dx * dx + dy * dy <= r * r
            }?.id
        }


        val activeHighlight = highlighted
        val activeSet = remember(activeHighlight, neighbors) {
            if (activeHighlight == null) null
            else (neighbors[activeHighlight].orEmpty() + activeHighlight)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // UN solo gestor: en el `down` decide si toca un NODO (arrastrar/fijar) o el
                // FONDO (pan con un dedo, zoom con dos). Así ningún detector consume el del otro.
                .pointerInput(s, graph) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val simulation = s
                        val hitId = if (simulation != null) nodeAt(world(down.position)) else null

                        if (simulation != null && hitId != null) {
                            // ---- arrastrar / tocar un nodo ----
                            val node = simulation.nodeById[hitId]
                            // fijar en su posición actual para que no salte al empezar
                            if (node != null) simulation.pin(hitId, node.x, node.y)
                            simulation.reheat(0.8f)
                            wake.trySend(Unit)

                            val startPos = down.position
                            var pastSlop = false
                            var cancelledByMultiTouch = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size > 1) {
                                    // Un pellizco sobre un nodo no debe abrir la nota.
                                    cancelledByMultiTouch = true
                                    event.changes.forEach { it.consume() }
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                if (!pastSlop &&
                                    (change.position - startPos).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    pastSlop = true
                                }
                                if (pastSlop) {
                                    val w = world(change.position)
                                    simulation.pin(hitId, w.x, w.y)
                                    simulation.reheat(0.8f)
                                    wake.trySend(Unit)
                                    frame++
                                    change.consume()
                                }
                            }
                            simulation.release(hitId)

                            if (cancelledByMultiTouch) {
                                // Consumir hasta levantar los dedos para no disparar un tap al soltar.
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val stillPressed = event.changes.filter { it.pressed }
                                    event.changes.forEach { if (it.pressed) it.consume() }
                                    if (stillPressed.isEmpty()) break
                                }
                            } else if (!pastSlop) {
                                // fue un tap: resaltar y abrir la nota
                                highlighted = hitId
                                val noteId = node?.noteIdOf(graph)
                                if (noteId != null) onOpenNote(noteId)
                            }
                        } else {
                            // ---- pan / zoom del fondo ----
                            var prevCentroid = down.position
                            var prevDistance = 0f
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                val centroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } /
                                    pressed.size.toFloat()
                                val pan = centroid - prevCentroid
                                val distance = if (pressed.size >= 2) {
                                    (pressed[0].position - pressed[1].position).getDistance()
                                } else 0f
                                val zoom = if (pressed.size >= 2 && prevDistance > 1f && distance > 1f) {
                                    distance / prevDistance
                                } else 1f

                                val newScale = (scale * zoom).coerceIn(0.3f, 5f)
                                val k = newScale / scale
                                // zoom anclado al centroide + pan
                                offset = (offset - centroid) * k + centroid + pan
                                scale = newScale
                                prevCentroid = centroid
                                prevDistance = distance
                                pressed.forEach { it.consume() }
                            }
                        }
                    }
                }
        ) {
            // leer `frame` dentro del DrawScope para redibujar sin recomponer todo
            val f = frame
            val simulation = sim
            if (simulation != null) {
                // aristas tenues, sin flechas
                for (e in graph.edges) {
                    val a = simulation.nodeById[e.from] ?: continue
                    val b = simulation.nodeById[e.to] ?: continue
                    val pa = screen(Offset(a.x, a.y))
                    val pb = screen(Offset(b.x, b.y))
                    val isMention = e.type == BookGraphEdgeType.MENTION
                    val baseColor = if (isMention) edgeMentionColor else edgeHubColor
                    val dim = if (activeSet != null && !(activeSet.contains(e.from) && activeSet.contains(e.to))) 0.25f else 1f
                    val alpha = (if (isMention) 0.45f else 0.55f) * dim
                    drawLine(
                        color = baseColor.copy(alpha = alpha.coerceIn(0f, 1f)),
                        start = pa,
                        end = pb,
                        strokeWidth = if (isMention) edgeMentionWidthPx else edgeHubWidthPx
                    )
                }

                val showAllLabels = scale >= 0.75f
                // nodos
                for (node in simulation.nodes) {
                    val p = screen(Offset(node.x, node.y))
                    val r = nodeRadiusFor(node, nodeRadiusPx, hubRadiusPx) * scale
                    val isHub = node.isHub
                    val dimmed = activeSet != null && node.id !in activeSet
                    val nodeAlpha = if (dimmed) 0.25f else 1f

                    if (isHub) {
                        drawCircle(color = hubColor.copy(alpha = nodeAlpha), radius = r, center = p)
                    } else {
                        drawCircle(color = noteColor.copy(alpha = nodeAlpha), radius = r, center = p)
                        drawCircle(color = noteBorderColor.copy(alpha = nodeAlpha), radius = r, center = p, style = Stroke(width = nodeBorderWidthPx))
                    }

                    // etiqueta DEBAJO; ocultar si zoom bajo salvo seleccionado/vecinos; siempre hub
                    val showLabel = showAllLabels || isHub || node.id == activeHighlight || activeSet?.contains(node.id) == true
                    if (showLabel) {
                        val graphNode = graph.nodes.firstOrNull { it.id == node.id }
                        val label = truncateLabel(graphNode?.label.orEmpty(), maxChars = if (isHub) 18 else 16)
                        val labelStyle = if (isHub) {
                            // etiqueta de la carpeta/libro: color de acento, negrita y algo mayor
                            TextStyle(
                                color = hubLabelColor.copy(alpha = nodeAlpha),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            TextStyle(color = labelColor.copy(alpha = nodeAlpha), fontSize = 10.sp)
                        }
                        val measured = textMeasurer.measure(
                            text = label,
                            style = labelStyle,
                            maxLines = 2
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(p.x - measured.size.width / 2f, p.y + r + 3f)
                        )
                    }
                }
            }
        }
    }
}

private fun SimNode.noteIdOf(graph: BookGraph): String? =
    graph.nodes.firstOrNull { it.id == id }?.noteId

private fun truncateLabel(label: String, maxChars: Int): String =
    if (label.length <= maxChars) label else label.take(maxChars - 1).trimEnd() + "..."
