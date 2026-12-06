# PinLiquid

An experimental visual-only LSPosed module for Samsung's native PIN bouncer, based on the GlassLock v5 design and the supplied video. Android 13+ (AGSL). Uses the real Samsung keypad and password dots rather than replacing or intercepting the credential input.

## Effects
- Circular wallpaper-sampling liquid lenses, edge refraction and directional specular highlights.
- Expanding white press flash, spring-like release and staggered lens entrance.
- Static lock wallpaper softening; Samsung's native bouncer backdrop, native PIN dots, emergency call, delete, OK and accessibility remain intact.
- The supplied Samsung SystemUI APK contains KeyguardSecPINView (uppercase PIN), SecNumPadKey and NumPadKey. All are accounted for.

- Incorrect-PIN falling-dot visual overlay: six decorative particles, staggered from left to right over 730 ms, triggered by the native Samsung failure animation. The native credential-dot view and its reset remain untouched.

## Installation
Download the debug APK from the Build action artifact. Install it, enable PinLiquid in LSPosed, scope it ONLY to System UI, then reboot. Keep a recovery method available. If anything behaves incorrectly, disable the module in LSPosed and reboot. The module does not change credential checks, read PIN content, inject inputs or hide stock controls.

English module metadata. System messages follow the device's system language. The full-screen blur and native error reset remain Samsung's stock behavior; a custom visual cascade is layered over the dot region. Six particles are a fixed decorative reference-video effect, not a measurement of the PIN length. Live wallpaper and exact video parity are not verified; a static wallpaper or neutral fallback is used. No device test has been performed.

## 1.1 renderer repair
Circular specialization of GlassLock v5's original OneGlass lens parameters: refraction height 0.16 diameter, amount -0.483 diameter, lens exponent 1.73, 400px wallpaper sample and saturation 1.37. One time-adjusted spring uses the original 0.20 force / 0.74 damping; the stock key foreground recoil and state animator are removed where applicable. Samsung style refreshes reapply the lens. No changes to PIN entry or verification. This is wallpaper refraction, not live composited screen refraction. If the wallpaper or AGSL cannot be used, LSPosed logs identify the fallback; there is no claim of on-device verification.

## 1.2 backdrop and dot styling
- Optional native same-render-target backdrop shader on firmware exposing RenderNode.setBackdropRenderEffect (Android API 37.2 public API). No screenshots, screen readback, or security changes. Separate wallpaper surfaces may not be part of that backdrop; no universal live wallpaper claim.
- Stronger wallpaper-only dark blur fallback, installed behind the PIN screen only if its root fills the display and has a flat/empty background. Otherwise retains Samsung's background.
- Smaller visual dot styling for native PinShapeHintingView/PinShapeNonHintingView images; native placeholder/filled states and animations remain intact. Other Samsung dot implementations retain their existing rendering. Previous decorative wrong-PIN cascade is retained.
- Same single key spring. Check LSPosed logs for native backdrop availability, wallpaper fallback and full-screen blur installation. On-device validation is required.
