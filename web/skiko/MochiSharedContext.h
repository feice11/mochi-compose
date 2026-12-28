// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

#pragma once

#include <map>
#include <emscripten.h>
#include <ganesh/GrDirectContext.h>
#include <ganesh/gl/GrGLDirectContext.h>

// Numbers the WebGL context of each canvas. The emscripten handle cannot be used: resizing registers a new one.
EM_JS(int, mochiCurrentCanvasId, (), {
    const contexts = Module['mochiContexts'] || (Module['mochiContexts'] = []);
    let index = contexts.indexOf(GLctx);
    if (index < 0) index = contexts.push(GLctx) - 1;
    return index;
});

/**
 * One GPU context per canvas. Skia images only work in the context that made them, so offscreen canvases have to
 * share the context of the window. Resizing keeps the compiled GPU programs as well.
 */
class MochiSharedContext {
public:
    static sk_sp<GrDirectContext> Get() {
        static std::map<int, sk_sp<GrDirectContext>> contexts;
        sk_sp<GrDirectContext>& context = contexts[mochiCurrentCanvasId()];
        if (!context || context->abandoned()) {
            context = GrDirectContexts::MakeGL();
        } else {
            // The canvas may have been resized since the last frame
            context->resetContext();
        }
        return context;
    }
};
