package me.joxquin.notivas.domain.books

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import me.joxquin.notivas.data.model.Book
import me.joxquin.notivas.data.model.Note

class BookGraphTest {

    private val book = Book(id = "book1", title = "Mi libro", createdAt = 0L)

    private fun note(
        id: String,
        title: String,
        content: String = "",
        bookId: String = "book1"
    ) = Note(
        id = id,
        bookId = bookId,
        title = title,
        content = content,
        pdfPath = null,
        pdfName = null,
        updatedAt = 0L
    )

    private fun mentionEdges(g: BookGraph) = g.edges.filter { it.type == BookGraphEdgeType.MENTION }
    private fun hubEdges(g: BookGraph) = g.edges.filter { it.type == BookGraphEdgeType.HUB }

    // ---- libro vacío ----
    @Test
    fun emptyBook() {
        val g = buildGraph(book, emptyList())
        assertEquals(1, g.nodes.size) // solo hub
        assertEquals(BookGraphNodeKind.HUB, g.nodes.single().kind)
        assertTrue(g.edges.isEmpty())
        assertEquals(0, mentionEdges(g).size)
    }

    // ---- una nota ----
    @Test
    fun singleNote() {
        val g = buildGraph(book, listOf(note("n1", "Nota", "sin menciones")))
        assertEquals(2, g.nodes.size)
        assertEquals(1, hubEdges(g).size)
        assertEquals(hubNodeId("book1"), hubEdges(g).single().from)
        assertEquals(noteNodeId("n1"), hubEdges(g).single().to)
        assertTrue(mentionEdges(g).isEmpty()) // hub no cuenta como mención; no auto-referencia
    }

    // ---- menciones cruzadas ----
    @Test
    fun crossMentions() {
        val notes = listOf(
            note("a", "Alfa", "aquí hablo de Beta y Gamma"),
            note("b", "Beta", "me refiero a Alfa"),
            note("c", "Gamma", "nada aquí")
        )
        val g = buildGraph(book, notes)
        val mentions = mentionEdges(g)
        // A -> B, A -> C ; B -> A
        assertTrue(mentions.any { it.from == noteNodeId("a") && it.to == noteNodeId("b") })
        assertTrue(mentions.any { it.from == noteNodeId("a") && it.to == noteNodeId("c") })
        assertTrue(mentions.any { it.from == noteNodeId("b") && it.to == noteNodeId("a") })
        assertEquals(3, mentions.size)
        // no conectar todas con todas
        assertFalse(mentions.any { it.from == noteNodeId("c") })
        // hub a cada nota
        assertEquals(3, hubEdges(g).size)
    }

    // ---- palabra completa ----
    @Test
    fun wholeWordOnly() {
        val notes = listOf(
            note("a", "Nota", "contenido"),
            note("b", "nota", "x"), // mencionar 'nota'...
            note("c", "notebook", "Notable notaAnota") // 'notebook'/'Notable'/'notaAnota' NO son palabra completa 'nota'
        )
        // A menciona 'nota'? contenido 'contenido' no. C menciona 'nota'? 'Notable notaAnota' -> no palabra completa.
        val g = buildGraph(book, notes)
        // 'nota' minúscula título de b (len4>=3). C no menciona 'nota' como palabra completa.
        assertFalse(mentionEdges(g).any { it.from == noteNodeId("c") && it.to == noteNodeId("b") })
    }

    // ---- sin distinguir mayúsculas ni tildes ----
    @Test
    fun caseAndAccentInsensitive() {
        val notes = listOf(
            note("a", "Cálculo", "..."), // título con tilde
            note("b", "otra", "hablamos de CALCULO y cálculo") // menciona sin tilde + mayúsculas
        )
        val g = buildGraph(book, notes)
        assertTrue(mentionEdges(g).any { it.from == noteNodeId("b") && it.to == noteNodeId("a") })
    }

    // ---- títulos repetidos ----
    @Test
    fun repeatedTitles() {
        val notes = listOf(
            note("a", "Tema", "nada"),
            note("b", "Tema", "menciono Tema aquí"),
            note("c", "otro", "Tema aparece")
        )
        val g = buildGraph(book, notes)
        // 'Tema' titulan a + b. Quien menciona 'Tema' enlaza a ambos, excluyendo self.
        // b menciona Tema -> a (y no a sí misma). c menciona Tema -> a + b.
        val fromB = mentionEdges(g).filter { it.from == noteNodeId("b") }.map { it.to }.toSet()
        assertEquals(setOf(noteNodeId("a")), fromB)
        val fromC = mentionEdges(g).filter { it.from == noteNodeId("c") }.map { it.to }.toSet()
        assertEquals(setOf(noteNodeId("a"), noteNodeId("b")), fromC)
        // sin duplicados
        val keys = mentionEdges(g).map { "${it.from}->${it.to}" }
        assertEquals(keys.size, keys.toSet().size)
    }

