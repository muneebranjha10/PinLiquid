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

## 1.3 reference sizing and motion
Reference frame measured at 1080px wide: approx 203px lens diameter and 66px numeral height. Target diameter 18.8% of screen width, limited by actual native keypad cell dimensions. Number-only static native labels, larger centered white sans-serif digits. 430ms staggered overshoot on bouncer appearance (including native startAppearAnimation callback where present). A single spring expands and brightens the lens during a held native pressed state, then bounces back on release; a short tap is visible for at least 100ms. Native spacing, input, verification, and accessibility remain under SystemUI control. Exact layout and shader runtime remain device-dependent.

## 1.4 whole-key opening wave
The supplied SystemUI declares KeyguardSecPinViewController.startAppearAnimation; use that callback as well as the view and visibility fallbacks, deduplicated per root. Reference samples at 50ms intervals inform the 430ms vertical row wave: upper rows overshoot first, lower rows follow. Whole native key views are visually transformed together with their static labels; layout and verification are not modified. Number ink height targets 32.5% of the resting lens diameter, directly drawn with the native static label rather than relying on the constrained Samsung TextView. The label stays present for accessibility; original colors and letter visibility are restored on detach. Held lens targets 18% growth, limited to the native cell. Exact device rendering and live backdrop support are not verified.
