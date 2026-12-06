package com.pinliquid;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

final class LiquidLens extends Drawable {
    // The signed-distance circular lens follows GlassLock's refractive-edge design.
    // Sample position is in wallpaper pixels, computed from the actual screen position.
    private static final String AGSL = """
        uniform shader wallpaper;
        uniform float2 center;
        uniform float radius;
        uniform float2 screenOrigin;
        uniform float2 wallpaperOrigin;
        uniform float wallpaperScale;
        uniform float press;
        uniform float reveal;
        uniform float hasWallpaper;
        half4 main(float2 xy) {
            float2 q=(xy-center)/max(radius,1.0);
            float d=length(q);
            float2 normal=q/max(d,0.001);
            float inward=clamp(1.0-d,0.0,1.0);
            float edge=1.0-smoothstep(0.0,0.30,inward);
            float bend=1.0-sqrt(max(0.0,1.0-edge*edge));
            float2 samplePos=xy+screenOrigin+normal*radius*bend*(0.23+0.17*press)
                +(xy-center)*0.055;
            half3 bg=wallpaper.eval((samplePos-wallpaperOrigin)/max(wallpaperScale,0.001)).rgb;
            bg=mix(half3(0.17,0.18,0.21),bg,half(hasWallpaper));
            float rim=exp(-pow((d-0.976)/0.018,2.0));
            float light=pow(abs(dot(normal,float2(-0.45,-0.893))),4.0);
            float inner=exp(-pow((d-0.89)/0.09,2.0))*light;
            float halo=exp(-pow((d-0.87)/0.18,2.0))*0.055;
            float white=0.075+rim*(0.18+0.45*light)+inner*0.12+halo;
            float flash=press*(0.68+0.20*(1.0-d));
            half3 rgb=mix(bg,half3(1.0),half(clamp(white+flash,0.0,0.95)));
            float mask=1.0-smoothstep(0.98,1.01,d);
            float opacity=mask*reveal*mix(0.24,0.83,hasWallpaper);
            opacity=mix(opacity,mask*reveal,clamp(press,0.0,1.0)*0.65);
            return half4(rgb*half(opacity),half(opacity));
        }
        """;
    private final View host;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint fallback=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] location=new int[2];
    private RuntimeShader shader;
    private Bitmap wallpaper;
    private float pressure, entrance=1f;
    private boolean down;
    private int alpha=255;
    private ValueAnimator motion, opening;

    LiquidLens(View host) {
        this.host=host;
        // Compile before the background is installed. Invalid AGSL safely falls back.
        try {
            shader=new RuntimeShader(AGSL);
            Bitmap neutral=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
            neutral.eraseColor(0xff30343b);
            shader.setInputShader("wallpaper",new BitmapShader(neutral,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
            paint.setShader(shader);
        } catch(Throwable t) { shader=null; paint.setShader(null); }
    }
    void setWallpaper(Bitmap b) {
        wallpaper=b;
        if(shader!=null && b!=null) {
            try { shader.setInputShader("wallpaper",new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)); }
            catch(Throwable t) { shader=null; paint.setShader(null); }
        }
        invalidateSelf();
    }
    void reveal(long delay) {
        if(opening!=null) opening.cancel();
        entrance=0f;
        opening=ValueAnimator.ofFloat(0f,1f);
        opening.setStartDelay(delay);
        opening.setDuration(280);
        opening.setInterpolator(new DecelerateInterpolator(1.7f));
        opening.addUpdateListener(a->{entrance=(Float)a.getAnimatedValue(); invalidateSelf();});
        opening.start();
        invalidateSelf();
    }
    void stop() {
        if(motion!=null) motion.cancel();
        if(opening!=null) opening.cancel();
        pressure=0; down=false; entrance=1;
    }
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state) {
        boolean pressed=false, enabled=false;
        for(int s:state) {
            if(s==android.R.attr.state_pressed) pressed=true;
            if(s==android.R.attr.state_enabled) enabled=true;
        }
        pressed &= enabled;
        if(pressed==down)return false;
        down=pressed;
        if(motion!=null)motion.cancel();
        motion=ValueAnimator.ofFloat(pressure,down?1f:0f);
        motion.setDuration(down?115:340);
        motion.setInterpolator(down?new DecelerateInterpolator(1.6f):new OvershootInterpolator(0.85f));
        motion.addUpdateListener(a->{pressure=(Float)a.getAnimatedValue();invalidateSelf();});
        motion.start();
        return true;
    }
    @Override public void draw(Canvas canvas) {
        Rect bounds=getBounds();
        if(bounds.isEmpty())return;
        float p=Math.max(0f,Math.min(1f,pressure));
        float x=bounds.exactCenterX(), y=bounds.exactCenterY();
        float radius=Math.min(bounds.width(),bounds.height())*0.44f
                *(1f+0.105f*pressure)*(0.80f+0.20f*entrance);
        if(radius<=0)return;
        if(shader!=null && canvas.isHardwareAccelerated()) {
            try {
                host.getLocationOnScreen(location);
                DisplayMetrics metrics=new DisplayMetrics();
                if(host.getDisplay()!=null)host.getDisplay().getRealMetrics(metrics);
                else metrics.setTo(host.getResources().getDisplayMetrics());
                float scale=wallpaper==null?1f:Math.max(metrics.widthPixels/(float)wallpaper.getWidth(),
                    metrics.heightPixels/(float)wallpaper.getHeight());
                float ox=wallpaper==null?0f:(metrics.widthPixels-wallpaper.getWidth()*scale)/2f;
                float oy=wallpaper==null?0f:(metrics.heightPixels-wallpaper.getHeight()*scale)/2f;
                shader.setFloatUniform("center",x,y);
                shader.setFloatUniform("radius",radius);
                shader.setFloatUniform("screenOrigin",location[0],location[1]);
                shader.setFloatUniform("wallpaperOrigin",ox,oy);
                shader.setFloatUniform("wallpaperScale",scale);
                shader.setFloatUniform("press",p);
                shader.setFloatUniform("reveal",entrance);
                shader.setFloatUniform("hasWallpaper",wallpaper==null?0f:1f);
                paint.setAlpha(alpha);
                canvas.drawCircle(x,y,radius*1.02f,paint);
                return;
            } catch(Throwable t){shader=null;paint.setShader(null);}
        }
        // Fail-safe translucent surface for unsupported GPU or unavailable wallpaper.
        int a=(int)((35+165*p)*entrance*alpha/255f);
        fallback.setStyle(Paint.Style.FILL);
        fallback.setShader(null);
        fallback.setColor(Color.argb(a,255,255,255));
        canvas.drawCircle(x,y,radius,fallback);
        fallback.setStyle(Paint.Style.STROKE);
        fallback.setStrokeWidth(Math.max(1f,radius*0.018f));
        fallback.setColor(Color.argb((int)(100*entrance*alpha/255f),255,255,255));
        canvas.drawCircle(x,y,radius-1,fallback);
    }
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);fallback.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
