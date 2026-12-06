package com.pinliquid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.os.Build;
import java.lang.reflect.Method;
import de.robv.android.xposed.XposedBridge;

/**
 * A native, same-render-target backdrop lens. No display capture, bitmap readback,
 * or security flag changes. On Android versions without the backdrop API it
 * reports unavailable and the wallpaper-only lens remains active.
 */
final class LiveBackdrop {
    private static final Method SET_BACKDROP = findBackdrop();
    private static boolean loggedUnavailable;
    private static Method findBackdrop() {
        try {
            return RenderNode.class.getMethod("setBackdropRenderEffect", RenderEffect.class);
        } catch (Throwable absent) { return null; }
    }
    static boolean supported() { return SET_BACKDROP != null; }
    private static final String SHADER = """
        uniform shader behind;
        uniform float2 center;
        uniform float radius;
        uniform float px;
        uniform float press;
        uniform float reveal;
        float circleMap(float x) {
            x=clamp(x,0.0,1.0);
            return 1.0-pow(max(0.0,1.0-pow(x,1.73)),1.0/1.73);
        }
        half4 main(float2 xy) {
            half4 original=behind.eval(xy);
            float2 q=xy-center;
            float d=length(q);
            float t=radius-d;
            if(t<-0.5) return original;
            float2 n=q/max(d,0.001);
            float rh=max(1.0,radius*0.32);
            float2 p=xy+n*circleMap(1.0-max(t,0.0)/rh)*(-radius*0.966);
            // Live multi-tap softening, only within the circular lens.
            float s=max(px*1.9,radius*0.022);
            half4 b=behind.eval(p)*half(0.40);
            b+=(behind.eval(p+float2(s,0.0))+behind.eval(p-float2(s,0.0))+
                 behind.eval(p+float2(0.0,s))+behind.eval(p-float2(0.0,s)))*half(0.15);
            if(b.a<0.05) return original;
            float lit=pow(abs(n.y),4.6);
            float g=0.39*lit*exp(-max(t,0.0)/max(3.57*px,0.001));
            float w=mix(0.52,1.0,lit)*clamp(1.0-abs(t-0.88*px)/max(1.0,2.12*px),0.0,1.0);
            half3 rgb=clamp(b.rgb*half(0.91)+half3(0.025)*b.a,half3(0.0),half3(b.a));
            rgb=mix(rgb,half3(b.a),half(0.11+0.36*press));
            rgb=b.a-(b.a-rgb)*half(1.0-g);
            rgb=mix(rgb,min(half3(b.a),rgb*half(1.03)+half3(0.19)*b.a),half(w));
            return mix(original,half4(rgb,b.a),half(clamp(t+0.5,0.0,1.0)*reveal));
        }
        """;
    private final RenderNode node;
    private final RuntimeShader shader;
    private final RenderEffect effect;
    private boolean failed;
    private int width,height;
    private static boolean loggedSuccess;

    static LiveBackdrop create() {
        if (!supported()) {
            if(!loggedUnavailable) {
                loggedUnavailable=true;
                XposedBridge.log("PinLiquid: native backdrop API absent on SDK "+Build.VERSION.SDK_INT+"; wallpaper-only refraction fallback");
            }
            return null;
        }
        try { return new LiveBackdrop(); }
        catch(Throwable t) {
            if(!loggedUnavailable) {loggedUnavailable=true;XposedBridge.log("PinLiquid: backdrop initialization unavailable "+t);}
            return null;
        }
    }
    private LiveBackdrop() throws Exception {
        node=new RenderNode("PinLiquidBackdrop");
        shader=new RuntimeShader(SHADER);
        effect=RenderEffect.createRuntimeShaderEffect(shader,"behind");
        node.setClipToBounds(true);
        SET_BACKDROP.invoke(node,effect);
    }
    boolean draw(Canvas canvas,int w,int h,float x,float y,float r,float px,float press,float reveal) {
        if(failed || !canvas.isHardwareAccelerated() || w<=0 || h<=0) return false;
        try {
            shader.setFloatUniform("center",x,y);
            shader.setFloatUniform("radius",r);
            shader.setFloatUniform("px",px);
            shader.setFloatUniform("press",press);
            shader.setFloatUniform("reveal",reveal);
            if(w!=width || h!=height) {
                width=w;height=h;
                node.setPosition(0,0,w,h);
                Canvas recording=node.beginRecording(w,h);
                try {
                    // Keep a non-empty display list. The backdrop itself is
                    // evaluated by HWUI, not copied from the screen.
                    Paint p=new Paint();
                    p.setColor(0x01000000);
                    recording.drawRect(0,0,1,1,p);
                } finally {node.endRecording();}
            }
            // Refresh the effect after uniforms change so the native instance
            // sees this frame's radius and press state.
            SET_BACKDROP.invoke(node,RenderEffect.createRuntimeShaderEffect(shader,"behind"));
            canvas.drawRenderNode(node);
            if(!loggedSuccess){loggedSuccess=true;XposedBridge.log("PinLiquid: same-target native backdrop effect submitted (not proof of cross-surface wallpaper sampling)");}
            return true;
        } catch(Throwable t) {
            failed=true;
            XposedBridge.log("PinLiquid: live backdrop disabled "+t);
            return false;
        }
    }
}
