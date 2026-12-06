package com.pinliquid;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.lang.reflect.Method;
import de.robv.android.xposed.XposedBridge;

/** Same-target optical material, adapted from the supplied GlassUiPillDrawable.kt.
 * Never captures the display or changes security flags. Native API is optional. */
final class PremiumGlass extends Drawable {
    private static final String COMMON = """
        uniform float2 center;
        uniform float2 halfBox;
        uniform float unit;
        uniform float press;
        uniform float contrast;
        float sdBox(float2 p,float2 b) {
            float r=min(b.x,b.y);
            float2 q=abs(p)-b+r;
            return min(max(q.x,q.y),0.0)+length(max(q,0.0))-r;
        }
        float2 normal(float2 p,float2 b) {
            float e=max(.5,unit*.33);
            float2 g=float2(sdBox(p+float2(e,0.0),b)-sdBox(p-float2(e,0.0),b),
                            sdBox(p+float2(0.0,e),b)-sdBox(p-float2(0.0,e),b));
            return length(g)>0.0001?normalize(g):float2(0.0,-1.0);
        }
        float2 warp(float2 xy,float2 p,float2 n,float t,float bevel) {
            float band=1.0-t;
            float domeSlope=pow(band,1.45)/sqrt(t*(2.0-t)+0.14);
            float domeNorm=clamp(domeSlope*0.3742,0.0,1.0);
            float dispMag=bevel*(1.25+0.85*0.65)*(0.45+0.55*0.85)*domeNorm;
            return xy-n*dispMag-p*0.035;
        }
        float3 light(float3 c,float2 n,float distIn,float t,float minHalf) {
            float luma=dot(c,float3(0.2126,0.7152,0.0722));
            c=clamp(mix(float3(luma),c,1.18),0.0,1.0);
            c=mix(c,float3(1.0),0.25*contrast);
            float rim=1.0-smoothstep(0.0,max(1.0,minHalf*0.18),distIn);
            c=clamp(c+rim*pow(clamp(-n.y,0.0,1.0),1.7)*0.23*contrast,0.0,1.0);
            c*=1.0-rim*pow(clamp(n.y,0.0,1.0),1.4)*0.15*contrast;
            return mix(c,float3(1.0),0.83*press);
        }
        """;
    private static final String WALL = """
        uniform shader texture;
        uniform float2 origin;
        uniform float2 textureOrigin;
        uniform float textureScale;
        uniform float available;
        """+COMMON+"""
        half4 main(float2 xy) {
            float2 p=xy-center;
            float d=sdBox(p,halfBox);
            float inside=1.0-smoothstep(-0.75,0.75,d);
            if(d>0.75) {
                float sh=sdBox(p-float2(0.0,1.5*unit),halfBox);
                return half4(0.0,0.0,0.0,half(0.12*contrast*exp(-max(sh,0.0)/max(1.0,2.2*unit))));
            }
            float distIn=max(-d,0.0), m=min(halfBox.x,halfBox.y);
            float2 n=normal(p,halfBox);
            float bevel=max(.8,min(m*.5,clamp(m*.5,3.5*unit,10.5*unit)));
            float t=clamp(distIn/bevel,0.0,1.0);
            float2 pos=(warp(xy,p,n,t,bevel)+origin-textureOrigin)/max(textureScale,0.001);
            float3 c=float3(texture.eval(pos).rgb);
            c=light(c,n,distIn,t,m);
            if(available<.5) {
                float rim=1.0-smoothstep(0.0,max(1.0,m*.18),distIn);
                float a=inside*clamp(.25*contrast+.23*rim*max(-n.y,0.0)+.68*press,0.0,1.0);
                return half4(half3(a),half(a));
            }
            return half4(half3(c*inside),half(inside));
        }
        """;
    private static final String LIVE = "uniform shader behind;\n"+COMMON+"""
        half4 main(float2 xy) {
            half4 original=behind.eval(xy);
            float2 p=xy-center;
            float d=sdBox(p,halfBox);
            if(d>0.75)return original;
            float m=min(halfBox.x,halfBox.y), distIn=max(-d,0.0);
            float2 n=normal(p,halfBox);
            float bevel=max(.8,min(m*.5,clamp(m*.5,3.5*unit,10.5*unit)));
            float t=clamp(distIn/bevel,0.0,1.0);
            float2 pos=warp(xy,p,n,t,bevel);
            float s=max(unit*1.9,m*.022);
            half4 b=behind.eval(pos)*half(.40);
            b+=(behind.eval(pos+float2(s,0.0))+behind.eval(pos-float2(s,0.0))+
                behind.eval(pos+float2(0.0,s))+behind.eval(pos-float2(0.0,s)))*half(.15);
            float inside=1.0-smoothstep(-.75,.75,d);
            if(b.a<.05) {
                float a=inside*clamp(.25*contrast+.68*press,0.0,1.0);
                return half4(half3(a),half(a));
            }
            float3 c=light(float3(b.rgb)/max(float(b.a),.001),n,distIn,t,m);
            return mix(original,half4(half3(c*float(b.a)),b.a),half(inside));
        }
        """;
    private final View host;
    private final boolean pill;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint fallback=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] loc=new int[2];
    private RuntimeShader shader,liveShader;
    private RenderNode liveNode;
    private Method nativeBackdrop;
    private Bitmap wallpaper;
    private float pressure;
    private ValueAnimator pressAnimator;
    private boolean down;
    private int alpha=255,nodeW,nodeH;
    private boolean liveBroken;
    private static boolean reported;
    PremiumGlass(View host,boolean pill) {
        this.host=host;this.pill=pill;
        try {
            shader=new RuntimeShader(WALL);
            Bitmap neutral=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
            neutral.eraseColor(0xff353038);
            shader.setInputShader("texture",new BitmapShader(neutral,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
            paint.setShader(shader);
        }catch(Throwable t){shader=null;paint.setShader(null);report(t);}
        // A vendor without the native API stays on the wallpaper path.
        try {
            nativeBackdrop=RenderNode.class.getMethod("setBackdropRenderEffect",RenderEffect.class);
            liveShader=new RuntimeShader(LIVE);
            liveNode=new RenderNode("PinLiquidPremiumBackdrop");
            liveNode.setClipToBounds(true);
        }catch(Throwable absent){nativeBackdrop=null;liveShader=null;liveNode=null;}
    }
    private static void report(Throwable t){if(!reported){reported=true;XposedBridge.log("PinLiquid premium shader fallback: "+t);}}
    void wallpaper(Bitmap b) {
        wallpaper=b;
        if(b!=null&&shader!=null)try {
            shader.setInputShader("texture",new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        }catch(Throwable t){shader=null;paint.setShader(null);report(t);}
        invalidateSelf();
    }
    void stop(){if(pressAnimator!=null)pressAnimator.cancel();pressure=0;down=false;invalidateSelf();}
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state){
        try {
            boolean p=false,en=false;
            for(int i:state){if(i==android.R.attr.state_pressed)p=true;if(i==android.R.attr.state_enabled)en=true;}
            p &= en;if(p==down)return false;down=p;
            if(pressAnimator!=null)pressAnimator.cancel();
            float target=p?1f:0f;
            if(!ValueAnimator.areAnimatorsEnabled()){pressure=target;invalidateSelf();return true;}
            pressAnimator=ValueAnimator.ofFloat(pressure,target);
            pressAnimator.setDuration(p?PremiumSpec.PRESS_IN_MS:PremiumSpec.PRESS_OUT_MS);
            pressAnimator.setInterpolator(new LinearInterpolator());
            pressAnimator.addUpdateListener(a->{pressure=(float)a.getAnimatedValue();invalidateSelf();});
            pressAnimator.start();
            return true;
        }catch(Throwable t){report(t);return false;}
    }
    static float unit(View v){return v.getResources().getDisplayMetrics().widthPixels/PremiumSpec.DESIGN_W;}
    static float radius(View v,int w,int h){return Math.min(PremiumSpec.KEY_DIAMETER*unit(v)/2f,Math.min(w,h)*.46f);}
    private void geometry(RuntimeShader s,float x,float y,float hw,float hh,float u){
        s.setFloatUniform("center",x,y);s.setFloatUniform("halfBox",hw,hh);
        s.setFloatUniform("unit",u);s.setFloatUniform("press",pressure);
        s.setFloatUniform("contrast",pill?.65f:1f);
    }
    private boolean live(Canvas c,Rect b,float x,float y,float hw,float hh,float u){
        if(nativeBackdrop==null||liveBroken||!c.isHardwareAccelerated())return false;
        try{
            // Only evaluate HWUI's same-target backdrop. Separate wallpaper surfaces may be absent.
            geometry(liveShader,x-b.left,y-b.top,hw,hh,u);
            if(nodeW!=b.width()||nodeH!=b.height()){
                nodeW=b.width();nodeH=b.height();
                liveNode.setPosition(0,0,nodeW,nodeH);
                Canvas rec=liveNode.beginRecording(nodeW,nodeH);
                try{Paint p=new Paint();p.setColor(0x01000000);rec.drawRect(0,0,1,1,p);}
                finally{liveNode.endRecording();}
            }
            nativeBackdrop.invoke(liveNode,RenderEffect.createRuntimeShaderEffect(liveShader,"behind"));
            int save=c.save();try{c.translate(b.left,b.top);c.drawRenderNode(liveNode);}finally{c.restoreToCount(save);}
            return true;
        }catch(Throwable t){liveBroken=true;report(t);return false;}
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();if(b.isEmpty())return;
        float x=b.exactCenterX(),y=b.exactCenterY(),u=unit(host);
        float hh=pill?Math.min(b.height()*.46f,16f*u):radius(host,b.width(),b.height());
        float hw=pill?Math.min(b.width()*.48f,63f*u):hh;
        if(hw<=0||hh<=0)return;
        if(wallpaper==null&&live(c,b,x,y,hw,hh,u))return;
        if(shader!=null&&c.isHardwareAccelerated())try{
            geometry(shader,x,y,hw,hh,u);
            host.getLocationOnScreen(loc);
            float w=host.getResources().getDisplayMetrics().widthPixels,h=host.getResources().getDisplayMetrics().heightPixels;
            float scale=wallpaper==null?1f:Math.max(w/wallpaper.getWidth(),h/wallpaper.getHeight());
            shader.setFloatUniform("origin",loc[0],loc[1]);
            shader.setFloatUniform("textureOrigin",wallpaper==null?0:(w-wallpaper.getWidth()*scale)/2f,
                wallpaper==null?0:(h-wallpaper.getHeight()*scale)/2f);
            shader.setFloatUniform("textureScale",scale);
            shader.setFloatUniform("available",wallpaper==null?0f:1f);
            paint.setAlpha(alpha);
            c.drawRect(x-hw-4*u,y-hh-4*u,x+hw+4*u,y+hh+4*u,paint);
            return;
        }catch(Throwable t){shader=null;paint.setShader(null);report(t);}
        fallback.setStyle(Paint.Style.FILL);
        fallback.setColor(Color.argb((int)((pill?42:64)+165*pressure)*alpha/255,255,255,255));
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,hh,hh,fallback);
        fallback.setStyle(Paint.Style.STROKE);fallback.setStrokeWidth(Math.max(1,u*.6f));
        fallback.setColor(Color.argb(90*alpha/255,255,255,255));
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,hh,hh,fallback);
    }
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);fallback.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
