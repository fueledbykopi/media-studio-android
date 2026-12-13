package com.mediastudio.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediastudio.app.ui.components.IosFloatingNavBar
import com.mediastudio.app.ui.components.IosNavItem
import com.mediastudio.app.ui.editor.EditorScreen
import com.mediastudio.app.ui.screens.IdeasTeleprompterScreen
import com.mediastudio.app.ui.screens.PresetsCloudScreen
import com.mediastudio.app.ui.screens.ProjectsHomeScreen
import com.mediastudio.app.ui.screens.QueueSettingsScreen
import com.mediastudio.app.ui.theme.AppleMediaStudioTheme
import com.mediastudio.app.viewmodel.EditorViewModel
import com.mediastudio.app.viewmodel.StudioUiState
import com.mediastudio.app.viewmodel.StudioViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MediaStudioRootApp(
                onShareFile = { file -> shareRenderedFile(file) },
            )
        }
    }

    private fun shareRenderedFile(file: File) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }
}

@Composable
fun MediaStudioRootApp(
    onShareFile: (File) -> Unit,
    editorVm: EditorViewModel = viewModel(),
    legacyVm: StudioViewModel = viewModel(),
) {
    val edState by editorVm.uiState.collectAsStateWithLifecycle()
    val legState by legacyVm.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf("projects") }
    var pendingOverlayChroma by remember { mutableStateOf(false) }

    val newProjectPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) editorVm.createProjectFromUri(uri)
    }
    val appendClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) editorVm.appendVideoClip(uri)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) editorVm.addAudioFromUri(uri)
    }
    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) editorVm.addOverlayFromUri(uri, chromaKey = pendingOverlayChroma)
    }
    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { _ ->
        editorVm.setStatus("LUT selection ready")
    }

    val navItems = remember {
        listOf(
            IosNavItem("projects", "Projects", Icons.Rounded.MovieCreation),
            IosNavItem("ideas", "Ideas", Icons.Rounded.Lightbulb),
            IosNavItem("templates", "Templates", Icons.Rounded.AutoAwesome),
            IosNavItem("settings", "Settings", Icons.Rounded.Settings),
        )
    }

    AppleMediaStudioTheme(themeMode = edState.settings.themeMode) {
        val openProject = edState.activeProject
        if (openProject != null) {
            EditorScreen(
                project = openProject,
                state = edState,
                viewModel = editorVm,
                onBack = { editorVm.closeProject() },
                onAppendClip = { appendClipPicker.launch("video/*") },
                onPickAudio = { audioPicker.launch("audio/*") },
                onPickOverlay = { chroma ->
                    pendingOverlayChroma = chroma
                    overlayPicker.launch("*/*")
                },
                onPickLut = { lutPicker.launch("*/*") },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                when (currentTab) {
                    "projects" -> ProjectsHomeScreen(
                        state = edState,
                        onNewProject = { newProjectPicker.launch("video/*") },
                        onOpenProject = { editorVm.openProject(it) },
                        onDeleteProject = { editorVm.deleteProject(it) },
                        onOpenIdeas = { currentTab = "ideas" },
                        onOpenTemplates = { currentTab = "templates" },
                        onToggleTheme = { editorVm.cycleLightDark() },
                        onDismissStatus = { editorVm.setStatus(null) },
                    )
                    "ideas" -> IdeasTeleprompterScreen(
                        state = edState,
                        onSaveIdea = { id, t, b, tag -> editorVm.saveIdea(id, t, b, tag) },
                        onDeleteIdea = { editorVm.deleteIdea(it) },
                    )
                    "templates" -> PresetsCloudScreen(
                        state = StudioUiState(settings = edState.settings),
                        onApplyPreset = { preset ->
                            val first = edState.projects.firstOrNull()
                            if (first != null) {
                                editorVm.openProject(first)
                                editorVm.applyColorPreset(preset)
                            } else {
                                newProjectPicker.launch("video/*")
                            }
                        },
                        onDispatchCloud = { mode, comp, ratio, theme, title, sub, eye, wm ->
                            editorVm.dispatchCloudRemotion(mode, comp, ratio, theme, title, sub, eye, wm)
                        },
                    )
                    "settings" -> QueueSettingsScreen(
                        state = legState.copy(
                            settings = edState.settings,
                            recentOutputs = edState.recentOutputs,
                            cacheFileCount = edState.cacheCount,
                            cacheBytes = edState.cacheBytes,
                        ),
                        viewModel = legacyVm,
                        onShareFile = onShareFile,
                    )
                }

                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    IosFloatingNavBar(
                        items = navItems,
                        currentRoute = currentTab,
                        onSelect = { currentTab = it },
                    )
                }
            }
        }
    }
}
