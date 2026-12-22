# Graphics API and Iris

Video settings now has a Graphics API selector for SDL3 Minecraft. This is independent of the Android GL renderer. Follow game settings respects a recognized backend; OpenGL/Vulkan force the requested backend; OpenGL on first launch initializes a missing or invalid backend and respects later in-game changes. The new selector defaults to OpenGL for Iris compatibility. Follow mode leaves a missing game preference alone and uses OpenGL as the launcher-side initial route. If Vulkan is requested on a device without Vulkan support, OpenGL is used instead. Existing users of Vulkan (SDL3) should select Vulkan in the new Graphics API selector. Vulkan uses the existing MobileGlues SDL3 Vulkan route. Legacy GLFW versions keep their configured renderer, except that Iris with GL4ES uses MobileGlues for the current launch. No mods, worlds or shaderpacks are removed.

MobileGlues shader compatibility is device-, driver-, and shaderpack-dependent. The launcher cannot guarantee that an arbitrary shaderpack renders. Reference: https://github.com/MobileGL-Dev/MobileGlues-release/blob/main/CompatibleMods.md

Manual checks (ARM64 Android):
- Launch vanilla SDL3 using each of the four choices, verify options.txt and the Graphics API diagnostic in latestlog.txt.
- With first-launch mode, start a new profile, change backend in the game, then relaunch and verify it is preserved.
- On a device without Vulkan support, verify OpenGL fallback.
- Test Iris + matching Sodium versions with OpenGL and no shaderpack, then enable a compatible shaderpack.
- Launch an older non-SDL version to verify its configured renderer is preserved.
- Update-install over signed build 38; confirm game data and controls remain present.
