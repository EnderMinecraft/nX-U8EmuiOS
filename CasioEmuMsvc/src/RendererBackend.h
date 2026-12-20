#pragma once

#include <SDL.h>
#if defined(__APPLE__)
#include <TargetConditionals.h>
#endif

namespace casioemu {
	inline const char* PreferredAcceleratedRendererDriver() {
#if defined(__APPLE__) && TARGET_OS_IPHONE
		return "metal";
#elif defined(__ANDROID__) || defined(__EMSCRIPTEN__)
		return "opengles2";
#else
		return "opengl";
#endif
	}

	inline void SetPreferredRendererDriverHint(bool respect_existing_hint = true) {
		if (respect_existing_hint && SDL_GetHint(SDL_HINT_RENDER_DRIVER)) {
			return;
		}
		SDL_SetHint(SDL_HINT_RENDER_DRIVER, PreferredAcceleratedRendererDriver());
	}
}