    // ---- títulos con tildes ----
    @Test
    fun accentedTitles() {
        val notes = listOf(
            note("a", "Matemáticas", "x"),
            note("b", "x", "veo MATEMATICAS en clase") // sin tilde + mayúsculas
        )
        val g = buildGraph(book, notes)
        assertTrue(mentionEdges(g).any { it.from == noteNodeId("b") && it.to == noteNodeId("a") })
    }

    // ---- ignora títulos de menos de 3 caracteres ----
    @Test
    fun ignoresShortTitles() {
        val notes = listOf(
            note("a", "AB", "x"),
            note("b", "x", "AB aparece aquí AB"), // 'AB' len2 ignorado
            note("c", "ABC", "x"),
            note("d", "x", "ABC aparece") // 'ABC' len3 sí
        )
        val g = buildGraph(book, notes)
        assertFalse(mentionEdges(g).any { it.to == noteNodeId("a") })
        assertTrue(mentionEdges(g).any { it.from == noteNodeId("d") && it.to == noteNodeId("c") })
    }

    // ---- determinista ----
    @Test
    fun deterministic() {
        val notes = listOf(
            note("c", "Gamma", "Alfa Beta"),
            note("a", "Alfa", "Beta Gamma"),
            note("b", "Beta", "Alfa")
        )
        val g1 = buildGraph(book, notes)
        val g2 = buildGraph(book, notes.reversed())
        assertEquals(g1, g2)
    }

    // ---- no conectar todas con todas ----
    @Test
    fun notCompleteGraph() {
        val notes = (1..5).map { note("n$it", "Titulo$it", "sin menciones") }
        val g = buildGraph(book, notes)
        assertTrue(mentionEdges(g).isEmpty())
        assertEquals(5, hubEdges(g).size)
    }

    // ---- >200 avisa ----
    @Test
    fun tooManyNotesWarns() {
        val notes = (1..250).map { note("n${it.toString().padStart(4, '0')}", "Titulo$it", "x") }
        val g = buildGraph(book, notes)
        assertTrue(g.warnings.isNotEmpty())
        assertEquals(251, g.nodes.size)
    }

    // ---- libro de ejemplo: 8 notas, 3 se mencionan entre sí ----
    @Test
    fun eightNotesThreeMentioned() {
        val notes = listOf(
            note("n1", "Intro", "ver Algebra y Calculo"),     // menciona n2,n3
            note("n2", "Algebra", "base de Calculo"),          // menciona n3
            note("n3", "Calculo", "usa Algebra"),              // menciona n2 ; n1->n3 ; n2->n3 ; n3->n2 ; n1->n2
            note("n4", "Geometria", "independiente"),
            note("n5", "Trigonometria", "independiente"),
            note("n6", "Estadistica", "independiente"),
            note("n7", "Probabilidad", "independiente"),
            note("n8", "Logica", "independiente")
        )
        val g = buildGraph(book, notes)
        // 8 notas + hub
        assertEquals(9, g.nodes.size)
        assertEquals(8, hubEdges(g).size)
        val mentions = mentionEdges(g)
        // las 3 notas que se mencionan entre sí: n1,n2,n3
        val involved = mentions.flatMap { listOf(it.from, it.to) }.toSet()
        assertTrue(involved.contains(noteNodeId("n1")))
        assertTrue(involved.contains(noteNodeId("n2")))
        assertTrue(involved.contains(noteNodeId("n3")))
        // no se mencionan las otras 5
        assertFalse(involved.contains(noteNodeId("n4")))
        assertFalse(involved.contains(noteNodeId("n8")))
        // esperado: n1->n2,n1->n3 ; n2->n3 ; n3->n2
        assertTrue(mentions.any { it.from == noteNodeId("n1") && it.to == noteNodeId("n2") })
        assertTrue(mentions.any { it.from == noteNodeId("n1") && it.to == noteNodeId("n3") })
        assertTrue(mentions.any { it.from == noteNodeId("n2") && it.to == noteNodeId("n3") })
        assertTrue(mentions.any { it.from == noteNodeId("n3") && it.to == noteNodeId("n2") })
    }


    // ================= Jerarquía padre-hijo (ramificación) =================

    private fun pn(id: String, title: String, parentNoteId: String? = null, content: String = "", bookId: String = "book1") =
        Note(id = id, bookId = bookId, title = title, content = content, parentNoteId = parentNoteId, pdfPath = null, pdfName = null, updatedAt = 0L)

    private fun hierarchyEdges(g: BookGraph) = g.edges.filter { it.type == BookGraphEdgeType.PARENT }

