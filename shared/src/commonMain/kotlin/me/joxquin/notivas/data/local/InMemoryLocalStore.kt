package me.joxquin.notivas.data.local

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import me.joxquin.notivas.data.local.db.NotivasDatabase
import me.joxquin.notivas.data.local.db.createRoomDatabase
import me.joxquin.notivas.data.local.db.entities.AssignmentEntity
import me.joxquin.notivas.data.local.db.entities.CopilotMessageEntity
import me.joxquin.notivas.data.local.db.entities.CopilotSessionEntity
import me.joxquin.notivas.data.local.db.entities.CourseEntity
import me.joxquin.notivas.data.local.db.entities.PlannerItemEntity
import me.joxquin.notivas.data.local.db.entities.SimulationGroupEntity
import me.joxquin.notivas.data.local.db.entities.SimulationItemEntity
import me.joxquin.notivas.data.model.Assignment
import me.joxquin.notivas.data.model.CopilotMessage
import me.joxquin.notivas.data.model.CopilotSession
import me.joxquin.notivas.data.model.Course
import me.joxquin.notivas.data.model.PlannerItem
import me.joxquin.notivas.data.model.SimulationGroup
import me.joxquin.notivas.data.model.SimulationGroupWithItems
import me.joxquin.notivas.data.model.SimulationItem
import me.joxquin.notivas.data.model.UserProfile
import me.joxquin.notivas.util.AppDispatchers
import me.joxquin.notivas.util.DateTimeUtil

/**
 * Almacén de datos respaldado por SQLite mediante Room Multiplatform.
 * Mantiene compatibilidad total con la API reactiva y ejecuta operaciones atómicas en SQLite.
 */
