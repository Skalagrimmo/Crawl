# Android baseline audit

This branch restores the Gradle wrapper and offline Android build, keeps the existing app ID, and adds regression tests. No gameplay art or balancing changes are intended.

## Device acceptance
- Fresh campaign: full city map, movement, reach a building transition, then exercise a smaller generated floor.
- Attack a nearby enemy, spend all action points, and verify one enemy round followed by one player round. Locked doors and solid walls should block attacks.
- Die and return to sector 1; move, fight and pause/resume.
- Save out of combat, load a slot, and verify location, doors, weather and map terrain. Only the active floor is persisted across an application restart (existing save format limitation).
- Background/resume the APK repeatedly; monitor rendering on low-end GLES 3 devices.

Build: `./gradlew assembleDebug testDebugUnitTest`. The CI artifact is `crawl-debug-apk`.
