package com.pinliquid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.PathInterpolator;
import java.util.ArrayList;
import java.util.WeakHashMap;
import de.robv.android.xposed.XposedHelpers;

/** Renders native visual CharState factors only; does not access whichChar, mText, or any credential. */
final class PremiumDots {
    private final View view;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final PathInterpolator pop=new PathInterpolator(.34f,1.56f,.64f,1f);
    private final WeakHashMap<Object,Long> pops=new WeakHashMap<>();
    private long errorAt=-1;
    private int previousVisible, errorVisible;
    private boolean waitingForNativeClear;
    PremiumDots(View v){view=v;}
    private ArrayList<?> visualStates(){
        Object states=XposedHelpers.getObjectField(view,"mTextChars");
        return states instanceof ArrayList?(ArrayList<?>)states:null;
    }
    boolean canDraw(){
        ArrayList<?> s=visualStates();
        float u=PremiumGlass.unit(view);
        return s!=null&&s.size()<=PremiumSpec.DOT_SLOTS&&view.getWidth()>=((PremiumSpec.DOT_SLOTS-1)*PremiumSpec.DOT_PITCH+12)*u&&view.getHeight()>=12*u;
    }
    void enteredVisual(Object state){
        pops.put(state,SystemClock.uptimeMillis());
        if(waitingForNativeClear){waitingForNativeClear=false;errorAt=-1;}
        view.invalidate();
    }
    boolean error(){
        if(!canDraw()||!view.isShown()||!android.animation.ValueAnimator.areAnimatorsEnabled())return false;
        long now=SystemClock.uptimeMillis();
        if(errorAt>=0&&now-errorAt<PremiumSpec.ERROR_MS)return true;
        ArrayList<?> s=visualStates();
        errorVisible=Math.min(PremiumSpec.DOT_SLOTS,Math.max(previousVisible,s.size()));
        if(errorVisible<=0)return false;
        errorAt=now;waitingForNativeClear=true;
        view.postInvalidateOnAnimation();
        return true;
    }
    boolean draw(Canvas canvas){
        if(!canDraw())return false;
        ArrayList<?> states=visualStates();
        int n=states.size();
        // Snapshot only renderer floats before drawing, so a missing field returns to stock.
        float[] factors=new float[n];
        float[] scales=new float[n];
        long now=SystemClock.uptimeMillis();
        boolean moving=false;
        boolean animations=android.animation.ValueAnimator.areAnimatorsEnabled();
        for(int i=0;i<n;i++){
            Object st=states.get(i);
            float width=XposedHelpers.getFloatField(st,"currentWidthFactor");
            float dot=XposedHelpers.getFloatField(st,"currentDotSizeFactor");
            float text=XposedHelpers.getFloatField(st,"currentTextSizeFactor");
            factors[i]=Math.max(0f,Math.min(1f,Math.max(dot,Math.min(width,text))));
            Long since=pops.get(st);
            if(since==null&&factors[i]>.01f){since=now;pops.put(st,since);}
            float elapsed=since==null?PremiumSpec.DOT_POP_MS:now-since;
            scales[i]=1f;
            if(animations&&elapsed<PremiumSpec.DOT_POP_MS){
                scales[i]=elapsed<=PremiumSpec.DOT_PEAK_MS?PremiumSpec.DOT_PEAK:
                    PremiumSpec.DOT_PEAK+(1-PremiumSpec.DOT_PEAK)*pop.getInterpolation(
                        (elapsed-PremiumSpec.DOT_PEAK_MS)/(PremiumSpec.DOT_POP_MS-PremiumSpec.DOT_PEAK_MS));
                factors[i]=1f;moving=true;
            }
        }
        if(n==0&&waitingForNativeClear&&errorAt>=0&&now-errorAt>=PremiumSpec.ERROR_MS){waitingForNativeClear=false;errorAt=-1;}
        float t=errorAt<0?0:Math.min(1f,(now-errorAt)/(float)PremiumSpec.ERROR_MS);
        boolean error=errorAt>=0;
        float u=PremiumGlass.unit(view);
        float shake=error&&t<1f?(float)(PremiumSpec.SHAKE_PX*u/3f*Math.sin(2*Math.PI*PremiumSpec.SHAKE_CYCLES*t)*Math.pow(1-t,1.6)):0f;
        float center=view.getWidth()/2f+shake,y=view.getHeight()/2f,r=PremiumSpec.DOT_DIAMETER*u/2f;
        previousVisible=0;
        for(int i=0;i<PremiumSpec.DOT_SLOTS;i++){
            float x=center+(i-(PremiumSpec.DOT_SLOTS-1)/2f)*PremiumSpec.DOT_PITCH*u;
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1f,.75f*u));
            paint.setColor(Color.argb(64,255,255,255));canvas.drawCircle(x,y,r,paint);
            float f=error?(i<errorVisible?1-t:0):(i<n?factors[i]:0f);
            if(f<=.001f)continue;
            previousVisible++;
            float scale=error?(.72f+.28f*f):scales[i];
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.argb((int)(255*f),255,255,255));
            canvas.drawCircle(x,y,r*scale,paint);
            if(!error&&scale>1.05f){
                paint.setColor(Color.argb(42,255,255,255));
                canvas.drawCircle(x,y,r*scale*1.18f,paint);
            }
        }
        if(moving||(error&&t<1f))view.postInvalidateOnAnimation();
        return true;
    }
}
