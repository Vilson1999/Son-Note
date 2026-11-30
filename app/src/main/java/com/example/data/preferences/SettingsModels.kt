package com.example.data.preferences

enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class ViewMode(val label: String) {
    LIST("List"),
    GRID("Grid")
}

enum class SortOrder(val label: String) {
    UPDATED_DESC("Newest Edited"),
    UPDATED_ASC("Oldest Edited"),
    CREATED_DESC("Newest Created"),
    TITLE_ASC("Title A–Z")
}

enum class HeadingSize(val label: String) {
    LARGE("Large"),
    EXTRA_LARGE("Extra Large")
}

enum class NoteFilterType(val label: String) {
    ALL("All"),
    NOTES("Notes"),
    CHECKLISTS("Tick Lists")
}

const val DEFAULT_GRID_ROWS = 3
const val DEFAULT_GRID_COLUMNS = 2
val AVAILABLE_GRID_ROWS = listOf(1, 2, 3, 4, 5)
val AVAILABLE_GRID_COLUMNS = listOf(1, 2, 3, 4)

enum class SettingFolder(val key: String) {
    APPEARANCE("appearance"),
    GRID_VIEW("grid_view"),
    BACKUP_STORAGE("backup_storage"),
    ABOUT_PRIVACY("about_privacy")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val viewMode: ViewMode = ViewMode.LIST,
    val sortOrder: SortOrder = SortOrder.UPDATED_DESC,
    val dynamicColor: Boolean = false,
    val showPaperTints: Boolean = true,
    val showTagsOnCards: Boolean = true,
    val showChecklistPreview: Boolean = true,
    val headingSize: HeadingSize = HeadingSize.EXTRA_LARGE,
    val gridRows: Int = DEFAULT_GRID_ROWS,
    val gridColumns: Int = DEFAULT_GRID_COLUMNS,
    val autoSaveOnExit: Boolean = true,
    val confirmBeforeDelete: Boolean = true,
    val strikeThroughCompleted: Boolean = true,
    val backupFolderUri: String? = null,
    val backupFolderName: String = "",
    val autoBackupOnSaveAndExit: Boolean = true,
    val lastBackupAt: Long = 0L,
    val expandedFolders: Set<String> = setOf(
        SettingFolder.APPEARANCE.key,
        SettingFolder.GRID_VIEW.key,
        SettingFolder.BACKUP_STORAGE.key
    )
)
