package me.joxquin.notivas.ui.navigation.miuix

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * Rutas tipadas seguras para miuix-nav.
 * Cada destino es un NavKey serializable compatible con guardado y restauración de estado en el back stack.
 */
@Serializable
sealed interface MiuixRoute : NavKey {

    @Serializable
    data object Main : MiuixRoute

    @Serializable
    data object RecentActivity : MiuixRoute

    @Serializable
    data object Schedule : MiuixRoute

    @Serializable
    data class AssignmentDraft(
        val assignmentId: Long,
        val courseName: String
    ) : MiuixRoute

    @Serializable
    data class CourseProgreso(val courseId: Long) : MiuixRoute

    @Serializable
    data class SimulationGroupDetail(
        val groupId: Long,
        val courseId: Long
    ) : MiuixRoute

    @Serializable
    data object ForosHub : MiuixRoute

    @Serializable
    data class ForoDetail(val topicId: Long) : MiuixRoute

    @Serializable
    data object TaskHistoryArchive : MiuixRoute

    @Serializable
    data class CourseDetail(val courseId: Long) : MiuixRoute

    @Serializable
    data class CourseModules(val courseId: Long) : MiuixRoute

    @Serializable
    data object AcademicPerformance : MiuixRoute

    @Serializable
    data object SettingsAppearance : MiuixRoute

    @Serializable
    data object SettingsNotifications : MiuixRoute

    @Serializable
    data object SettingsCopilot : MiuixRoute

    @Serializable
    data object SettingsDrive : MiuixRoute

    @Serializable
    data object SettingsToken : MiuixRoute

    @Serializable
    data object SettingsAbout : MiuixRoute

    @Serializable
    data object SettingsLicenses : MiuixRoute

    // ---------- Libros + notas (Obsidian-like) ----------

    @Serializable
    data object Books : MiuixRoute

    @Serializable
    data class BookDetail(val bookId: String) : MiuixRoute

    @Serializable
    data class NoteDetail(val noteId: String) : MiuixRoute

    @Serializable
    data class BookGraph(val bookId: String) : MiuixRoute
}