    @Test
    fun hierarchyOneLevel() {
        val notes = listOf(pn("a", "Padre"), pn("b", "Hija", parentNoteId = "a"))
        val g = buildGraph(book, notes)
        // exactamente una arista de jerarquía por nota
        assertEquals(2, g.edges.count { it.type != BookGraphEdgeType.MENTION })
        // padre hija: no hub->hija; hub->padre
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.from == noteNodeId("a") && it.to == noteNodeId("b") })
        assertFalse(g.edges.any { it.type == BookGraphEdgeType.HUB && it.to == noteNodeId("b") })
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.HUB && it.to == noteNodeId("a") })
        assertEquals(1, hierarchyEdges(g).size)
    }

    @Test
    fun hierarchyMultiLevel() {
        val notes = listOf(
            pn("a", "A"),
            pn("b", "B", parentNoteId = "a"),
            pn("c", "C", parentNoteId = "b"),
            pn("d", "D", parentNoteId = "c")
        )
        val g = buildGraph(book, notes)
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.from == noteNodeId("a") && it.to == noteNodeId("b") })
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.from == noteNodeId("b") && it.to == noteNodeId("c") })
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.from == noteNodeId("c") && it.to == noteNodeId("d") })
        assertEquals(1, g.edges.count { it.type == BookGraphEdgeType.HUB }) // solo la raíz A
        assertEquals(3, hierarchyEdges(g).size)
        assertEquals(setOf("b", "c", "d"), descendantsOf(notes, "a"))
    }

    @Test
    fun noteReturnsToFolderWhenUnlinked() {
        // parentNoteId == null -> arista libro->nota
        val notes = listOf(pn("a", "A"), pn("b", "B", parentNoteId = null))
        val g = buildGraph(book, notes)
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.HUB && it.to == noteNodeId("b") })
        assertFalse(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.to == noteNodeId("b") })
    }

    @Test
    fun parentDeletedNoteFallsToFolder() {
        // B apunta a padre inexistente -> se trata como cuelga de carpeta
        val notes = listOf(pn("b", "B", parentNoteId = "ghost"))
        val g = buildGraph(book, notes)
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.HUB && it.to == noteNodeId("b") })
        assertFalse(g.edges.any { it.type == BookGraphEdgeType.PARENT && it.to == noteNodeId("b") })
    }

    @Test
    fun cycleAttemptBlocked() {
        val notes = listOf(pn("a", "A", parentNoteId = null), pn("b", "B", parentNoteId = "a"))
        // no puede ser hija de sí misma
        assertTrue(wouldCreateCycle(notes, "a", "a"))
        // no puede ser hija de su descendiente
        assertTrue(wouldCreateCycle(notes, "a", "b"))
        // self-parent
        assertTrue(wouldCreateCycle(notes, "a", "a"))
        // enlace válido
        assertFalse(wouldCreateCycle(notes, "b", "a"))
    }

    @Test
    fun mentionNotDuplicatedWithHierarchy() {
        // B es hija de A y A contiene título de B: no duplicar par con mención
        val notes = listOf(
            pn("a", "Alfa", content = "hablo de Beta"),
            pn("b", "Beta", parentNoteId = "a")
        )
        val g = buildGraph(book, notes)
        val between = g.edges.filter { it.from == noteNodeId("a") && it.to == noteNodeId("b") }
        assertEquals(1, between.size)
        assertEquals(BookGraphEdgeType.PARENT, between.single().type)
        assertFalse(g.edges.any { it.type == BookGraphEdgeType.MENTION && it.from == noteNodeId("a") && it.to == noteNodeId("b") })
    }

    @Test
    fun mentionStillDerivedAlongsideHierarchy() {
        // mención entre notas sin relación de padre sigue apareciendo
        val notes = listOf(pn("a", "Alfa", content = "menciono Beta"), pn("b", "Beta"), pn("c", "Gama", parentNoteId = "a"))
        val g = buildGraph(book, notes)
        assertTrue(g.edges.any { it.type == BookGraphEdgeType.MENTION && it.from == noteNodeId("a") && it.to == noteNodeId("b") })
    }

    @Test
    fun ancestorsOfReturnsParentChain() {
        val notes = listOf(
            pn("a", "A"),
            pn("b", "B", parentNoteId = "a"),
            pn("c", "C", parentNoteId = "b")
        )
        assertEquals(emptySet(), ancestorsOf(notes, "a"))
        assertEquals(setOf("a"), ancestorsOf(notes, "b"))
        assertEquals(setOf("a", "b"), ancestorsOf(notes, "c"))
    }

    @Test
    fun pickerBlocksAncestorsButAllowsMovingDescendantUnderRoot() {
        val notes = listOf(
            pn("a", "A"),
            pn("b", "B", parentNoteId = "a"),
            pn("c", "C", parentNoteId = "b")
        )
        // Abriendo C, no se puede elegir a A ni B como hijos (ciclo).
        val blockedFromC = ancestorsOf(notes, "c") + "c"
        assertTrue("a" in blockedFromC)
        assertTrue("b" in blockedFromC)

        // Abriendo A, C sí puede elegirse como hija directa (mover nieta bajo la raíz).
        val blockedFromA = ancestorsOf(notes, "a") + "a"
        assertFalse("c" in blockedFromA)
        assertFalse(wouldCreateCycle(notes, "c", "a"))
    }
}
