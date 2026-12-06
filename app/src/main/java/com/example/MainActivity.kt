package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.IntentCompat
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
import com.example.data.backup.RestoreResult
import com.example.data.local.NoteType
import com.example.ui.components.LocalWaterDropUiEnabled
import com.example.ui.editor.NoteEditorScreen
import com.example.ui.editor.NoteEditorViewModel
import com.example.ui.notes.NotesListScreen
import com.example.ui.notes.NotesListViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.FolioTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow

private object FolioRoutes {
    const val SPLASH = "splash"
    const val NOTES_LIST = "notes_list"
    const val NOTE_EDITOR = "note_editor?noteId={noteId}&noteType={noteType}"
    const val SETTINGS = "settings"

    fun editorRoute(
        noteId: Long = 0L,
        noteType: NoteType = NoteType.TEXT
    ): String {
        return "note_editor?noteId=$noteId&noteType=${noteType.name}"
    }
}

private sealed interface ExternalOpenRequest {
    data class FileUri(val uri: Uri) : ExternalOpenRequest
    data class PlainText(val subject: String?, val body: String) : ExternalOpenRequest
}

class MainActivity : ComponentActivity() {

    private val externalOpenRequests = Channel<ExternalOpenRequest>(Channel.BUFFERED)
    @Volatile
    private var hasInitialExternalRequest = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialExternalRequest = parseExternalIntent(intent)
        if (initialExternalRequest != null) {
            hasInitialExternalRequest = true
            externalOpenRequests.trySend(initialExternalRequest)
            intent?.action = null
        }

        val app = application as FolioApplication

        setContent {
            val settings by app.settingsRepository.settingsState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            val startDestination = remember {
                if (hasInitialExternalRequest) FolioRoutes.NOTES_LIST else FolioRoutes.SPLASH
            }
            val navController = rememberNavController()

            LaunchedEffect(Unit) {
                val scanResult = app.backupManager.syncOnStartup()
                if (scanResult is RestoreResult.Success && scanResult.restoredNotes > 0) {
                    Toast.makeText(
                        this@MainActivity,
                        "Loaded ${scanResult.restoredNotes} previous note(s)",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                app.backupManager.triggerAutoBackupAsync()
            }

            LaunchedEffect(Unit) {
                externalOpenRequests.receiveAsFlow().collect { request ->
                    val result = when (request) {
                        is ExternalOpenRequest.FileUri -> app.backupManager.importExternalTextUri(request.uri)
                        is ExternalOpenRequest.PlainText -> app.backupManager.importSharedPlainText(
                            subject = request.subject,
                            body = request.body
                        )
                    }
                    result.onSuccess { noteId ->
                        navController.currentBackStackEntryFlow.first()
                        val currentRoute = navController.currentBackStackEntry?.destination?.route
                        if (currentRoute == FolioRoutes.SPLASH) {
                            navController.navigate(FolioRoutes.NOTES_LIST) {
                                popUpTo(FolioRoutes.SPLASH) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                        navController.navigate(
                            FolioRoutes.editorRoute(noteId = noteId, noteType = NoteType.TEXT)
                        ) {
                            popUpTo(FolioRoutes.NOTES_LIST) { inclusive = false }
                        }
                    }.onFailure { err ->
                        Toast.makeText(
                            this@MainActivity,
                            err.localizedMessage ?: "Unable to open text file",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) {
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
                materialDesignThemeEnabled = settings.materialDesignThemeEnabled
            ) {
                CompositionLocalProvider(
                    LocalWaterDropUiEnabled provides settings.waterDropUiEnabled
                ) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                    exitTransition = { fadeOut() },
                    popEnterTransition = { EnterTransition.None + fadeIn() },
                    popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } }
                ) {
                    composable(
                        route = FolioRoutes.SPLASH,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { fadeOut() }
                    ) {
                        SplashScreen(
                            onFinished = {
                                navController.navigate(FolioRoutes.NOTES_LIST) {
                                    popUpTo(FolioRoutes.SPLASH) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(FolioRoutes.NOTES_LIST) {
                        val listViewModel: NotesListViewModel = viewModel(
                            factory = NotesListViewModel.Factory(
                                notesRepository = app.notesRepository,
                                settingsRepository = app.settingsRepository,
                                backupManager = app.backupManager
                            )
                        )
                        NotesListScreen(
                            viewModel = listViewModel,
                            noteExporter = app.noteExporter,
                            onCreateNote = { noteType ->
                                navController.navigate(
                                    FolioRoutes.editorRoute(
                                        noteId = 0L,
                                        noteType = noteType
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
                            }
                        )
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                        val noteTypeName = backStackEntry.arguments?.getString("noteType")
                            ?: NoteType.TEXT.name
                        val noteType = runCatching { NoteType.valueOf(noteTypeName) }
                            .getOrDefault(NoteType.TEXT)

                        val editorViewModel: NoteEditorViewModel = viewModel(
                            key = "editor_${noteId}_${noteType.name}",
                            factory = NoteEditorViewModel.Factory(
                                noteId = noteId,
                                noteType = noteType,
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseExternalIntent(intent)?.let { request ->
            externalOpenRequests.trySend(request)
            intent.action = null
        }
    }

    override fun onStop() {
        super.onStop()
        (application as FolioApplication).flushAllChangesOnExit()
    }

    private fun parseExternalIntent(intent: Intent?): ExternalOpenRequest? {
        if (intent == null) return null
        val clipUri = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
        return when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                (intent.data ?: clipUri)?.let { ExternalOpenRequest.FileUri(it) }
            }
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                ) ?: clipUri ?: intent.data
                if (streamUri != null) {
                    ExternalOpenRequest.FileUri(streamUri)
                } else {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                    if (!text.isNullOrBlank()) {
                        ExternalOpenRequest.PlainText(
                            subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
                            body = text
                        )
                    } else {
                        null
                    }
                }
            }
            else -> null
        }
    }
}

