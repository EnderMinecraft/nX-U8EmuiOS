package com.enderminecraft.nxu8emu

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ModelUiEntry(
    val path: String,
    val name: String,
    val type: String,
    val version: String,
    val isRecent: Boolean = false
)

data class ShellUiState(
    val showBrowser: Boolean = true,
    val showToolPill: Boolean = false,
    val showKeyboardToolbar: Boolean = false,
    val isPaused: Boolean = false,
    val speedMode: Int = 0,
    val models: List<ModelUiEntry> = emptyList(),
    val toolNames: List<String> = emptyList(),
    val toolOpenStates: List<Boolean> = emptyList(),
    val followSystemTheme: Boolean = true,
    val isDarkMode: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lowPowerMode: Boolean = false,
    val limitEmuSpeed: Boolean = false,
    val disableAudioStream: Boolean = true,
    val uiScale: Float = 1.0f
)

object NativeBridge {
    private val _state = MutableStateFlow(ShellUiState())
    val state = _state.asStateFlow()

    var onVibrateRequested: ((Long) -> Unit)? = null
    var onShareRequested: ((String) -> Unit)? = null
    var onImportRequested: (() -> Unit)? = null

    fun updateState(transform: (ShellUiState) -> ShellUiState) {
        _state.value = transform(_state.value)
    }

    // Called from C++ (AndroidPlatform.cpp)
    @JvmStatic
    fun onShowBrowser() {
        updateState { it.copy(showBrowser = true, showToolPill = false) }
    }

    @JvmStatic
    fun onHideBrowser() {
        updateState { it.copy(showBrowser = false) }
    }

    @JvmStatic
    fun onShowToolPill(isPaused: Boolean, speedMode: Int, toolNames: Array<String>, openStates: BooleanArray) {
        updateState {
            it.copy(
                showBrowser = false,
                showToolPill = true,
                isPaused = isPaused,
                speedMode = speedMode,
                toolNames = toolNames.toList(),
                toolOpenStates = openStates.toList()
            )
        }
    }

    @JvmStatic
    fun onHideToolPill() {
        updateState { it.copy(showToolPill = false, showKeyboardToolbar = false) }
    }

    @JvmStatic
    fun onVibrate(milliseconds: Long) {
        onVibrateRequested?.invoke(milliseconds)
    }

    @JvmStatic
    fun onShareFile(path: String) {
        onShareRequested?.invoke(path)
    }

    @JvmStatic
    fun onSetKeyboardToolbarVisible(visible: Boolean) {
        updateState { it.copy(showKeyboardToolbar = visible) }
    }

    // Native C++ entry points implemented in CasioEmuMsvc/src/Ext/AndroidPlatform.cpp
    external fun nativeSetSafeAreaInsets(top: Float, bottom: Float, left: Float, right: Float)
    external fun nativeSetSystemDarkMode(isDark: Boolean)
    external fun nativeSendKeyboardToolbarAction(action: Int)
    external fun nativeSetClipboardText(text: String)
    external fun nativeQueueImportFile(path: String)
    external fun nativeLaunchModel(path: String)
    external fun nativeReturnToMenu()
    external fun nativeTogglePause()
    external fun nativeCycleSpeedMode()
    external fun nativeResetEmulator()
    external fun nativeTakeScreenshot()
    external fun nativeToggleTool(index: Int)
    external fun nativeCloseAllTools()
    external fun nativeApplySettings(
        followSystemTheme: Boolean,
        isDarkMode: Boolean,
        hapticsEnabled: Boolean,
        lowPowerMode: Boolean,
        limitEmuSpeed: Boolean,
        disableAudioStream: Boolean,
        uiScale: Float
    )
}
