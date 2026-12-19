package com.enderminecraft.nxu8emu

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.enderminecraft.nxu8emu.ui.CasioEmuTheme
import com.enderminecraft.nxu8emu.ui.FloatingToolPill
import com.enderminecraft.nxu8emu.ui.KeyboardToolbar
import com.enderminecraft.nxu8emu.ui.ModelBrowserScreen
import com.enderminecraft.nxu8emu.ui.SettingsSheet
import org.libsdl.app.SDLActivity
import java.io.File

class MainActivity : SDLActivity(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    companion object {
        private const val REQ_IMPORT_DOCUMENT = 1001
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val appViewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = appViewModelStore

    // SDL2 and SDL2_image are linked statically into libmain.so
    override fun getLibraries(): Array<String> = arrayOf("main")

    override fun onCreate(savedInstanceState: Bundle?) {
        savedStateController.performAttach()
        savedStateController.performRestore(savedInstanceState)
        syncAssetsIfNeeded()
        super.onCreate(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        NativeBridge.onVibrateRequested = { ms -> vibrate(ms) }
        NativeBridge.onShareRequested = { path -> shareFile(path) }
        NativeBridge.onImportRequested = { launchImportPicker() }

        pushSystemTheme()

        val root = mLayout ?: return
        root.setViewTreeLifecycleOwner(this)
        root.setViewTreeSavedStateRegistryOwner(this)
        root.setViewTreeViewModelStoreOwner(this)

        val composeOverlay = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@MainActivity)
            setViewTreeSavedStateRegistryOwner(this@MainActivity)
            setViewTreeViewModelStoreOwner(this@MainActivity)
            setContent {
                val uiState by NativeBridge.state.collectAsState()
                var showSettings by remember { mutableStateOf(false) }

                CasioEmuTheme(
                    followSystemTheme = uiState.followSystemTheme,
                    darkMode = uiState.isDarkMode
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (uiState.showBrowser) {
                            ModelBrowserScreen(
                                models = uiState.models,
                                onLaunchModel = { NativeBridge.nativeLaunchModel(it) },
                                onDeleteModel = { NativeBridge.nativeDeleteModel(it) },
                                onReloadModels = { NativeBridge.nativeReloadModels() },
                                onImportModel = { launchImportPicker() },
                                onOpenSettings = { showSettings = true }
                            )
                        }

                        if (uiState.showToolPill) {
                            FloatingToolPill(
                                isPaused = uiState.isPaused,
                                speedMode = uiState.speedMode,
                                onBack = { NativeBridge.nativeReturnToMenu() },
                                onTogglePause = { NativeBridge.nativeTogglePause() },
                                onCycleSpeed = { NativeBridge.nativeCycleSpeedMode() },
                                onReset = { NativeBridge.nativeResetEmulator() },
                                onScreenshot = { NativeBridge.nativeTakeScreenshot() },
                                onOpenTools = { showSettings = true }
                            )
                        }

                        if (uiState.showKeyboardToolbar) {
                            KeyboardToolbar(
                                modifier = Modifier.align(Alignment.BottomCenter),
                                onAction = { NativeBridge.nativeSendKeyboardToolbarAction(it) },
                                onPasteClick = {
                                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
                                    if (!text.isNullOrEmpty()) {
                                        NativeBridge.nativeSetClipboardText(text)
                                        NativeBridge.nativeSendKeyboardToolbarAction(2)
                                    }
                                }
                            )
                        }

                        if (showSettings) {
                            SettingsSheet(
                                state = uiState,
                                onDismiss = { showSettings = false },
                                onUpdate = { updated ->
                                    NativeBridge.updateState { updated }
                                    NativeBridge.nativeApplySettings(
                                        followSystemTheme = updated.followSystemTheme,
                                        isDarkMode = updated.isDarkMode,
                                        hapticsEnabled = updated.hapticsEnabled,
                                        lowPowerMode = updated.lowPowerMode,
                                        limitEmuSpeed = updated.limitEmuSpeed,
                                        disableAudioStream = updated.disableAudioStream,
                                        uiScale = updated.uiScale
                                    )
                                },
                                onToggleTool = { index -> NativeBridge.nativeToggleTool(index) },
                                onCloseAllTools = { NativeBridge.nativeCloseAllTools() }
                            )
                        }

                        val prompt = uiState.passwordPrompt
                        if (prompt != null) {
                            var passwordInput by remember(prompt) { mutableStateOf("") }
                            AlertDialog(
                                onDismissRequest = {
                                    NativeBridge.updateState { it.copy(passwordPrompt = null) }
                                    NativeBridge.nativeSubmitPassword("", true)
                                },
                                title = { Text(prompt.title) },
                                text = {
                                    Column {
                                        if (prompt.message.isNotEmpty()) {
                                            Text(
                                                text = prompt.message,
                                                modifier = Modifier.padding(bottom = 12.dp)
                                            )
                                        }
                                        OutlinedTextField(
                                            value = passwordInput,
                                            onValueChange = { passwordInput = it },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            label = { Text("Password") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        val value = passwordInput
                                        NativeBridge.updateState { it.copy(passwordPrompt = null) }
                                        NativeBridge.nativeSubmitPassword(value, false)
                                    }) {
                                        Text("OK")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        NativeBridge.updateState { it.copy(passwordPrompt = null) }
                                        NativeBridge.nativeSubmitPassword("", true)
                                    }) {
                                        Text("Cancel")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        root.addView(
            composeOverlay,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            NativeBridge.nativeSetSafeAreaInsets(
                bars.top / density,
                bars.bottom / density,
                bars.left / density,
                bars.right / density
            )
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            NativeBridge.onSetKeyboardToolbarVisible(imeVisible && !NativeBridge.state.value.showBrowser)
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    override fun onResume() {
        super.onResume()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onPause() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        super.onPause()
    }

    override fun onStop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        savedStateController.performSave(outState)
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        appViewModelStore.clear()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun launchImportPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, REQ_IMPORT_DOCUMENT)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_IMPORT_DOCUMENT && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val imported = copyUriToImports(uri)
            if (imported != null) {
                NativeBridge.nativeQueueImportFile(imported.absolutePath)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        pushSystemTheme()
    }

    private fun pushSystemTheme() {
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        NativeBridge.nativeSetSystemDarkMode(isDark)
    }

    private fun syncAssetsIfNeeded() {
        val localesDir = File(filesDir, "locales").apply { mkdirs() }
        assets.list("locales")?.forEach { name ->
            if (name.endsWith(".lc")) {
                assets.open("locales/$name").use { input ->
                    File(localesDir, name).outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        val romsDb = File(filesDir, "roms.db")
        if (!romsDb.exists()) {
            runCatching {
                assets.open("roms.db").use { input ->
                    romsDb.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun copyUriToImports(uri: Uri): File? {
        val importsDir = File(filesDir, "imports").apply { mkdirs() }
        val rawName = resolveDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
            ?: "import.bin"
        val safeName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "import.bin" }
        val dest = File(importsDir, safeName)
        return runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest
        }.getOrNull()
    }

    private fun vibrate(milliseconds: Long) {
        val duration = milliseconds.coerceIn(1L, 120L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mgr = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            mgr.defaultVibrator.vibrate(
                VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun shareFile(path: String) {
        val file = File(path)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share"))
    }
}
