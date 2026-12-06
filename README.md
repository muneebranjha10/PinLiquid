# PinLiquid

An experimental visual-only LSPosed module for Samsung's native PIN bouncer, based on the GlassLock v5 design and the supplied video. Android 13+ (AGSL). Uses the real Samsung keypad and password dots rather than replacing or intercepting the credential input.

## Effects
- Circular wallpaper-sampling liquid lenses, edge refraction and directional specular highlights.
- Expanding white press flash, spring-like release and staggered lens entrance.
- Static lock wallpaper softening; Samsung's native bouncer backdrop, error dots, emergency call, delete, OK and accessibility remain intact.
- The supplied Samsung SystemUI APK contains KeyguardSecPINView (uppercase PIN), SecNumPadKey and NumPadKey. All are accounted for.

## Installation
Download the debug APK from the Build action artifact. Install it, enable PinLiquid in LSPosed, scope it ONLY to System UI, then reboot. Keep a recovery method available. If anything behaves incorrectly, disable the module in LSPosed and reboot. The module does not change credential checks, read PIN content, inject inputs or hide stock controls.

English module metadata. System messages follow the device's system language. The full-screen blur and error motion remain Samsung's stock behavior. Live wallpaper and exact video parity are not verified; a static wallpaper or neutral fallback is used. No device test has been performed.
