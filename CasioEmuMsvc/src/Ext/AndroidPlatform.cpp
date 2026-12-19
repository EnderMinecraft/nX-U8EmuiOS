#if defined(__ANDROID__)

#include "MobilePlatform.h"
#include <SDL.h>
#include <atomic>
#include <filesystem>
#include <mutex>

namespace casioemu::mobile {
	namespace {
		std::mutex g_pendingOpenInMutex;
		std::string g_pendingOpenInFile;
		std::mutex g_quickActionMutex;
		std::string g_pendingQuickActionPath;
		std::atomic<int> g_keyboardToolbarAction{0};
		std::atomic<float> g_splitRatio{0.38f};
		std::atomic<int> g_calcDockMode{0};
	}

	std::string GetDocumentsPath() {
		const char* internal = SDL_AndroidGetInternalStoragePath();
		std::string base = internal ? std::string(internal) : std::string(".");
		std::error_code ec;
		for (const char* sub : {"models", "screenshots", "recordings", "imports", "exports", "locales"}) {
			std::filesystem::create_directories(std::filesystem::path(base) / sub, ec);
		}
		return base;
	}

	void SyncBundleResources() {
		// TODO(android): Copy locales/ and roms.db from AAssetManager into GetDocumentsPath(),
		// overwriting bundled .lc files so new localization keys take effect immediately.
		(void)GetDocumentsPath();
	}

	void Vibrate(long milliseconds) {
		// TODO(android): Forward to MainActivity Kotlin helper using HapticFeedback / VibratorManager.
		(void)milliseconds;
	}

	void GetSafeAreaInsets(float& top, float& bottom, float& left, float& right) {
		// TODO(android): Populate from Compose / WindowInsets.safeDrawing via JNI.
		top = bottom = left = right = 0.0f;
	}

	void ShareFile(const std::string& path) {
		// TODO(android): Launch Intent.ACTION_SEND via FileProvider in MainActivity.
		(void)path;
	}

	bool IsSystemDarkMode() {
		// TODO(android): Query Configuration.UI_MODE_NIGHT_MASK via JNI.
		return false;
	}

	void ApplyNativeThemeOverride() {
		// TODO(android): Notify Compose MaterialExpressiveTheme state via JNI.
	}

	void SetPendingOpenInFile(const std::string& path) {
		std::lock_guard<std::mutex> lock(g_pendingOpenInMutex);
		g_pendingOpenInFile = path;
	}

	std::string ConsumePendingOpenInFile() {
		std::lock_guard<std::mutex> lock(g_pendingOpenInMutex);
		std::string out = std::move(g_pendingOpenInFile);
		g_pendingOpenInFile.clear();
		return out;
	}

	void RegisterLastModelShortcut(const std::string& path, const std::string& name) {
		// TODO(android): Register dynamic shortcut via ShortcutManagerCompat.
		(void)path;
		(void)name;
	}

	std::string GetLastModelPath() {
		return "";
	}

	void InstallQuickActionHandler() {
	}

	std::string ConsumeQuickActionModelPath() {
		std::lock_guard<std::mutex> lock(g_quickActionMutex);
		std::string out = std::move(g_pendingQuickActionPath);
		g_pendingQuickActionPath.clear();
		return out;
	}

	std::string GetSystemUIFontPath() {
		return "/system/fonts/Roboto-Regular.ttf";
	}

	std::string GetSystemCJKFontPath(const std::string& preference, int* font_no) {
		(void)preference;
		if (font_no) *font_no = 0;
		return "/system/fonts/NotoSansCJK-Regular.ttc";
	}

	void ShowNativeToolPill(const NativeToolMenuCallbacks& callbacks) {
		// TODO(android): Show Compose HorizontalFloatingToolbar overlay via JNI.
		(void)callbacks;
	}

	void HideNativeToolPill(bool withSlideTransition) {
		(void)withSlideTransition;
	}

	bool IsIpad() {
		return false;
	}

	float GetIpadSplitRatio() {
		return g_splitRatio.load(std::memory_order_relaxed);
	}

	void SetIpadSplitRatio(float ratio) {
		g_splitRatio.store(ratio, std::memory_order_relaxed);
	}

	int GetIpadCalcDockMode() {
		return g_calcDockMode.load(std::memory_order_relaxed);
	}

	void SetIpadCalcDockMode(int mode) {
		g_calcDockMode.store(mode, std::memory_order_relaxed);
	}

	void UpdateIpadStudioSplitOverlay(bool studioActive) {
		(void)studioActive;
	}

	void RefreshIpadQuickPill() {
	}

	void InstallKeyboardAccessoryToolbar() {
		// Handled by Compose IME toolbar using Modifier.imePadding() on Android.
	}

	int ConsumeKeyboardToolbarAction() {
		return g_keyboardToolbarAction.exchange(0, std::memory_order_acq_rel);
	}

	void ShowNativeModelBrowser(const NativeModelBrowserCallbacks& callbacks) {
		// TODO(android): Show Compose Material 3 Expressive model browser screen via JNI.
		(void)callbacks;
	}

	void RefreshNativeModelBrowser() {
	}

	void RefreshNativeOnlineModels() {
	}

	void HideNativeModelBrowser(bool withSlideTransition) {
		(void)withSlideTransition;
	}

	void PromptPassword(const std::string& title, const std::string& message, std::function<void(const std::string& password)> onSubmit) {
		// TODO(android): Show Compose AlertDialog with PasswordVisualTransformation.
		(void)title;
		(void)message;
		(void)onSubmit;
	}
}

#endif // __ANDROID__