class InMemoryLocalStore(
    val database: NotivasDatabase = createRoomDatabase(),
    private val scope: CoroutineScope = CoroutineScope(AppDispatchers.IO)
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val userProfileFile: String by lazy {
        "${FileStorageProvider.getAppDataDirectory()}/notivas_profile.json"
    }

    // ─── Perfil de Usuario ──────────────────────────────────────────────────
    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: Flow<UserProfile?> = _userProfile.asStateFlow()

    init {
        scope.launch {
            try {
                val cached = PlatformFileSystem.readString(userProfileFile)
                if (!cached.isNullOrBlank()) {
                    val profile = json.decodeFromString(UserProfile.serializer(), cached)
                    _userProfile.value = profile
                }
            } catch (_: Throwable) {}
        }
    }

    fun getUserProfileOnce(): UserProfile? = _userProfile.value

    fun saveUserProfile(profile: UserProfile) {
        _userProfile.value = profile
        scope.launch {
            try {
                PlatformFileSystem.writeString(userProfileFile, json.encodeToString(UserProfile.serializer(), profile))
            } catch (_: Exception) {}
        }
    }

    fun clearUserProfile() {
        _userProfile.value = null
        scope.launch {
            try {
                PlatformFileSystem.deleteFile(userProfileFile)
            } catch (_: Exception) {}
        }
    }

    // ─── Cursos (Room) ──────────────────────────────────────────────────────
    val courses: Flow<List<Course>> = database.courseDao().observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    private val coursesState: StateFlow<List<Course>> = courses.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    fun getAllCourses(): Flow<List<Course>> = courses

    fun getCourseList(): List<Course> = coursesState.value

    fun upsertCourses(newCourses: List<Course>) {
        scope.launch {
            database.courseDao().upsert(newCourses.map { CourseEntity.fromDomain(it) })
        }
    }

    fun syncCourses(activeCourses: List<Course>) {
        scope.launch {
            if (activeCourses.isEmpty()) return@launch
            // Canvas no conoce semanas ni nota mínima: conservar las que el usuario configuró.
            val existing = database.courseDao().getAll().associateBy { it.id }
            database.courseDao().upsert(activeCourses.map { course ->
                val local = existing[course.id]
                CourseEntity.fromDomain(
                    if (local == null) course
                    else course.copy(
                        totalWeeks = local.totalWeeks,
                        passingGrade = local.passingGrade,
                        imageUrl = local.imageUrl?.takeIf { it.isNotBlank() } ?: course.imageUrl
                    )
                )
            })
            database.courseDao().deleteNotIn(activeCourses.map { it.id })
        }
    }

    fun deleteCourses() {
        scope.launch {
            database.courseDao().deleteAll()
        }
    }

    // ─── Tareas / Assignments (Room) ────────────────────────────────────────
    val assignments: Flow<List<Assignment>> = database.assignmentDao().observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    private val assignmentsState: StateFlow<List<Assignment>> = assignments.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    fun getAllAssignments(): Flow<List<Assignment>> = assignments

    fun getAssignmentList(): List<Assignment> = assignmentsState.value

    fun getAssignmentsByCourse(courseId: Long): Flow<List<Assignment>> =
        database.assignmentDao().observeByCourse(courseId).map { list ->
            list.map { it.toDomain() }
        }

    fun getAssignmentsForCourseOnce(courseId: Long): List<Assignment> =
        assignmentsState.value.filter { it.courseId == courseId }

    suspend fun getAssignmentById(id: Long): Assignment? {
        return database.assignmentDao().getById(id)?.toDomain()
    }

    fun insertAssignments(items: List<Assignment>) {
        scope.launch {
            val existingList = database.assignmentDao().getAll()
            val existingMap = existingList.associateBy { it.id }

            val entitiesToUpsert = items.map { item ->
                val baseEntity = AssignmentEntity.fromDomain(item)
                val existing = existingMap[item.id]
                if (existing != null) {
                    baseEntity.copy(
                        notificationSent = existing.notificationSent || item.notificationSent,
                        notified24h = existing.notified24h || item.notified24h,
                        notified3h = existing.notified3h || item.notified3h,
                        notified30m = existing.notified30m || item.notified30m
                    )
                } else {
                    baseEntity
                }
            }
            database.assignmentDao().upsert(entitiesToUpsert)
        }
    }

    fun updateNotificationSent(id: Long, sent: Boolean) {
        scope.launch {
            database.assignmentDao().updateNotificationSent(id, sent)
        }
    }

    fun markNotified24h(id: Long) {
        scope.launch {
            database.assignmentDao().markNotified24h(id)
        }
    }

    fun markNotified3h(id: Long) {
        scope.launch {
            database.assignmentDao().markNotified3h(id)
        }
    }

    fun markNotified30m(id: Long) {
        scope.launch {
            database.assignmentDao().markNotified30m(id)
        }
    }

    fun markAssignmentCompleted(id: Long, completed: Boolean = true) {
        scope.launch {
            val status = if (completed) "completed" else "upcoming"
            database.assignmentDao().updateCompletionStatus(id, completed, status)
        }
    }

    suspend fun deleteAssignmentById(id: Long) {
        database.assignmentDao().deleteById(id)
    }

    fun deleteAssignments() {
        scope.launch {
            database.assignmentDao().deleteAll()
        }
    }

    // ─── Borradores Google Drive (Room) ─────────────────────────────────────
    fun observeDraftByAssignmentId(assignmentId: Long): Flow<me.joxquin.notivas.data.local.db.entities.AssignmentDraftEntity?> =
        database.assignmentDraftDao().observeByAssignmentId(assignmentId)

    fun observeAllDrafts(): Flow<List<me.joxquin.notivas.data.local.db.entities.AssignmentDraftEntity>> =
        database.assignmentDraftDao().observeAll()

    suspend fun getDraftByAssignmentId(assignmentId: Long): me.joxquin.notivas.data.local.db.entities.AssignmentDraftEntity? =
        database.assignmentDraftDao().getByAssignmentId(assignmentId)

    fun saveAssignmentDraft(draft: me.joxquin.notivas.data.local.db.entities.AssignmentDraftEntity) {
        scope.launch {
            database.assignmentDraftDao().upsert(draft)
        }
    }

    suspend fun deleteAssignmentDraft(assignmentId: Long) {
        database.assignmentDraftDao().deleteByAssignmentId(assignmentId)
    }

    suspend fun deleteAllAssignmentDrafts() {
        database.assignmentDraftDao().deleteAll()
    }

    // ─── Registro de Actividad Reciente (Room) ──────────────────────────────
    fun observeActivityLogs(): Flow<List<me.joxquin.notivas.data.local.db.entities.ActivityLogEntity>> =
        database.activityLogDao().observeAll()

    fun observeActivityLogsByType(type: String): Flow<List<me.joxquin.notivas.data.local.db.entities.ActivityLogEntity>> =
        database.activityLogDao().observeByType(type)

    fun saveActivityLog(log: me.joxquin.notivas.data.local.db.entities.ActivityLogEntity) {
        scope.launch {
            database.activityLogDao().insert(log)
        }
    }

    fun saveActivityLogs(logs: List<me.joxquin.notivas.data.local.db.entities.ActivityLogEntity>) {
        scope.launch {
            database.activityLogDao().insertAll(logs)
        }
    }

    suspend fun countActivityLogs(): Int =
        database.activityLogDao().count()

    suspend fun clearActivityLogs() {
        database.activityLogDao().deleteAll()
    }

    // ─── Agenda y Planificación (Room) ──────────────────────────────────────
    val plannerItems: Flow<List<PlannerItem>> = database.plannerDao().observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    fun getAllPlannerItems(): Flow<List<PlannerItem>> = plannerItems

    fun getPlannerItemsByCourse(courseId: Long): Flow<List<PlannerItem>> =
        database.plannerDao().observeAll().map { list ->
            list.filter { it.courseId == courseId }.map { it.toDomain() }
        }

    fun insertPlannerItems(items: List<PlannerItem>) {
        scope.launch {
            database.plannerDao().upsert(items.map { PlannerItemEntity.fromDomain(it) })
        }
    }

    fun deletePlannerItems() {
        scope.launch {
            database.plannerDao().deleteAll()
        }
    }

    // ─── Simulador de Notas (Room) ──────────────────────────────────────────
    fun getGroupsWithItemsByCourse(courseId: Long): Flow<List<SimulationGroupWithItems>> =
        database.simulationDao().observeGroupsWithItems(courseId).map { relations ->
            relations.map { it.toDomain() }
        }

    suspend fun insertGroup(group: SimulationGroup): Long {
        val groupEntity = SimulationGroupEntity.fromDomain(group)
        return database.simulationDao().insertGroup(groupEntity)
    }

    fun updateGroup(group: SimulationGroup) {
        scope.launch {
            database.simulationDao().updateGroup(SimulationGroupEntity.fromDomain(group))
        }
    }

    fun deleteGroup(group: SimulationGroup) {
        scope.launch {
            database.simulationDao().deleteGroup(group.id)
        }
    }

    suspend fun insertItem(item: SimulationItem): Long {
        val itemEntity = SimulationItemEntity.fromDomain(item)
        return database.simulationDao().insertItem(itemEntity)
    }

    fun updateItem(item: SimulationItem) {
        scope.launch {
            database.simulationDao().updateItem(SimulationItemEntity.fromDomain(item))
        }
    }

    fun deleteItem(item: SimulationItem) {
        scope.launch {
            database.simulationDao().deleteItem(item.id)
        }
    }

    fun updateItemScore(itemId: Long, score: Float, isSimulated: Boolean = true) {
        scope.launch {
            val allItems = database.simulationDao().getAllItems()
            val existing = allItems.find { it.id == itemId } ?: return@launch
            database.simulationDao().updateItem(
                existing.copy(
                    simulatedScore = score,
                    isSimulated = isSimulated
                )
            )
        }
    }

    fun linkItemWithCanvasAssignment(itemId: Long, canvasAssignmentId: Long, name: String, manualScore: Float? = null) {
        scope.launch {
            val allItems = database.simulationDao().getAllItems()
            val existing = allItems.find { it.id == itemId } ?: return@launch
            database.simulationDao().updateItem(
                existing.copy(
                    canvasAssignmentId = canvasAssignmentId,
                    isPlaceholder = false,
                    name = name,
                    manualScore = manualScore ?: existing.manualScore
                )
            )
        }
    }

    suspend fun getAllGroupsWithItemsList(): List<SimulationGroupWithItems> {
        return database.simulationDao().getAllGroupsWithItems().map { it.toDomain() }
    }

    suspend fun deleteAllSimulationGroups() {
        database.simulationDao().deleteAllGroups()
        database.simulationDao().deleteAllItems()
    }

    suspend fun replaceMultipleCourseGroups(
        courseUpdates: List<Pair<Course, List<SimulationGroupWithItems>>>
    ) {
        courseUpdates.forEach { (course, groupsWithItems) ->
            database.courseDao().upsert(CourseEntity.fromDomain(course))
            database.simulationDao().replaceGroupsForCourse(course.id, groupsWithItems)
        }
    }

    fun replaceCourseGroupsWithTemplate(
        course: Course,
        groupsWithItems: List<SimulationGroupWithItems>
    ) {
        scope.launch {
            database.courseDao().upsert(CourseEntity.fromDomain(course))
            database.simulationDao().replaceGroupsForCourse(course.id, groupsWithItems)
        }
    }

    fun createGroupWithItems(
        group: SimulationGroup,
        items: List<SimulationItem>
    ) {
        scope.launch {
            val groupEntity = SimulationGroupEntity.fromDomain(group.copy(id = 0L))
            val groupId = database.simulationDao().insertGroup(groupEntity)
            val itemEntities = items.map { SimulationItemEntity.fromDomain(it.copy(id = 0L, groupId = groupId)) }
            database.simulationDao().insertItems(itemEntities)
        }
    }


    // ─── Copilot Chat (Room) ────────────────────────────────────────────────
    fun getAllSessions(): Flow<List<CopilotSession>> =
        database.copilotChatDao().observeSessions().map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getSessionById(sessionId: String): CopilotSession? {
        return database.copilotChatDao().getSessionById(sessionId)?.toDomain()
    }

    fun getMessagesForSession(sessionId: String): Flow<List<CopilotMessage>> =
        database.copilotChatDao().observeMessages(sessionId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getMessagesForSessionOnce(sessionId: String): List<CopilotMessage> {
        return database.copilotChatDao().getMessages(sessionId).map { it.toDomain() }
    }

    suspend fun insertSession(session: CopilotSession) {
        database.copilotChatDao().upsertSession(CopilotSessionEntity.fromDomain(session))
    }

    suspend fun insertMessage(message: CopilotMessage) {
        database.copilotChatDao().insertMessage(CopilotMessageEntity.fromDomain(message))
    }

    suspend fun insertMessages(messages: List<CopilotMessage>) {
        database.copilotChatDao().insertMessages(messages.map { CopilotMessageEntity.fromDomain(it) })
    }

    suspend fun updateSessionTitle(sessionId: String, newTitle: String, updatedAt: Long = DateTimeUtil.nowEpochMillis()) {
        val session = database.copilotChatDao().getSessionById(sessionId) ?: return
        database.copilotChatDao().upsertSession(session.copy(title = newTitle, updatedAt = updatedAt))
    }

    suspend fun updateSessionTokens(sessionId: String, tokens: Int, updatedAt: Long = DateTimeUtil.nowEpochMillis()) {
        val session = database.copilotChatDao().getSessionById(sessionId) ?: return
        database.copilotChatDao().upsertSession(session.copy(totalTokens = tokens, updatedAt = updatedAt))
    }

    suspend fun updateSessionTimestamp(sessionId: String, updatedAt: Long = DateTimeUtil.nowEpochMillis()) {
        val session = database.copilotChatDao().getSessionById(sessionId) ?: return
        database.copilotChatDao().upsertSession(session.copy(updatedAt = updatedAt))
    }

    suspend fun deleteSession(sessionId: String) {
        database.copilotChatDao().deleteSession(sessionId)
    }

    suspend fun deleteMessagesForSession(sessionId: String) {
        database.copilotChatDao().deleteMessagesForSession(sessionId)
    }

    suspend fun deleteAllSessions() {
        database.copilotChatDao().deleteAllSessions()
        database.copilotChatDao().deleteAllMessages()
    }

    // ─── Inicialización ─────────────────────────────────────────────────────
    init {
        scope.launch {
            loadUserProfile()
        }
    }

    private fun loadUserProfile() {
        try {
            val content = PlatformFileSystem.readString(userProfileFile) ?: return
            _userProfile.value = json.decodeFromString<UserProfile>(content)
        } catch (_: Exception) {}
    }

    suspend fun clearDiskStorage() {
        // Cierra sesión de Canvas: limpia datos descargados/vinculados a la cuenta.
        // Los libros y notas son contenido local del usuario y no deben borrarse aquí.
        database.courseDao().deleteAll()
        database.assignmentDao().deleteAll()
        database.assignmentDraftDao().deleteAll()
        database.activityLogDao().deleteAll()
        database.copilotChatDao().deleteAllSessions()
        database.copilotChatDao().deleteAllMessages()
        database.simulationDao().deleteAllGroups()
        database.simulationDao().deleteAllItems()
        database.plannerDao().deleteAll()
        clearUserProfile()
    }
}


