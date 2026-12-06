# PinLiquid 2.0 — Premium Samsung PIN rendering

Experimental visual-only LSPosed APK for the supplied SM-S911B SystemUI. Android 13+, scope ONLY com.android.systemui. The Compose preview is separate and unused. Real Samsung input handlers, verification, attempt accounting, lockout, delete/enter and emergency behavior are untouched.

## Implementation
- MainHook validates the exact Samsung class/method/field and compiled resource IDs before starting a session. Required hooks are inert until an exact PIN hierarchy is attached. Drawables, foregrounds, colors and animations are restored on failure/detach.
- PremiumGlass adapts the supplied GlassUiPillDrawable.kt round-box SDF, domeSlope/domeNorm, inward displacement and optical tint/specular. Fixed key geometry; 125ms press/release glow; no key scale. Rounded emergency pill on matching native view IDs.
- WallpaperSource prepares a Gaussian-blurred authorized wallpaper sample and 40% scrim. No display capture or changes to security flags. If no wallpaper bitmap is available, attempts optional same-target native RenderNode backdrop if exposed; otherwise transparent fallback. Not a claim of live cross-surface wallpaper refraction.
- PremiumDots draws six fixed decorative slots from native CharState visual factors only (never reads whichChar, mText, or authentication state); 100ms 140% dot pop, 325ms simultaneous damped shake and reset, four cycles, 10 reference-pixel nominal amplitude. Larger/unsupported indicators fall back to native rendering. Native CharState animations and lifecycle remain running.
- Native wrong-input purely visual animations are replaced only when the custom indicator is active and valid. Native reset/verification are not hooked. Exact instruction/error resource matches only; other messages stay native.
- Native controller opening retimed to 105ms where its known spring/alpha methods are available, with original callbacks preserved. Native animation may remain on unsupported firmware.
- Reference sizing constants (66pt circle, 35pt numeral, 89pt pitch etc.) are centralized. Samsung native hitboxes, row pitch, message positions, emergency position and layout hierarchy remain authoritative; no forced full-screen repositioning or wholesale replacement. Exact coordinates require runtime measurement; stock fallback when the view doesn't fit.
- Six decorative slots are configurable at build time (DOT_SLOTS); never used for authentication or determining device PIN length. This UI is not an authentication mechanism.

## Installation and recovery
Install the debug APK as a regular APK, enable in LSPosed Manager, select only System UI, reboot. Disable older conflicting modules. Keep authorized root ADB and verified recovery available first. In a crash loop, use KernelSU safe mode or disable the actual LSPosed framework module via authorized root ADB (ksud module list, then ksud module disable ACTUAL_MODULE_ID) and reboot. No guarantee against native GPU crash or bootloop. Device testing and optical/geometry matching remain unverified.
