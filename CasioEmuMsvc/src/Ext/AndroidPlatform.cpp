#if defined(__ANDROID__)

#include "MobilePlatform.h"
#include "Gui/ThemeManager.h"
#include "Ext/vibration.h"
#include <SDL.h>
#include <jni.h>
#include <atomic>
#include <filesystem>
#include <mutex>

namespace {
	std::mutex g_pendingOpenInMutex;
	std::string g_pendingOpenInFile;
	std::mutex g_quickActionMutex;
	std::string g_pendingQuickActionPath;
	std::mutex g_callbackMutex;
	casioemu::mobile::NativeToolMenuCallbacks g_toolCallbacks;
	casioemu::mobile::NativeModelBrowserCallbacks g_browserCallbacks;
	std::function<void(const std::string&)> g_pendingPasswordCallback;
	std::atomic<int> g_keyboardToolbarAction{0};
	std::atomic<float> g_safeTop{0.0f}, g_safeBottom{0.0f}, g_safeLeft{0.0f}, g_safeRight{0.0f};
	std::atomic<bool> g_systemDarkMode{false};
	std::atomic<float> g_splitRatio{0.38f};
	std::atomic<int> g_calcDockMode{0};

	void CallBridgeStaticVoid(const char* methodName, const char* sig, auto&&... args) {
		JNIEnv* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
		if (!env) return;
		jclass cls = env->FindClass("com/enderminecraft/nxu8emu/NativeBridge");
		if (!cls) {
			env->ExceptionClear();
			return;
		}
		jmethodID mid = env->GetStaticMethodID(cls, methodName, sig);
		if (mid) {
			env->CallStaticVoidMethod(cls, mid, args...);
			if (env->ExceptionCheck()) env->ExceptionClear();
		} else {
			env->ExceptionClear();
		}
		env->DeleteLocalRef(cls);
	}

	void PushSettingsToKotlin() {
		const auto& s = ThemeManager::Instance().Settings();
		CallBridgeStaticVoid(
			"onSyncSettings",
			"(ZZZZZZF)V",
			static_cast<jboolean>(s.followSystemTheme ? JNI_TRUE : JNI_FALSE),
			static_cast<jboolean>(s.isDarkMode ? JNI_TRUE : JNI_FALSE),
			static_cast<jboolean>(!s.disableVibration ? JNI_TRUE : JNI_FALSE),
			static_cast<jboolean>(s.lowPerformanceMode ? JNI_TRUE : JNI_FALSE),
			static_cast<jboolean>(s.limitEmuSpeed ? JNI_TRUE : JNI_FALSE),
			static_cast<jboolean>(s.disableAudioStream ? JNI_TRUE : JNI_FALSE),
			static_cast<jfloat>(s.scale)
		);
	}

	void PushModelListToKotlin() {
		std::function<std::vector<casioemu::mobile::NativeModelEntry>()> getter;
		{
			std::lock_guard<std::mutex> lock(g_callbackMutex);
			getter = g_browserCallbacks.getModels;
		}
		if (!getter) return;

		std::vector<casioemu::mobile::NativeModelEntry> models = getter();
		JNIEnv* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
		if (!env) return;

		jclass strCls = env->FindClass("java/lang/String");
		const jsize count = static_cast<jsize>(models.size());
		jobjectArray pathsArr = env->NewObjectArray(count, strCls, nullptr);
		jobjectArray namesArr = env->NewObjectArray(count, strCls, nullptr);
		jobjectArray typesArr = env->NewObjectArray(count, strCls, nullptr);
		jobjectArray versionsArr = env->NewObjectArray(count, strCls, nullptr);
		jbooleanArray recentsArr = env->NewBooleanArray(count);

		for (jsize i = 0; i < count; ++i) {
			const auto& m = models[static_cast<size_t>(i)];
			jstring jPath = env->NewStringUTF(m.path.c_str());
			jstring jName = env->NewStringUTF(m.name.c_str());
			jstring jType = env->NewStringUTF(m.type.c_str());
			jstring jVer = env->NewStringUTF(m.version.c_str());
			env->SetObjectArrayElement(pathsArr, i, jPath);
			env->SetObjectArrayElement(namesArr, i, jName);
			env->SetObjectArrayElement(typesArr, i, jType);
			env->SetObjectArrayElement(versionsArr, i, jVer);
			env->DeleteLocalRef(jPath);
			env->DeleteLocalRef(jName);
			env->DeleteLocalRef(jType);
			env->DeleteLocalRef(jVer);
			jboolean isRec = m.isRecent ? JNI_TRUE : JNI_FALSE;
			env->SetBooleanArrayRegion(recentsArr, i, 1, &isRec);
		}

		CallBridgeStaticVoid(
			"onUpdateModels",
			"([Ljava/lang/String;[Ljava/lang/String;[Ljava/lang/String;[Ljava/lang/String;[Z)V",
			pathsArr, namesArr, typesArr, versionsArr, recentsArr
		);

		env->DeleteLocalRef(pathsArr);
		env->DeleteLocalRef(namesArr);
		env->DeleteLocalRef(typesArr);
		env->DeleteLocalRef(versionsArr);
		env->DeleteLocalRef(recentsArr);
		env->DeleteLocalRef(strCls);
	}
}

