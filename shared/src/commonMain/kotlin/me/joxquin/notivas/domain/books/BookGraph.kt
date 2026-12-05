package me.joxquin.notivas.domain.books

import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.data.model.Note

/**
 * Grafo automático por libro. Función PURA, sin dependencias de UI, determinista.
 *
 * Nodos: un nodo central del libro (hub) + un nodo por cada nota del libro.
 * Aristas (NO se persisten; se derivan en tiempo de ejecución):
 *  HIERARQUÍA: si [Note.parentNoteId] != null -> arista padre->nota (PARENT); si null -> arista libro->nota (HUB).
 *  Cada nota tiene exactamente UNA arista de jerarquía. parentNoteId es fuente de verdad; no se deriva del contenido. Ramas de varios niveles. Prohíbe ciclos.
 *  1. HUB/PARENT. 2. MENTION: arista A->B (A!=B) si el contenido de A contiene el título de B. No duplica par si ya hay arista de jerarquía.
 *     Comparación sin distinguir mayúsculas ni tildes; SOLO coincidencia de palabra completa;
 *     ignora títulos de menos de [MIN_TITLE_LENGTH] caracteres; sin aristas duplicadas (par normalizado).
 *
 * NO se conectan todas las notas con todas. No existe sintaxis `[[ ]]`.
 *
 * Eficiencia: contenido tokenizado UNA vez por nota; índice invertido token->títulos de palabra única;
 * no es un O(n²) naíf sobre texto completo. Con más de [MAX_NOTES_FOR_SCAN] notas se añade aviso.
 */
const val MIN_TITLE_LENGTH = 3
const val MAX_NOTES_FOR_SCAN = 200

enum class BookGraphNodeKind { HUB, NOTE }

enum class BookGraphEdgeType { HUB, MENTION, PARENT }

data class BookGraphNode(
    val id: String,
    val kind: BookGraphNodeKind,
    val label: String,
    /** id de la nota si kind==NOTE, null para el hub. */
    val noteId: String? = null
)

data class BookGraphEdge(
    val from: String,
    val to: String,
    val type: BookGraphEdgeType
)

data class BookGraph(
    val hub: BookGraphNode,
    val nodes: List<BookGraphNode>,
    val edges: List<BookGraphEdge>,
    /** Avisos no fatales, p. ej. libro con más de [MAX_NOTES_FOR_SCAN] notas. */
    val warnings: List<String> = emptyList()
)

fun hubNodeId(bookId: String): String = "book:$bookId"
fun noteNodeId(noteId: String): String = "note:$noteId"

