# Wallpaper and UI opacity repair

Restores Zalith 1's custom background selection and crop behavior while retaining the Z3 packaged wallpaper, Fill/Fit/Stretch and brightness options. A previous Glide request is cancelled before reset or selection. Imported valid images are applied to the selected tab automatically and filenames do not overwrite existing images. Main menu, control editor and in-game background selections are saved independently in the existing background.properties format, with atomic writes.

The panel opacity slider now spans 0–100% (default 35%), affects solid, gradient, state, ripple and wrapped panel backgrounds, and does not fade text or icons. New or recycled views receive the current opacity on layout. Existing preferences are not silently reset during app launch.

Manual checks:
- Import PNG/JPEG/WebP into Main menu, verify immediate update and preview; switch between images, reset rapidly, relaunch.
- Restart launcher with each of Fill/Fit/Stretch and a custom brightness; ensure they persist; test large landscape image and portrait rotation.
- Pick separate control-editor and game backgrounds; changing one should not reset others.
- Move UI opacity to 0%, 35%, 50%, 100%, then back to 35%; inspect header, cards, buttons, sidebar, settings and scrollable list items. Text/icons should remain readable; restart and verify the percentage.
- Test Microsoft login, game rendering and signed update from build 39.
