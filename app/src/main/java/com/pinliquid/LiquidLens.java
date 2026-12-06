package com.pinliquid;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.view.View;
import android.os.SystemClock;
import android.view.animation.DecelerateInterpolator;
import de.robv.android.xposed.XposedBridge;

final class LiquidLens extends Drawable {
    // Circular specialization of the original GlassLock v5 / OneGlass LENS.
    // Refraction height=.16*diameter; amount=-.483*diameter; exponent=1.73.
    private static final String AGSL = """
        uniform shader content;
        uniform float2 center;
        uniform float radius;
        uniform float2 screenOrigin;
        uniform float2 wallpaperOrigin;
        uniform float wallpaperScale;
        uniform float px;
        uniform float press;
        uniform float reveal;
        uniform float hasWallpaper;
        float circleMap(float x) {
            return 1.0-pow(max(1.0-pow(clamp(x,0.0,1.0),1.73),0.0),1.0/1.73);
        }
        half4 main(float2 xy) {
            float2 q=xy-center;
            float d=length(q);
            float sd=d-radius;
            float2 n=q/max(d,0.001);
            float t=max(-sd,0.0);
            float lit=pow(abs(n.y),4.6);
            float side=pow(abs(n.x),4.0);
            float dl=0.6*side*clamp(1.0-abs(sd-1.09*px)/max(1.0,1.5*px),0.0,1.0);
            if(sd>0.5) return half4(0.0,0.0,0.0,half(dl*reveal*hasWallpaper));
            float rh=max(1.0,radius*0.32);
            float2 p=xy;
            if(t<rh) p+=n*circleMap(1.0-t/rh)*(-radius*0.966);
            half3 c=content.eval((p+screenOrigin-wallpaperOrigin)/max(wallpaperScale,0.001)).rgb;
            c=half3(clamp(float3(c)*0.97+0.02,0.0,1.0));
            c=mix(c,half3(1.0),half(0.12+0.67*press));
            float g=0.39*lit*exp(-t/max(3.57*px,0.001));
            c=half3(1.0)-(half3(1.0)-c)*half(1.0-g);
            float w=mix(0.52,1.0,lit)*clamp(1.0-abs(t-0.88*px)/max(1.0,2.12*px),0.0,1.0);
            half3 bright=half3(clamp(float3(c)*1.03+0.19,0.0,1.0));
            c=mix(c,bright,half(w));
            c*=half(1.0-dl);
            float inside=clamp(0.5-sd,0.0,1.0);
            float a=inside*reveal;
            if(hasWallpaper<0.5) {
                float clearAlpha=clamp(0.07+0.48*press+0.32*g+0.52*w,0.0,1.0);
                return half4(half3(a*clearAlpha),half(a*clearAlpha));
            }
            return mix(half4(0.0,0.0,0.0,half(dl*reveal)),
                       half4(c*half(reveal),half(reveal)),half(inside));
        }
        """;
    private final View host;
    final KeyVisuals visuals;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint fallback=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] location=new int[2];
    private RuntimeShader shader;
    private final LiveBackdrop live;
    private Bitmap wallpaper;
    private float position,velocity,target,entrance=1f,entranceScale=1f;
    private long pressedAt;
    private final Runnable release=()->{target=0f;startSpring();};
    private long last;
    private boolean down,running;
    private int alpha=255;
    private ValueAnimator opening;
    private static boolean reportedFailure;
    private final Runnable frame=new Runnable(){
        @Override public void run(){
            if(!running)return;
            long now=SystemClock.uptimeMillis();
            float frames=Math.min(3f,Math.max(0.25f,(now-last)/16.6667f));
            last=now;
            int steps=Math.max(1,(int)Math.ceil(frames));
            float dt=frames/steps;
            for(int i=0;i<steps;i++){
                velocity=(velocity+(target-position)*0.20f*dt)*(float)Math.pow(0.74f,dt);
                position+=velocity*dt;
            }
            if(Math.abs(velocity)<0.002f && Math.abs(target-position)<0.002f){
                position=target;velocity=0;running=false;
            }
            invalidateSelf();
            if(running)host.postOnAnimation(this);
        }
    };

    LiquidLens(View host){
        this.host=host;
        visuals=new KeyVisuals(host);
        live=LiveBackdrop.create();
        try{
            shader=new RuntimeShader(AGSL);
            Bitmap neutral=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
            neutral.eraseColor(0xff30343b);
            shader.setInputShader("content",new BitmapShader(neutral,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
            paint.setShader(shader);
        }catch(Throwable t){disableShader(t);}
    }
    private void disableShader(Throwable t){
        shader=null;paint.setShader(null);
        if(!reportedFailure){reportedFailure=true;XposedBridge.log("PinLiquid: AGSL unavailable: "+t);}
    }
    void setWallpaper(Bitmap b){
        wallpaper=b;
        if(shader!=null && b!=null){
            try{shader.setInputShader("content",new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));}
            catch(Throwable t){disableShader(t);}
        }
        invalidateSelf();
    }
    void reveal(long delay){
        if(opening!=null)opening.cancel();
        visuals.style();
        if(!ValueAnimator.areAnimatorsEnabled()){
            entrance=1;entranceScale=1;visuals.reset();invalidateSelf();return;
        }
        entrance=0;entranceScale=0.74f;
        visuals.entrance(0f,entranceScale);
        opening=ValueAnimator.ofFloat(0f,1f);
        opening.setStartDelay(delay);opening.setDuration(430L);
        opening.setInterpolator(new android.view.animation.LinearInterpolator());
        opening.addUpdateListener(a->{
            float t=(Float)a.getAnimatedValue();
            entrance=Math.min(1f,t*5f);
            entranceScale= t>=1f?1f:(float)(1.0-0.26*Math.exp(-5.0*t)*Math.cos(12.0*t));
            visuals.entrance(entrance,entranceScale);
            invalidateSelf();
        });
        opening.start();invalidateSelf();
    }
    void stop(){
        running=false;host.removeCallbacks(frame);host.removeCallbacks(release);
        if(opening!=null)opening.cancel();
        position=0;velocity=0;target=0;down=false;entrance=1;entranceScale=1;visuals.reset();invalidateSelf();
    }
    private void startSpring(){
        if(!ValueAnimator.areAnimatorsEnabled()){position=target;velocity=0;invalidateSelf();return;}
        if(!running){running=true;last=SystemClock.uptimeMillis();host.postOnAnimation(frame);}
    }
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state){
        boolean pressed=false,enabled=false;
        for(int s:state){if(s==android.R.attr.state_pressed)pressed=true;if(s==android.R.attr.state_enabled)enabled=true;}
        pressed &= enabled;
        if(pressed==down)return false;
        down=pressed;
        host.removeCallbacks(release);
        if(down){
            pressedAt=SystemClock.uptimeMillis();target=1f;
            if(position<0.12f)velocity=Math.max(velocity,0.24f);
            startSpring();
        }else{
            // Keep a short tap visible, but a real hold remains expanded
            // until native state_pressed is released. No touch interception.
            long delay=ValueAnimator.areAnimatorsEnabled()?Math.max(0L,100L-(SystemClock.uptimeMillis()-pressedAt)):0L;
            if(delay>0)host.postDelayed(release,delay);
            else{target=0f;startSpring();}
        }
        invalidateSelf();return true;
    }
    @Override public void draw(Canvas canvas){
        Rect bounds=getBounds();if(bounds.isEmpty())return;
        float p=Math.max(0f,Math.min(1f,position));
        float x=bounds.exactCenterX(),y=bounds.exactCenterY();
        float radius=KeyVisuals.baseRadius(host,bounds.width(),bounds.height())
            *(1f+0.14f*position)*entranceScale;
        radius=Math.min(radius,Math.min(bounds.width(),bounds.height())*0.49f);
        if(radius<=0)return;
        float px=Math.max(1f,host.getResources().getDisplayMetrics().density);
        // Native compositing path: warp the backdrop in place without capturing
        // any screen or credential content. Keep the face visible on a target
        // with transparent/external wallpaper layers.
        if(live!=null && live.draw(canvas,bounds.width(),bounds.height(),x,y,radius,px,p,entrance)){
            fallback.setStyle(Paint.Style.FILL);
            fallback.setShader(null);
            fallback.setColor(Color.argb((int)((15+125*p)*entrance*alpha/255f),255,255,255));
            canvas.drawCircle(x,y,radius,fallback);
            fallback.setStyle(Paint.Style.STROKE);
            fallback.setStrokeWidth(Math.max(1f,px*0.65f));
            fallback.setColor(Color.argb((int)(95*entrance*alpha/255f),255,255,255));
            canvas.drawCircle(x,y,radius-1,fallback);
            return;
        }
        if(shader!=null && canvas.isHardwareAccelerated()){
            try{
                host.getLocationOnScreen(location);
                DisplayMetrics m=new DisplayMetrics();
                if(host.getDisplay()!=null)host.getDisplay().getRealMetrics(m);
                else m.setTo(host.getResources().getDisplayMetrics());
                float scale=wallpaper==null?1f:Math.max(m.widthPixels/(float)wallpaper.getWidth(),m.heightPixels/(float)wallpaper.getHeight());
                float ox=wallpaper==null?0:(m.widthPixels-wallpaper.getWidth()*scale)/2f;
                float oy=wallpaper==null?0:(m.heightPixels-wallpaper.getHeight()*scale)/2f;
                px=Math.max(1f,Math.min(m.widthPixels,m.heightPixels)/393f);
                shader.setFloatUniform("center",x,y);
                shader.setFloatUniform("radius",radius);
                shader.setFloatUniform("screenOrigin",location[0],location[1]);
                shader.setFloatUniform("wallpaperOrigin",ox,oy);
                shader.setFloatUniform("wallpaperScale",scale);
                shader.setFloatUniform("px",px);
                shader.setFloatUniform("press",p);
                shader.setFloatUniform("reveal",entrance);
                shader.setFloatUniform("hasWallpaper",wallpaper==null?0f:1f);
                paint.setAlpha(alpha);
                canvas.drawCircle(x,y,radius+4f*px,paint);
                return;
            }catch(Throwable t){disableShader(t);}
        }
        // No opaque grey disc when the real wallpaper or GPU is unavailable.
        fallback.setStyle(Paint.Style.FILL);fallback.setShader(null);
        fallback.setColor(Color.argb((int)((18+135*p)*entrance*alpha/255f),255,255,255));
        canvas.drawCircle(x,y,radius,fallback);
        fallback.setStyle(Paint.Style.STROKE);fallback.setStrokeWidth(Math.max(1f,radius*0.018f));
        fallback.setColor(Color.argb((int)(120*entrance*alpha/255f),255,255,255));
        canvas.drawCircle(x,y,radius-1,fallback);
    }
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);fallback.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