/** Construye el grafo del libro a partir de sus notas. */
fun buildGraph(book: Book, notes: List<Note>): BookGraph {
    val bookNotes = notes
        .filter { it.bookId == book.id }
        .sortedBy { it.id }

    val hubId = hubNodeId(book.id)
    val hub = BookGraphNode(id = hubId, kind = BookGraphNodeKind.HUB, label = book.title, noteId = null)

    val noteNodes = bookNotes.map { note ->
        BookGraphNode(
            id = noteNodeId(note.id),
            kind = BookGraphNodeKind.NOTE,
            label = note.title,
            noteId = note.id
        )
    }

    val edges = ArrayList<BookGraphEdge>()

    // ---- Jerarquía: exactamente UNA arista por nota ----
    val noteById = bookNotes.associateBy { it.id }
    val hierarchyPairs = HashSet<String>() // par normalizado sin orden

    fun pairKey(a: String, b: String): String = if (a < b) "$a|$b" else "$b|$a"

    for (note in bookNotes) {
        val fromNoteId = note.id
        val parentNoteId = note.parentNoteId
        val parentValid = parentNoteId != null &&
            parentNoteId != fromNoteId &&
            noteById.containsKey(parentNoteId) &&
            !wouldCreateCycle(bookNotes, fromNoteId, parentNoteId)

        val from: String
        val type: BookGraphEdgeType
        if (parentValid) {
            from = noteNodeId(parentNoteId!!)
            type = BookGraphEdgeType.PARENT
        } else {
            from = hubId
            type = BookGraphEdgeType.HUB
        }
        val to = noteNodeId(fromNoteId)
        edges.add(BookGraphEdge(from = from, to = to, type = type))
        hierarchyPairs.add(pairKey(from, to))
    }

    // ---- 2. Menciones ----
    // Índice de títulos normalizados -> noteIds (solo títulos con longitud suficiente).
    // Una palabra -> índice invertido; multi-palabra -> lista aparte. Determinista.
    data class TitleKey(val normalized: String, val tokens: List<String>, val targetNoteIds: List<String>)

    val singleTokenIndex = HashMap<String, MutableList<TitleKey>>()
    val multiTokenTitles = ArrayList<TitleKey>()

    // Agrupar notas por título normalizado (para títulos repetidos).
    val targetsByNormalizedTitle = HashMap<String, MutableList<String>>()
    for (note in bookNotes) {
        val normalizedTitle = normalizeForMatch(note.title)
        if (normalizedTitle.length < MIN_TITLE_LENGTH) continue
        targetsByNormalizedTitle.getOrPut(normalizedTitle) { mutableListOf() }.add(note.id)
    }
    for ((normalizedTitle, ids) in targetsByNormalizedTitle) {
        ids.sort()
        val key = TitleKey(
            normalized = normalizedTitle,
            tokens = tokenize(normalizedTitle),
            targetNoteIds = ids
        )
        if (key.tokens.size == 1) {
            singleTokenIndex.getOrPut(key.tokens[0]) { mutableListOf() }.add(key)
        } else if (key.tokens.isNotEmpty()) {
            multiTokenTitles.add(key)
        }
    }
    // Determinismo interno.
    for (list in singleTokenIndex.values) list.sortBy { it.normalized }
    multiTokenTitles.sortBy { it.normalized }

    // Tokenizar cada contenido UNA sola vez.
    val tokensByNoteId = HashMap<String, List<String>>()
    val tokenSetByNoteId = HashMap<String, Set<String>>()
    for (note in bookNotes) {
        val tokens = tokenize(normalizeForMatch(note.content))
        tokensByNoteId[note.id] = tokens
        tokenSetByNoteId[note.id] = tokens.toHashSet()
    }

    val seenPairs = HashSet<String>() // par normalizado "from|to"

    fun addMention(fromNoteId: String, toNoteId: String) {
        if (fromNoteId == toNoteId) return
        val from = noteNodeId(fromNoteId)
        val to = noteNodeId(toNoteId)
        // Sin aristas duplicadas: dedupe por par dirigido + tipo (A->B y B->A son distintas).
        val directedKey = "MENTION|$from|$to"
        if (directedKey in seenPairs) return
        // no dibujar mención si ya existe arista de jerarquía entre ese mismo par
        if (pairKey(from, to) in hierarchyPairs) return
        seenPairs.add(directedKey)
        edges.add(BookGraphEdge(from = from, to = to, type = BookGraphEdgeType.MENTION))
    }

    for (note in bookNotes) {
        val tokens = tokensByNoteId[note.id].orEmpty()
        val tokenSet = tokenSetByNoteId[note.id].orEmpty()

        // Títulos de palabra única: índice invertido (no escanear todo el texto por par).
        val checkedSingle = HashSet<TitleKey>()
        for (token in tokenSet) {
            val keys = singleTokenIndex[token].orEmpty()
            for (key in keys) {
                if (!checkedSingle.add(key)) continue
                for (targetId in key.targetNoteIds) addMention(note.id, targetId)
            }
        }

        // Títulos multi-palabra: palabra completa = secuencia de tokens contigua.
        for (key in multiTokenTitles) {
            if (containsSubsequence(tokens, key.tokens)) {
                for (targetId in key.targetNoteIds) addMention(note.id, targetId)
            }
        }
    }

    // Orden determinista: jerarquía (HUB+PARENT) primero, luego menciones ordenadas.
    val hierarchyEdges = edges.filter { it.type != BookGraphEdgeType.MENTION }
        .sortedWith(compareBy({ it.from }, { it.to }))
    val mentionEdges = edges.filter { it.type == BookGraphEdgeType.MENTION }
        .sortedWith(compareBy({ it.from }, { it.to }))

    val warnings = ArrayList<String>()
    if (bookNotes.size > MAX_NOTES_FOR_SCAN) {
        warnings.add(
            "book_graph_too_many_notes:" + bookNotes.size
        )
    }

    return BookGraph(
        hub = hub,
        nodes = listOf(hub) + noteNodes,
        edges = hierarchyEdges + mentionEdges,
        warnings = warnings
    )
}

