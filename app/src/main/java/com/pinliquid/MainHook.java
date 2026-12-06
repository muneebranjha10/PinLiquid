package com.pinliquid;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class MainHook implements IXposedHookLoadPackage {
    private static final String[] ROOTS = {
        "com.android.keyguard.KeyguardSecPINView",
        "com.android.keyguard.KeyguardSecPinView",
        "com.android.keyguard.KeyguardPINView"
    };
    private static final Map<View, Boolean> REGISTERED =
        Collections.synchronizedMap(new WeakHashMap<>());
    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!"com.android.systemui".equals(p.packageName)) return;
        ErrorWave.install(p.classLoader, REGISTERED);
        for (String name : ROOTS) {
            try {
                Class<?> c = XposedHelpers.findClassIfExists(name, p.classLoader);
                if (c == null) continue;
                XposedBridge.hookAllConstructors(c, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        if (!(param.thisObject instanceof ViewGroup)) return;
                        ViewGroup root = (ViewGroup)param.thisObject;
                        if (REGISTERED.put(root, Boolean.TRUE) != null) return;
                        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                            @Override public void onViewAttachedToWindow(View v) {
                                root.post(() -> start(root));
                            }
                            @Override public void onViewDetachedFromWindow(View v) {}
                        });
                        if (root.isAttachedToWindow()) root.post(() -> start(root));
                    }
                });
                XposedBridge.log("PinLiquid: registered " + name);
            } catch (Throwable t) { XposedBridge.log("PinLiquid: hook unavailable " + name + " " + t); }
        }
    }

    private static void start(ViewGroup root) {
        if (!root.isAttachedToWindow()) return;
        try {
            ArrayList<View> keys = new ArrayList<>();
            collect(root, keys);
            if (keys.size() != 10) {
                XposedBridge.log("PinLiquid: unexpected keypad structure; leaving native UI unchanged");
                return;
            }
            // Validate before mutating any views. No PIN events or password values are accessed.
            ArrayList<LiquidLens> lenses = new ArrayList<>();
            ArrayList<Drawable> originals = new ArrayList<>();
            for (View key : keys) {
                originals.add(key.getBackground());
                lenses.add(key.getBackground() instanceof LiquidLens
                    ? (LiquidLens) key.getBackground() : new LiquidLens(key));
            }
            int done = 0;
            try {
                for (int i = 0; i < keys.size(); i++) {
                    View key = keys.get(i);
                    int l=key.getPaddingLeft(), t=key.getPaddingTop(), r=key.getPaddingRight(), b=key.getPaddingBottom();
                    if (key.getBackground() != lenses.get(i)) {
                        key.setBackground(lenses.get(i));
                        key.setPadding(l,t,r,b);
                    }
                    done++;
                }
            } catch (Throwable fail) {
                for (int i=0;i<done;i++) keys.get(i).setBackground(originals.get(i));
                throw fail;
            }
            WallpaperSource.load(root.getContext(), bitmap -> {
                if (!root.isAttachedToWindow()) return;
                for (LiquidLens lens : lenses) lens.setWallpaper(bitmap);
            });
            final ViewTreeObserver.OnPreDrawListener observer = new ViewTreeObserver.OnPreDrawListener() {
                boolean shown;
                @Override public boolean onPreDraw() {
                    boolean visible = root.isShown() && root.getAlpha() > 0.01f;
                    if (visible && !shown) {
                        for (int i=0;i<lenses.size();i++) lenses.get(i).reveal((i/3)*22L);
                    }
                    shown = visible;
                    return true;
                }
            };
            root.getViewTreeObserver().addOnPreDrawListener(observer);
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) {}
                @Override public void onViewDetachedFromWindow(View v) {
                    if (v.getViewTreeObserver().isAlive()) v.getViewTreeObserver().removeOnPreDrawListener(observer);
                    for (LiquidLens lens : lenses) lens.stop();
                    v.removeOnAttachStateChangeListener(this);
                }
            });
            XposedBridge.log("PinLiquid: installed native key backgrounds");
        } catch (Throwable t) { XposedBridge.log("PinLiquid: native fallback " + t); }
    }
    private static void collect(View v, ArrayList<View> keys) {
        String n = v.getClass().getSimpleName();
        if (n.equals("NumPadKey") || n.equals("SecNumPadKey") || n.equals("SecNumPadKeyTablet")) {
            keys.add(v); return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup)v;
            for (int i=0;i<g.getChildCount();i++) collect(g.getChildAt(i),keys);
        }
    }
}
