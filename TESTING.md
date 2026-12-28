# GLASSIFY V1.3 acceptance tests (device execution pending)
1. Build workflow GLASSIFY Android APK. Install APK; label GLASSIFY, original icon (see docs/icon_preview.png), developer credit.
2. Use phone selection or Use this device. Confirm four independent screens, phone aspect ratio, manual model entry.
3. Import a screenshot. Validate auto-detection and manually correct false positives. Draw circle, capsule, diamond, star and freehand regions. Move, resize, rotate, hide, duplicate, delete. Check icon/widget/dock/custom labels. Confirm re-detection and replacement ask before discarding marks.
4. Import a clean wallpaper different from screenshot. Switch preview; confirm screenshot app icons are absent and selective effect only inside marks. Set blur-only, frosted, neon, clear and dark. Change a selected area's settings independently.
5. Edit second and third screens with distinct screenshots/backgrounds; rename, reorder, duplicate. Exit and relaunch, verify local state. Wait for "Saved locally" before force stopping.
6. Export current and batch all; inspect PNG dimensions and actual region shapes; verify partial errors reported if applicable.
7. Apply static Home, Lock, Both; check real launcher crop.
8. Apply multi-screen live mode; Android prompts confirmation. With four distinct colors/photos, swipe launcher pages and verify mapping. If unsupported, document first-screen fallback and launcher type; do not promise universal switching.
9. Test on Nubia A76 (4GB): responsiveness, repeated imports, large images, screen-off pause, airplane mode, Gallery permissions and low storage.
