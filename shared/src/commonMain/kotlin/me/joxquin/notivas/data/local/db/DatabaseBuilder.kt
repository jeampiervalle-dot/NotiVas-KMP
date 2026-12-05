package me.joxquin.notivas.data.local.db

import androidx.room3.RoomDatabase
import me.joxquin.notivas.util.AppDispatchers

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

expect fun getDatabaseBuilder(): RoomDatabase.Builder<NotivasDatabase>

val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        suspend fun safeExec(sql: String) {
            try {
                connection.execSQL(sql)
            } catch (_: Throwable) {}
        }

        // 1. Courses migration
        safeExec("CREATE TABLE IF NOT EXISTS courses_new (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `course_code` TEXT, `enrollment_term_id` INTEGER, `total_weeks` INTEGER NOT NULL DEFAULT 18, `passing_grade` REAL NOT NULL DEFAULT 12.0, PRIMARY KEY(`id`))")
        safeExec("INSERT OR IGNORE INTO courses_new (`id`, `name`, `course_code`, `enrollment_term_id`) SELECT `id`, `name`, `course_code`, `enrollment_term_id` FROM courses")
        safeExec("DROP TABLE courses")
        safeExec("ALTER TABLE courses_new RENAME TO courses")

        // 2. Simulation groups migration
        safeExec("CREATE TABLE IF NOT EXISTS simulation_groups_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `course_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `weight_percentage` REAL NOT NULL, `target_assessments` INTEGER NOT NULL DEFAULT 1, `drop_lowest` INTEGER NOT NULL DEFAULT 0, `min_to_drop` INTEGER NOT NULL DEFAULT 3, `calculation_mode` TEXT NOT NULL DEFAULT 'SIMPLE', `order_index` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`course_id`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        safeExec("INSERT OR IGNORE INTO simulation_groups_new (`id`, `course_id`, `name`, `weight_percentage`) SELECT `id`, `course_id`, `name`, `weight_percentage` FROM simulation_groups")
        safeExec("DROP TABLE simulation_groups")
        safeExec("ALTER TABLE simulation_groups_new RENAME TO simulation_groups")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_groups_course_id` ON `simulation_groups` (`course_id`)")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_groups_order_index` ON `simulation_groups` (`order_index`)")

        // 3. Simulation items migration
        safeExec("CREATE TABLE IF NOT EXISTS simulation_items_new (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `group_id` INTEGER NOT NULL, `canvas_assignment_id` INTEGER, `name` TEXT NOT NULL, `is_placeholder` INTEGER NOT NULL DEFAULT 0, `week_number` INTEGER, `manual_score` REAL, `simulated_score` REAL NOT NULL DEFAULT 0.0, `is_simulated` INTEGER NOT NULL DEFAULT 0, `max_score` REAL NOT NULL DEFAULT 20.0, `internal_weight` REAL NOT NULL DEFAULT 1.0, `order_index` INTEGER NOT NULL DEFAULT 0, FOREIGN KEY(`group_id`) REFERENCES `simulation_groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`canvas_assignment_id`) REFERENCES `assignments`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )")
        safeExec("INSERT OR IGNORE INTO simulation_items_new (`id`, `group_id`, `canvas_assignment_id`, `name`, `is_placeholder`, `simulated_score`, `max_score`) SELECT `id`, `group_id`, `canvas_assignment_id`, `name`, `is_placeholder`, `simulated_score`, `max_score` FROM simulation_items")
        safeExec("DROP TABLE simulation_items")
        safeExec("ALTER TABLE simulation_items_new RENAME TO simulation_items")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_items_group_id` ON `simulation_items` (`group_id`)")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_items_canvas_assignment_id` ON `simulation_items` (`canvas_assignment_id`)")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_items_week_number` ON `simulation_items` (`week_number`)")
        safeExec("CREATE INDEX IF NOT EXISTS `index_simulation_items_order_index` ON `simulation_items` (`order_index`)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("CREATE TABLE IF NOT EXISTS `assignment_drafts` (`assignment_id` INTEGER NOT NULL, `file_name` TEXT NOT NULL, `drive_url` TEXT NOT NULL, `drive_file_id` TEXT, `account_email` TEXT NOT NULL, `detected_template` TEXT, `course_folder` TEXT NOT NULL, `draft_status` TEXT NOT NULL, `last_edited_time` TEXT NOT NULL, `updated_at_timestamp` INTEGER NOT NULL, PRIMARY KEY(`assignment_id`), FOREIGN KEY(`assignment_id`) REFERENCES `assignments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_assignment_drafts_assignment_id` ON `assignment_drafts` (`assignment_id`)")
        } catch (_: Throwable) {}
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("CREATE TABLE IF NOT EXISTS `activity_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `course_code` TEXT, `course_name` TEXT, `timestamp` INTEGER NOT NULL, `target_id` INTEGER, `secondary_id` INTEGER, `extra_info` TEXT, `action_url` TEXT)")
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_logs_timestamp` ON `activity_logs` (`timestamp`)")
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_logs_type` ON `activity_logs` (`type`)")
        } catch (_: Throwable) {}
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("ALTER TABLE `courses` ADD COLUMN `image_url` TEXT")
        } catch (_: Throwable) {}
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `allowed_extensions` TEXT")
        } catch (_: Throwable) {}
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `allowed_attempts` INTEGER")
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `submission_type` TEXT")
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `submission_body` TEXT")
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `submission_url` TEXT")
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `submission_attempt` INTEGER")
            connection.execSQL("ALTER TABLE `assignments` ADD COLUMN `submission_attachments` TEXT")
        } catch (_: Throwable) {}
    }
}


val MIGRATION_7_8 = object : Migration(7, 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("CREATE TABLE IF NOT EXISTS `books` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `created_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            connection.execSQL("CREATE TABLE IF NOT EXISTS `notes` (`id` TEXT NOT NULL, `book_id` TEXT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `pdf_path` TEXT, `pdf_name` TEXT, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            connection.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_book_id` ON `notes` (`book_id`)")
        } catch (_: Throwable) {}
    }
}


val MIGRATION_8_9 = object : Migration(8, 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        try {
            connection.execSQL("ALTER TABLE `notes` ADD COLUMN `parent_note_id` TEXT")
        } catch (_: Throwable) {}
    }
}

fun createRoomDatabase(
    builder: RoomDatabase.Builder<NotivasDatabase> = getDatabaseBuilder()
): NotivasDatabase {
    return builder
        .setQueryCoroutineContext(AppDispatchers.IO)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
        .fallbackToDestructiveMigration(dropAllTables = true)
        .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
        .build()
}
