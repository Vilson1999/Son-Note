package com.example.data.preferences

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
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
    TEXT("Notes"),
    CHECKLIST("Tick Lists")
}

sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfiled : FolderFilter
    data class Folder(val folderId: Long) : FolderFilter
}

enum class SettingFolder(val key: String) {
    APPEARANCE("appearance"),
    LAYOUT_SORTING("layout_sorting"),
    EDITOR_SAVING("editor_saving"),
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
    val autoSaveOnExit: Boolean = true,
    val confirmBeforeDelete: Boolean = true,
    val strikeThroughCompleted: Boolean = true,
    val backupFolderUri: String? = null,
    val backupFolderName: String = "",
    val autoBackupOnSaveAndExit: Boolean = true,
    val lastBackupAt: Long = 0L,
    val expandedFolders: Set<String> = setOf(
        SettingFolder.APPEARANCE.key,
        SettingFolder.BACKUP_STORAGE.key
    )
)
