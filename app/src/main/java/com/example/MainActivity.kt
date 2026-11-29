package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.NoteType
import com.example.data.preferences.AppSettings
import com.example.ui.editor.NoteEditorScreen
import com.example.ui.editor.NoteEditorViewModel
import com.example.ui.notes.NotesListScreen
import com.example.ui.notes.NotesListViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.FolioTheme

private object FolioRoutes {
    const val NOTES_LIST = "notes_list"
    const val NOTE_EDITOR = "note_editor?noteId={noteId}&noteType={noteType}&folderId={folderId}"
    const val SETTINGS = "settings"

    fun editorRoute(
        noteId: Long = 0L,
        noteType: NoteType = NoteType.TEXT,
        folderId: Long? = null
    ): String {
        val safeFolderId = folderId ?: 0L
        return "note_editor?noteId=$noteId&noteType=${noteType.name}&folderId=$safeFolderId"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FolioApplication

        setContent {
            val settings by app.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val lifecycleOwner = LocalLifecycleOwner.current

            // Auto-backup notes when leaving or exiting the app
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        app.backupManager.triggerAutoBackupAsync()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            FolioTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = FolioRoutes.NOTES_LIST,
                    enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                    exitTransition = { fadeOut() },
                    popEnterTransition = { EnterTransition.None + fadeIn() },
                    popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } }
                ) {
                    composable(FolioRoutes.NOTES_LIST) {
                        val listViewModel: NotesListViewModel = viewModel(
                            factory = NotesListViewModel.Factory(
                                notesRepository = app.notesRepository,
                                settingsRepository = app.settingsRepository
                            )
                        )
                        NotesListScreen(
                            viewModel = listViewModel,
                            noteExporter = app.noteExporter,
                            onCreateNote = { noteType, folderId ->
                                navController.navigate(
                                    FolioRoutes.editorRoute(
                                        noteId = 0L,
                                        noteType = noteType,
                                        folderId = folderId
                                    )
                                )
                            },
                            onOpenNote = { noteId ->
                                navController.navigate(
                                    FolioRoutes.editorRoute(noteId = noteId, noteType = NoteType.TEXT)
                                )
                            },
                            onOpenSettings = {
                                navController.navigate(FolioRoutes.SETTINGS)
                            }
                        )
                    }

                    composable(
                        route = FolioRoutes.NOTE_EDITOR,
                        arguments = listOf(
                            navArgument("noteId") {
                                type = NavType.LongType
                                defaultValue = 0L
                            },
                            navArgument("noteType") {
                                type = NavType.StringType
                                defaultValue = NoteType.TEXT.name
                            },
                            navArgument("folderId") {
                                type = NavType.LongType
                                defaultValue = 0L
                            }
                        )
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                        val noteTypeName = backStackEntry.arguments?.getString("noteType")
                            ?: NoteType.TEXT.name
                        val noteType = runCatching { NoteType.valueOf(noteTypeName) }
                            .getOrDefault(NoteType.TEXT)
                        val rawFolderId = backStackEntry.arguments?.getLong("folderId") ?: 0L
                        val initialFolderId = rawFolderId.takeIf { it > 0L }

                        val editorViewModel: NoteEditorViewModel = viewModel(
                            key = "editor_${noteId}_${noteType.name}_${initialFolderId ?: 0L}",
                            factory = NoteEditorViewModel.Factory(
                                noteId = noteId,
                                noteType = noteType,
                                initialFolderId = initialFolderId,
                                notesRepository = app.notesRepository,
                                settingsRepository = app.settingsRepository,
                                backupManager = app.backupManager
                            )
                        )

                        NoteEditorScreen(
                            viewModel = editorViewModel,
                            noteExporter = app.noteExporter,
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(FolioRoutes.SETTINGS) {
                        val settingsViewModel: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(
                                settingsRepository = app.settingsRepository,
                                notesRepository = app.notesRepository,
                                backupManager = app.backupManager
                            )
                        )
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            onNavigateBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}
