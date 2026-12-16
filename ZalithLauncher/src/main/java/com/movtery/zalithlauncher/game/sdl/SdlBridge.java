/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.game.sdl;

import android.app.Activity;
import android.view.Surface;
import android.view.ViewGroup;
import androidx.annotation.Keep;
import org.libsdl.app.SDL;
import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLControllerManager;
import org.libsdl.app.SDLSurface;
import org.lwjgl.glfw.CallbackBridge;

/** ZzZ adaptation of ZL2 SdlBridge for the original ControlLayout and game process. */
@Keep
public final class SdlBridge {
    private static volatile boolean enabled;
    private static boolean initializing;
    private static Object source;

    private SdlBridge() {}
    public static boolean getSdlEnabled() { return enabled; }
    public static boolean getSdlImeAutoShowEnabled() { return false; }
    public static native boolean isSdlRenderActive();
    public static native boolean setNativeTextInputActive(boolean active);
    public static native boolean isNativeTextInputActive();

    // Called on the Android UI thread before realStart or on Surface recreation.
    public static synchronized void prepare(Activity activity, Surface surface, ViewGroup parent, Object owner) {
        if (!surface.isValid()) return;
        source = owner;
        if (SDLActivity.getSDLSurface() == null || SDL.getContext() != activity) {
            if (!enabled) SDL.initialize();
            SDL.setContext(activity);
            SDLActivity.externalInitialize(new SDLSurface(activity), parent, surface);
        } else {
            SDLSurface.setNativeSurface(surface);
        }
        resize(CallbackBridge.windowWidth, CallbackBridge.windowHeight);
    }

    public static synchronized void destroy(Object owner) {
        if (owner != source) return;
        source = null;
        if (enabled) SDLActivity.getSDLSurface().surfaceDestroyed();
        else SDLSurface.clearNativeSurface();
    }

    public static void resize(int width, int height) {
        if (!enabled || width <= 0 || height <= 0 || SDLSurface.getNativeSurface() == null) return;
        SDLSurface view = SDLActivity.getSDLSurface();
        view.surfaceChanged();
        view.nativeResize(width, height);
    }

    // The LWJGL binding and the native SDL hook can both request initialization.
    public static synchronized boolean initialize() {
        if (enabled || initializing) return true;
        if (SDLActivity.getSDLSurface() == null) return false;
        initializing = true;
        try {
            System.loadLibrary("SDL3");
            System.loadLibrary("SDL2");
            SDL.setupJNI();
            SDLControllerManager.pollInputDevicesSafely("jni-setup");
            enabled = true;
            resize(CallbackBridge.windowWidth, CallbackBridge.windowHeight);
            return true;
        } catch (RuntimeException | LinkageError error) {
            enabled = false;
            android.util.Log.e("ZzZ", "SDL3 initialization failed", error);
            return false;
        } finally {
            initializing = false;
        }
    }
}
