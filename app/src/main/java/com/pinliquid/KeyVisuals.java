package com.pinliquid;

import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;

/** Styles only the native, static keypad labels. Never touches the credential field. */
final class KeyVisuals {
    private final View key;
    private TextView digit;
    private float lastSize=-1;
    private final int[] keyPos=new int[2], digitPos=new int[2];

    KeyVisuals(View key) { this.key=key; }

    static float baseRadius(View key,int width,int height) {
        float screen=key.getResources().getDisplayMetrics().widthPixels;
        // Reference: 203px diameter on a 1080px wide portrait screen.
        // Cap to the available native key cell; leave room for held expansion.
        return Math.min(screen*0.094f,Math.min(width,height)*0.425f);
    }
    private static void texts(View v,ArrayList<TextView> out) {
        if(v instanceof TextView)out.add((TextView)v);
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)texts(g.getChildAt(i),out);
        }
    }
    private static String idName(View v) {
        try{return v.getResources().getResourceEntryName(v.getId());}
        catch(Throwable ignored){return "";}
    }
    void style() {
        ArrayList<TextView> labels=new ArrayList<>();
        texts(key,labels);
        TextView found=null;
        for(TextView t:labels){
            String id=idName(t);
            CharSequence s=t.getText();
            // Only static labels inside native number keys, not password input.
            if(id.equals("digit_text") || id.equals("digit") ||
               (s!=null && s.length()==1 && Character.isDigit(s.charAt(0)))){
                found=t;break;
            }
        }
        if(found==null)return;
        digit=found;
        for(TextView t:labels){
            if(t==digit)continue;
            String id=idName(t);
            CharSequence s=t.getText();
            if(id.contains("klondike") || id.contains("letters") ||
               (s!=null && s.length()>0 && s.length()<=6 && s.toString().matches("[A-Za-z ]+"))){
                if(t.getVisibility()!=View.GONE)t.setVisibility(View.GONE);
            }
        }
        float diameter=baseRadius(key,key.getWidth(),key.getHeight())*2f;
        if(diameter<=0)return;
        // Reference glyph height is ~0.325 of diameter; the font em is ~0.44.
        float size=diameter*0.445f;
        if(Math.abs(size-lastSize)>0.5f || Math.abs(digit.getTextSize()-size)>0.5f){
            digit.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
            digit.setTextSize(TypedValue.COMPLEX_UNIT_PX,size);
            lastSize=size;
        }
        if(digit.getCurrentTextColor()!=Color.WHITE)digit.setTextColor(Color.WHITE);
        digit.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        digit.setIncludeFontPadding(false);
        digit.setGravity(Gravity.CENTER);
    }
    void center() {
        if(digit==null||digit.getWidth()==0||digit.getHeight()==0)return;
        key.getLocationInWindow(keyPos);
        digit.getLocationInWindow(digitPos);
        float dx=keyPos[0]+key.getWidth()*0.5f-digitPos[0]-digit.getWidth()*0.5f;
        float dy=keyPos[1]+key.getHeight()*0.5f-digitPos[1]-digit.getHeight()*0.5f;
        // Native parent transforms are retained. Only shift the label inside its key.
        if(Math.abs(dx)>1f)digit.setTranslationX(digit.getTranslationX()+dx);
        if(Math.abs(dy)>1f)digit.setTranslationY(digit.getTranslationY()+dy);
    }
    void entrance(float alpha,float scale) {
        if(digit==null)return;
        digit.setAlpha(Math.max(0f,Math.min(1f,alpha)));
        digit.setScaleX(scale);digit.setScaleY(scale);
    }
    void reset() {
        if(digit!=null){digit.setAlpha(1f);digit.setScaleX(1f);digit.setScaleY(1f);}
    }
}
