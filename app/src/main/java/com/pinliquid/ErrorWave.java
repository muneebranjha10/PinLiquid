package com.pinliquid;

import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Decorative, non-interactive failure particles. Does not inspect or alter PIN data. */
final class ErrorWave {
    private static final Map<View, Long> LAST = new WeakHashMap<>();
    private static final Map<View, ValueAnimator> ACTIVE = new WeakHashMap<>();

    static void install(ClassLoader loader, Map<View, Boolean> roots) {
        // The supplied Samsung SystemUI invokes displayFailedAnimation on wrong PIN.
        hook(loader, "com.android.keyguard.KeyguardSecMessageAreaController",
                "displayFailedAnimation", roots);
        // AOSP fallback; both callbacks are deduplicated.
        hook(loader, "com.android.keyguard.KeyguardPinBasedInputViewController",
                "startErrorAnimation", roots);
    }

    private static void hook(ClassLoader loader, String cls, String method, Map<View, Boolean> roots) {
        try {
            Class<?> type = XposedHelpers.findClass(cls, loader);
            XposedHelpers.findAndHookMethod(type, method, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.hasThrowable()) return;
                    try {
                        ArrayList<View> snapshot;
                        synchronized (roots) { snapshot = new ArrayList<>(roots.keySet()); }
                        for (View root : snapshot) {
                            if (root != null && root.isAttachedToWindow()) {
                                root.post(() -> {
                                    try { play(root); }
                                    catch (Throwable t) { XposedBridge.log("PinLiquid: error effect unavailable " + t); }
                                });
                            }
                        }
                    } catch (Throwable t) { XposedBridge.log("PinLiquid: error callback unavailable " + t); }
                }
            });
            XposedBridge.log("PinLiquid: visual failure hook " + cls + "." + method);
        } catch (Throwable t) { XposedBridge.log("PinLiquid: optional error hook unavailable " + cls); }
    }

    private static View findDots(View v) {
        if (!v.isShown()) return null;
        String name = v.getClass().getSimpleName();
        if (name.equals("SecPasswordTextView") || name.equals("PasswordTextView")
                || name.equals("PinShapeHintingView") || name.equals("PinShapeNonHintingView")) {
            return v.getWidth() > 0 && v.getHeight() > 0 ? v : null;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup)v;
            for (int i=0;i<g.getChildCount();i++) {
                View found = findDots(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void play(View root) {
        if (!root.isAttachedToWindow() || !root.isShown() || root.getAlpha() < 0.01f
                || !ValueAnimator.areAnimatorsEnabled()) return;
        View dots = findDots(root);
        if (dots == null) return;
        long now = SystemClock.uptimeMillis();
        Long previous = LAST.get(root);
        if (previous != null && now - previous < 250L) return;
        LAST.put(root, now);
        ValueAnimator old = ACTIVE.get(root);
        if (old != null) old.cancel();
        int[] origin = new int[2], dotOrigin = new int[2];
        root.getLocationInWindow(origin);
        dots.getLocationInWindow(dotOrigin);
        float dp = root.getResources().getDisplayMetrics().density;
        float x = dotOrigin[0]-origin[0]+dots.getWidth()/2f;
        float y = dotOrigin[1]-origin[1]+dots.getHeight()/2f;
        float spacing = Math.min(17f*dp, dots.getWidth()/7f);
        Wave wave = new Wave(x,y,spacing,dp);
        wave.setBounds(0,0,root.getWidth(),root.getHeight());
        root.getOverlay().add(wave);

        ValueAnimator motion = ValueAnimator.ofFloat(0f,730f);
        motion.setDuration(730L);
        motion.setInterpolator(new LinearInterpolator());
        motion.addUpdateListener(a -> {
            if (!root.isAttachedToWindow() || !root.isShown()) { a.cancel(); return; }
            wave.elapsed = (Float)a.getAnimatedValue();
            wave.invalidateSelf();
        });
        View.OnAttachStateChangeListener detach = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {}
            @Override public void onViewDetachedFromWindow(View v) { motion.cancel(); }
        };
        motion.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                root.getOverlay().remove(wave);
                root.removeOnAttachStateChangeListener(detach);
                if (ACTIVE.get(root) == motion) ACTIVE.remove(root);
            }
        });
        root.addOnAttachStateChangeListener(detach);
        ACTIVE.put(root,motion);
        motion.start();
    }

    private static final class Wave extends Drawable {
        final float cx,cy,gap,dp;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float elapsed;
        Wave(float x,float y,float gap,float dp) { this.cx=x; this.cy=y; this.gap=gap; this.dp=dp; }
        @Override public void draw(Canvas canvas) {
            // Six decorative particles reproduce the reference's visual rhythm.
            // They are not PIN placeholders and are independent of the entered length.
            for (int i=0;i<6;i++) {
                float t = (elapsed - i*60f)/430f;
                if (t < 0f || t >= 1f) continue;
                float x = cx + (i-2.5f)*gap;
                float y = cy + dp*(3f+23f*t*t);
                float fade = (1f-t)*(1f-t);
                float radius = dp*(2.9f-1.1f*t);
                paint.setColor(Color.argb((int)(75*fade),255,255,255));
                canvas.drawCircle(x,y,radius*1.65f,paint);
                paint.setColor(Color.argb((int)(245*fade),255,255,255));
                canvas.drawCircle(x,y,radius,paint);
            }
        }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter filter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
