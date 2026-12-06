# PinLiquid — Compose preview

Standalone Android 13+ application, Kotlin + Jetpack Compose + Android RuntimeShader (AGSL). Not an LSPosed module, lock-screen replacement or credential prompt. Does not request overlay or wallpaper permissions, read device credentials or capture the screen. The public demo sequence is 123456 (1234 for 4-digit mode). Other inputs trigger the measured error effect. Back closes the preview. Emergency Call is a demo dialog.

## Source
- ReferenceSpec.kt: all reference geometry and named animation/material constants.
- GlassRenderer.kt: Gaussian wallpaper preparation; shared sharp/soft source textures; per-shape runtime refraction, specular, shadow and tint. Adapts the supplied GlassUiPillDrawable.kt dome slope and inward displacement.
- PasscodeScreen.kt: full-screen composable, fixed 3×4 geometry, shared reveal opacity, fixed buttons with press-only brightness, spring-like dot entry and simultaneous error shake/reset.
- MainActivity.kt: sample app, generated wallpaper.
- ReferenceSpecTest.kt: JVM geometry, timing and demo state tests.

## Run
Use JDK 17, Gradle 8.11.1 and Android SDK 36. Run gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug. GitHub Actions publishes PinLiquid-Compose-debug. Install separately from the main LSPosed module. Swipe up from the simple placeholder. Use 111111 to trigger the error, 123456 to demonstrate success. Call LiquidPasscodeScreen(frame, length=4) for the 4-digit version.

## Reference decisions and approximations
105ms coordinated fade, 100ms dot-pop (140%, first 16ms peak), 125ms key press/release, 325ms simultaneous error shake/reset, 4 damped cycles with 10 reference-pixel nominal amplitude. No key or panel scale/translation. Width 360 design units, 89pt pitch, 66pt diameter, 35pt bold system sans serif, 6pt dots with 22pt spacing, positions given by the user. At 1080×2416, the exact 89pt pitch produces grid bounds about 42.3–83.7% vertically. On shorter screens, the pitch is reduced to fit. 30 reference pixels is treated as Gaussian sigma; the blur is generated once per app-owned wallpaper frame and crossfaded with the sharp image. 40% scrim, 25% white tint. The supplied shader dome math is preserved and adapted to the measured lighter tint/top rim; refraction/dispersion magnitudes, emergency pill dimensions, padlock drawing, wallpaper and system font substitute are approximations. No claim of Apple's proprietary shader or hardware-verified pixel parity. A RuntimeShader independently samples the shared current wallpaper texture every time it renders; publishing new WallpaperFrame objects updates all shapes. The standalone app does not capture separate OS surfaces or implement a continuous live-wallpaper producer. GPU shader runtime and animation timing require device testing. No actual passcode processing is implemented.