namespace casioemu::mobile {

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
		(void)GetDocumentsPath();
	}

	void Vibrate(long milliseconds) {
		CallBridgeStaticVoid("onVibrate", "(J)V", static_cast<jlong>(milliseconds));
	}

	void GetSafeAreaInsets(float& top, float& bottom, float& left, float& right) {
		top = g_safeTop.load(std::memory_order_relaxed);
		bottom = g_safeBottom.load(std::memory_order_relaxed);
		left = g_safeLeft.load(std::memory_order_relaxed);
		right = g_safeRight.load(std::memory_order_relaxed);
	}

	void ShareFile(const std::string& path) {
		JNIEnv* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
		if (!env) return;
		jstring jpath = env->NewStringUTF(path.c_str());
		CallBridgeStaticVoid("onShareFile", "(Ljava/lang/String;)V", jpath);
		env->DeleteLocalRef(jpath);
	}

	bool IsSystemDarkMode() {
		return g_systemDarkMode.load(std::memory_order_relaxed);
	}

	void ApplyNativeThemeOverride() {
		PushSettingsToKotlin();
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
		{
			std::lock_guard<std::mutex> lock(g_callbackMutex);
			g_toolCallbacks = callbacks;
		}
		PushSettingsToKotlin();

		JNIEnv* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
		if (!env) return;

		jclass strCls = env->FindClass("java/lang/String");
		const jsize count = static_cast<jsize>(callbacks.toolNames.size());
		jobjectArray namesArr = env->NewObjectArray(count, strCls, nullptr);
		jbooleanArray openArr = env->NewBooleanArray(count);
		for (jsize i = 0; i < count; ++i) {
			jstring s = env->NewStringUTF(callbacks.toolNames[static_cast<size_t>(i)].c_str());
			env->SetObjectArrayElement(namesArr, i, s);
			env->DeleteLocalRef(s);
			jboolean isOpen = (callbacks.isToolOpen && callbacks.isToolOpen(i)) ? JNI_TRUE : JNI_FALSE;
			env->SetBooleanArrayRegion(openArr, i, 1, &isOpen);
		}
		const jboolean paused = (callbacks.isPaused && callbacks.isPaused()) ? JNI_TRUE : JNI_FALSE;
		const jint spd = callbacks.getSpeedMode ? static_cast<jint>(callbacks.getSpeedMode()) : 0;

		CallBridgeStaticVoid("onShowToolPill", "(ZI[Ljava/lang/String;[Z)V", paused, spd, namesArr, openArr);
		env->DeleteLocalRef(namesArr);
		env->DeleteLocalRef(openArr);
		env->DeleteLocalRef(strCls);
	}

	void HideNativeToolPill(bool withSlideTransition) {
		(void)withSlideTransition;
		{
			std::lock_guard<std::mutex> lock(g_callbackMutex);
			g_toolCallbacks = {};
		}
		CallBridgeStaticVoid("onHideToolPill", "()V");
	}

	bool IsIpad() { return false; }
	float GetIpadSplitRatio() { return g_splitRatio.load(std::memory_order_relaxed); }
	void SetIpadSplitRatio(float ratio) { g_splitRatio.store(ratio, std::memory_order_relaxed); }
	int GetIpadCalcDockMode() { return g_calcDockMode.load(std::memory_order_relaxed); }
	void SetIpadCalcDockMode(int mode) { g_calcDockMode.store(mode, std::memory_order_relaxed); }
	void UpdateIpadStudioSplitOverlay(bool) {}
	void RefreshIpadQuickPill() {}

	void InstallKeyboardAccessoryToolbar() {}

	int ConsumeKeyboardToolbarAction() {
		return g_keyboardToolbarAction.exchange(0, std::memory_order_acq_rel);
	}

	void ShowNativeModelBrowser(const NativeModelBrowserCallbacks& callbacks) {
		{
			std::lock_guard<std::mutex> lock(g_callbackMutex);
			g_browserCallbacks = callbacks;
		}
		PushSettingsToKotlin();
		PushModelListToKotlin();
		CallBridgeStaticVoid("onShowBrowser", "()V");
	}

	void RefreshNativeModelBrowser() {
		PushModelListToKotlin();
	}

	void RefreshNativeOnlineModels() {}

	void HideNativeModelBrowser(bool) {
		CallBridgeStaticVoid("onHideBrowser", "()V");
	}

	void PromptPassword(
		const std::string& title,
		const std::string& message,
		std::function<void(const std::string& password)> onSubmit) {
		{
			std::lock_guard<std::mutex> lock(g_callbackMutex);
			g_pendingPasswordCallback = std::move(onSubmit);
		}
		JNIEnv* env = static_cast<JNIEnv*>(SDL_AndroidGetJNIEnv());
		if (!env) return;
		jstring jTitle = env->NewStringUTF(title.c_str());
		jstring jMsg = env->NewStringUTF(message.c_str());
		CallBridgeStaticVoid(
			"onPromptPassword",
			"(Ljava/lang/String;Ljava/lang/String;)V",
			jTitle, jMsg
		);
		env->DeleteLocalRef(jTitle);
		env->DeleteLocalRef(jMsg);
	}
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeSetSafeAreaInsets(
	JNIEnv*, jclass, jfloat top, jfloat bottom, jfloat left, jfloat right) {
	g_safeTop.store(top, std::memory_order_relaxed);
	g_safeBottom.store(bottom, std::memory_order_relaxed);
	g_safeLeft.store(left, std::memory_order_relaxed);
	g_safeRight.store(right, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeSetSystemDarkMode(
	JNIEnv*, jclass, jboolean isDark) {
	g_systemDarkMode.store(isDark == JNI_TRUE, std::memory_order_relaxed);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeSendKeyboardToolbarAction(
	JNIEnv*, jclass, jint action) {
	g_keyboardToolbarAction.store(action, std::memory_order_release);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeSetClipboardText(
	JNIEnv* env, jclass, jstring text) {
	if (!text) return;
	const char* cstr = env->GetStringUTFChars(text, nullptr);
	if (cstr) {
		SDL_SetClipboardText(cstr);
		env->ReleaseStringUTFChars(text, cstr);
	}
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeQueueImportFile(
	JNIEnv* env, jclass, jstring path) {
	if (!path) return;
	const char* cstr = env->GetStringUTFChars(path, nullptr);
	if (cstr) {
		casioemu::mobile::SetPendingOpenInFile(cstr);
		env->ReleaseStringUTFChars(path, cstr);
	}
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeLaunchModel(
	JNIEnv* env, jclass, jstring path) {
	if (!path) return;
	const char* cstr = env->GetStringUTFChars(path, nullptr);
	if (!cstr) return;
	std::string p(cstr);
	env->ReleaseStringUTFChars(path, cstr);
	std::function<void(const std::string&)> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_browserCallbacks.launchModel;
	}
	if (fn) fn(p);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeReloadModels(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_browserCallbacks.reloadModels;
	}
	if (fn) fn();
	PushModelListToKotlin();
}

JNIEXPORT jboolean JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeDeleteModel(
	JNIEnv* env, jclass, jstring path) {
	if (!path) return JNI_FALSE;
	const char* cstr = env->GetStringUTFChars(path, nullptr);
	if (!cstr) return JNI_FALSE;
	std::string p(cstr);
	env->ReleaseStringUTFChars(path, cstr);
	std::function<bool(const std::string&)> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_browserCallbacks.deleteModel;
	}
	bool ok = fn ? fn(p) : false;
	if (ok) PushModelListToKotlin();
	return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeSubmitPassword(
	JNIEnv* env, jclass, jstring password, jboolean cancelled) {
	std::function<void(const std::string&)> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = std::move(g_pendingPasswordCallback);
		g_pendingPasswordCallback = nullptr;
	}
	if (!fn || cancelled == JNI_TRUE) return;
	std::string pw;
	if (password) {
		const char* cstr = env->GetStringUTFChars(password, nullptr);
		if (cstr) {
			pw = cstr;
			env->ReleaseStringUTFChars(password, cstr);
		}
	}
	fn(pw);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeReturnToMenu(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.returnToMenu;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeTogglePause(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.togglePause;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeCycleSpeedMode(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.cycleSpeedMode;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeResetEmulator(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.resetEmulator;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeTakeScreenshot(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.takeScreenshot;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeToggleTool(JNIEnv*, jclass, jint index) {
	std::function<void(int)> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.toggleTool;
	}
	if (fn) fn(index);
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeCloseAllTools(JNIEnv*, jclass) {
	std::function<void()> fn;
	{
		std::lock_guard<std::mutex> lock(g_callbackMutex);
		fn = g_toolCallbacks.closeAllTools;
	}
	if (fn) fn();
}

JNIEXPORT void JNICALL
Java_com_enderminecraft_nxu8emu_NativeBridge_nativeApplySettings(
	JNIEnv*, jclass,
	jboolean followSystemTheme,
	jboolean isDarkMode,
	jboolean hapticsEnabled,
	jboolean lowPowerMode,
	jboolean limitEmuSpeed,
	jboolean disableAudioStream,
	jfloat uiScale) {
	auto& tm = ThemeManager::Instance();
	auto& s = tm.Settings();
	s.followSystemTheme = (followSystemTheme == JNI_TRUE);
	s.isDarkMode = (isDarkMode == JNI_TRUE);
	setting_DisableVibration = (hapticsEnabled != JNI_TRUE);
	s.disableVibration = setting_DisableVibration;
	s.lowPerformanceMode = (lowPowerMode == JNI_TRUE);
	s.limitEmuSpeed = (limitEmuSpeed == JNI_TRUE);
	s.disableAudioStream = (disableAudioStream == JNI_TRUE);
	s.scale = uiScale;
	tm.SetFontScale(uiScale);
	tm.RequestFontRebuild();
	tm.SaveSettings();
}

} // extern "C"

#endif // __ANDROID__
