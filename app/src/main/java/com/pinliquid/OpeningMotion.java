package com.pinliquid;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.Transformation;

/** Sampled from the reference's opening frames; transforms the complete key visually. */
final class OpeningMotion extends Animation {
    private static final float[] MS={0,50,100,150,210,270,340,430};
    // Vertical displacement expressed in resting lens diameters.
    private static final float[] TOP={0.46f,0.18f,-0.24f,-0.26f,-0.03f,0.06f,-0.025f,0};
    private static final float[] BOTTOM={1.25f,0.92f,0.32f,-0.16f,-0.20f,0.015f,0.035f,0};
    private static final float[] SCALE={0.94f,1.13f,1.16f,1.12f,1.035f,0.98f,1.014f,1};
    private static final float[] ALPHA={0,0.58f,1,1,1,1,1,1};
    private final float row,diameter,cx,cy;
    OpeningMotion(View key,int row,int col){
        this.row=Math.max(0,Math.min(3,row))/3f;
        diameter=2f*KeyVisuals.baseRadius(key,key.getWidth(),key.getHeight());
        cx=key.getWidth()/2f;cy=key.getHeight()/2f;
        setDuration(430L);
        setStartOffset(col==1?12L:0L);
        setInterpolator(new LinearInterpolator());
        setFillBefore(true);
        setFillAfter(false);
    }
    static float sample(float[] values,float ms){
        for(int i=1;i<MS.length;i++)if(ms<=MS[i]){
            float u=Math.max(0,Math.min(1,(ms-MS[i-1])/(MS[i]-MS[i-1])));
            u=u*u*(3f-2f*u);
            return values[i-1]+(values[i]-values[i-1])*u;
        }
        return values[values.length-1];
    }
    @Override protected void applyTransformation(float time,Transformation tr){
        float ms=time*430f;
        float y=(sample(TOP,ms)*(1f-row)+sample(BOTTOM,ms)*row)*diameter;
        float s=sample(SCALE,ms);
        tr.getMatrix().setScale(s,s,cx,cy);
        tr.getMatrix().postTranslate(0,y);
        tr.setAlpha(sample(ALPHA,ms));
    }
    static void play(View key,int row,int col){
        if(!ValueAnimator.areAnimatorsEnabled() || key.getWidth()<=0 || key.getHeight()<=0)return;
        key.startAnimation(new OpeningMotion(key,row,col));
    }
}