// ---------- Normalización (sin java.text.Normalizer; común a todas las plataformas) ----------

private val ACCENT_REPLACEMENTS = mapOf(
    'á' to 'a', 'à' to 'a', 'ä' to 'a', 'â' to 'a', 'ã' to 'a', 'å' to 'a', 'ā' to 'a',
    'é' to 'e', 'è' to 'e', 'ë' to 'e', 'ê' to 'e', 'ē' to 'e',
    'í' to 'i', 'ì' to 'i', 'ï' to 'i', 'î' to 'i', 'ī' to 'i',
    'ó' to 'o', 'ò' to 'o', 'ö' to 'o', 'ô' to 'o', 'õ' to 'o', 'ō' to 'o', 'ø' to 'o',
    'ú' to 'u', 'ù' to 'u', 'ü' to 'u', 'û' to 'u', 'ū' to 'u',
    'ñ' to 'n', 'ń' to 'n',
    'ç' to 'c',
    'ß' to 's',
    'ğ' to 'g', 'ş' to 's', 'ı' to 'i'
)

/** minúsculas + quita tildes/diacríticos comunes. */
fun normalizeForMatch(input: String): String {
    val lowered = input.lowercase()
    val sb = StringBuilder(lowered.length)
    for (ch in lowered) {
        sb.append(ACCENT_REPLACEMENTS[ch] ?: ch)
    }
    return sb.toString()
}

private val WORD_REGEX = Regex("[\\p{L}\\p{N}]+")

/** Tokens de palabra (letras/números). La tokenización garantiza coincidencia de palabra completa. */
fun tokenize(input: String): List<String> =
    WORD_REGEX.findAll(input).map { it.value }.toList()

/** ¿`needle` aparece como subsecuencia contigua de `haystack`? */
private fun containsSubsequence(haystack: List<String>, needle: List<String>): Boolean {
    if (needle.isEmpty()) return false
    if (needle.size == 1) return needle[0] in haystack
    if (needle.size > haystack.size) return false
    val limit = haystack.size - needle.size
    for (i in 0..limit) {
        var match = true
        for (j in needle.indices) {
            if (haystack[i + j] != needle[j]) { match = false; break }
        }
        if (match) return true
    }
    return false
}

/** Conjunto de ids de todos los descendientes (transitivos) de [noteId]. */
fun descendantsOf(notes: List<Note>, noteId: String): Set<String> {
    val byParent = HashMap<String, MutableList<String>>()
    for (n in notes) {
        val parent = n.parentNoteId ?: continue
        byParent.getOrPut(parent) { mutableListOf() }.add(n.id)
    }
    val result = LinkedHashSet<String>()
    val stack = ArrayDeque(byParent[noteId].orEmpty())
    while (stack.isNotEmpty()) {
        val cur = stack.removeLast()
        if (!result.add(cur)) continue
        for (child in byParent[cur].orEmpty()) stack.addLast(child)
    }
    return result
}

/**
 * Ancestros de [noteId] (padre, abuelo...). Sirve para el selector de enlaces: elegir un
 * ancestro como nuevo padre de la nota abierta crearía un ciclo.
 */
fun ancestorsOf(notes: List<Note>, noteId: String): Set<String> {
    val byId = notes.associateBy { it.id }
    val result = LinkedHashSet<String>()
    var current = byId[noteId]?.parentNoteId
    while (current != null && result.add(current)) {
        current = byId[current]?.parentNoteId
    }
    return result
}

/** ¿Poner [candidateParentId] como padre de [noteId] crearía un ciclo? self-parent o padre entre descendientes. */
fun wouldCreateCycle(notes: List<Note>, noteId: String, candidateParentId: String): Boolean {
    if (candidateParentId == noteId) return true
    return candidateParentId in descendantsOf(notes, noteId)
}

/** Hijas directas de [noteId]. */
fun childrenOf(notes: List<Note>, noteId: String): List<Note> =
    notes.filter { it.parentNoteId == noteId }
