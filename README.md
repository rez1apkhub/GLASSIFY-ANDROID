# GLASSIFY V1.3.0 — Cumulative three-stage upgrade
Developed by Md. Rezwanul Islam

**Base:** the user-uploaded `Glassify.zip` (original `WallpaperApp` Kotlin/Jetpack Compose project). Original application ID `com.example.wallpaperapp`, adaptive launcher icon resources, icon preview PNG, phone database and Kotlin/Compose build versions are retained. The launcher label is GLASSIFY. This is not the separate, incorrect Java 3D WALLPAPER MAKER project.

## What changed
### Stage 1 — V1.1 Glassify core
- Original phone model database, automatic device resolution and manual model entry.
- Screenshot import and original heuristic detection; explicit re-detection with replacement warning.
- Mark any number of areas (up to 120 per page) by diagonal drag, freehand closed outline or automatic detection. Individually select/move/resize, rotate, duplicate, hide/enable/delete; editable type at creation (icon/widget/dock/custom).
- Shapes: circle, true squircle, rounded rectangle, rectangle, oval, capsule, diamond, hexagon, triangle, star, heart and freehand. Circle preserves pixel aspect; freehand outline coordinates are local to its region.
- Frosted, clear, dark, neon and selective blur-only; per-region blur, opacity, tint, border, shadow, glow, corner radius, rotation; independent screen-level defaults and per-region override reset.
- Rendered preview using actual wallpaper and glass effects, not the screenshot; screenshot only serves as the placement guide. Generated-gradient fallback retained from original.
- Preview is rendered at reduced resolution to limit memory; export uses original requested resolution within memory caps.
### Stage 2 — V1.2 Multi-screen project
- Four screens initially, up to twelve; each stores its own screenshot, wallpaper, regions, default style and detection sensitivity.
- Rename, duplicate, reorder, delete; each page opens independently. Local auto-save to private JSON with atomic write and imported image copies. No account or network.
- On restart, project is restored. Screens share the selected phone resolution. Input photos are downsampled; screenshots are kept as private PNG. No external backup or sync. Deleted/replaced source image files may remain in private storage until cleanup/uninstall; not a secure erase feature.
### Stage 3 — V1.3 Export & application
- Individual PNG export and sequential batch PNG export in Pictures/Glassify; partial failures reported.
- Native static Home/Lock/Both wallpaper application.
- Native Android WallpaperService. Prepares one rendered image per screen and atomically publishes their list. The service switches to the closest prepared page based on launcher-reported horizontal wallpaper offset. It draws only on offset/visibility/surface changes, not a continuous animation loop.
- Multi-screen live preview opens Android's system confirmation UI. If the launcher does not report useful offsets, the service cannot know which page is selected and typically displays the first screen. Align project page count/order with launcher. Launcher/OEM may crop wallpapers or use a wider surface. No custom launcher is installed, no system icon shapes or actual widget backgrounds are modified. Re-prepare after edits. Compatibility and actual alignment need device testing.
- SDK34, Android 10+, Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24 and Compose compiler 1.5.14 (original toolchain). GitHub Actions uses runner SDK directly and installs only required packages; no deprecated 'tools' package.
- Bound image sizes and sequential export; still not performance-benchmarked on a 4GB phone. Output capped at 4320 max edge / 9 million pixels; live assets max edge 2560. Source photo downsampled to 2560 edge; screenshot to 1800. Actual preview/export is static glassmorphism, not true 3D, AI, or video.

## IMPORTANT: deploy once as a clean project
The earlier wrong Wallpaper Maker upload contains conflicting Groovy Gradle scripts and another workflow. **Do not simply merge this ZIP over that repository.** It may cause the wrong app to build again.
1. Back up/clone the existing GLASSIFY repo locally (GitHub Desktop or Git). Keep its .git folder to preserve history.
2. Remove the old project files from the working directory, leaving .git. Extract this ZIP's contents into the repository root, including .github. Verify there is only `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts` and `.github/workflows/build.yml`. The wrong Groovy scripts (`settings.gradle`, `build.gradle`, `app/build.gradle`), wrong `app/src/main/java/com/rezwan/wallpapermaker/` and wrong `.github/workflows/android-build.yml` must not remain. Do not delete repository history.
3. Commit the replacement + removals together and push once. The workflow is **GLASSIFY Android APK**.
4. Successful workflow artifact: **GLASSIFY-V1.3.0-APK**. Extract app-debug.apk, install and test. This uses the original package ID; if the previous original app was signed by a different debug key, Android may require uninstalling it first (uninstall clears app data, so back up any important data before deciding). The incorrect Java app with a different package ID can coexist and must not be confused with this app.

## Tests and evidence
- 15 JVM geometry assertions passed, including reverse drag, edge clamping, move, 4-page offset mapping and allocation limits.
- All 4 original icon XML resources and docs/icon_preview.png match the uploaded source byte for byte. Original phone database also matches.
- XML parse, application identity, service permission, workflow YAML and SDK shell syntax verified.
- The environment has no Android SDK, Gradle, Kotlin compiler or emulator, so Android Kotlin type checking, APK compilation and phone installation are **not yet validated**. GitHub Actions runs the geometry/identity tests and APK build. No claim of successful Android build until the run passes.
- Device checklist in TESTING.md.

## Next after your deployment
Check screenshot detection correction, mark shapes and save project first. Test two clearly different adjacent screen wallpapers with live wallpaper scrolling on the existing launcher. If the launcher never reports page offsets, the realistic next stage is a separately approved optional custom launcher; universal per-screen switching cannot be guaranteed by a standard wallpaper app.
