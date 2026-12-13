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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Queue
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
import com.mediastudio.app.model.ToolId
import com.mediastudio.app.ui.components.IosFloatingNavBar
import com.mediastudio.app.ui.components.IosNavItem
import com.mediastudio.app.ui.screens.PresetsCloudScreen
import com.mediastudio.app.ui.screens.QueueSettingsScreen
import com.mediastudio.app.ui.screens.StudioHomeScreen
import com.mediastudio.app.ui.screens.ToolWorkspaceScreen
import com.mediastudio.app.ui.screens.ToolsScreen
import com.mediastudio.app.ui.theme.AppleMediaStudioTheme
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
    viewModel: StudioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf("studio") }
    var activeTool by remember { mutableStateOf<ToolId?>(null) }

    val primaryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importPrimaryMedia(uri)
    }
    val secondaryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importSecondaryMedia(uri)
    }

    val navItems = remember {
        listOf(
            IosNavItem("studio", "Studio", Icons.Rounded.Home),
            IosNavItem("tools", "Tools", Icons.Rounded.Build),
            IosNavItem("presets", "Presets", Icons.Rounded.AutoAwesome),
            IosNavItem("queue", "Queue", Icons.Rounded.Queue),
        )
    }

    AppleMediaStudioTheme(themeMode = state.settings.themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            val openTool = activeTool
            if (openTool != null) {
                ToolWorkspaceScreen(
                    tool = openTool,
                    state = state,
                    viewModel = viewModel,
                    onBack = { activeTool = null },
                    onPickPrimary = { primaryPicker.launch("*/*") },
                    onPickSecondary = { secondaryPicker.launch("*/*") },
                )
            } else {
                when (currentTab) {
                    "studio" -> StudioHomeScreen(
                        state = state,
                        onPickMedia = { primaryPicker.launch("*/*") },
                        onToggleTheme = { viewModel.cycleLightDark() },
                        onScrub = { viewModel.scrubTo(it) },
                        onOpenTool = { activeTool = it },
                        onApplyPreset = { viewModel.applyPreset(it) },
                        onCancelRender = { viewModel.cancelActiveRender() },
                        onDismissBanner = { viewModel.clearBanner() },
                    )
                    "tools" -> ToolsScreen(
                        onOpenTool = { activeTool = it },
                    )
                    "presets" -> PresetsCloudScreen(
                        state = state,
                        onApplyPreset = { viewModel.applyPreset(it) },
                        onDispatchCloud = { mode, comp, ratio, theme, title, sub, eye, wm ->
                            viewModel.dispatchCloudRemotion(mode, comp, ratio, theme, title, sub, eye, wm)
                        },
                    )
                    "queue" -> QueueSettingsScreen(
                        state = state,
                        viewModel = viewModel,
                        onShareFile = onShareFile,
                    )
                }
            }

            if (activeTool == null) {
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
