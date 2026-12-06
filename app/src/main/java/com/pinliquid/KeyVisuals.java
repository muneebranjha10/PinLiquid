package com.pinliquid;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;

/** Paint the existing static keypad label at the optical center, without changing its semantics. */
final class KeyVisuals {
    private final View key;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect glyphBounds=new Rect();
    private TextView digit;
    private ColorStateList originalColor;
    private final ArrayList<TextView> letters=new ArrayList<>();
    private final ArrayList<Integer> originalVisibility=new ArrayList<>();
    private String label;
    KeyVisuals(View key) {
        this.key=key;
        ink.setTypeface(Typeface.create(Typeface.create("sans-serif",Typeface.NORMAL),400,false));
        ink.setTextAlign(Paint.Align.CENTER);
    }
    static float baseRadius(View key,int width,int height) {
        float screen=key.getResources().getDisplayMetrics().widthPixels;
        return Math.min(screen*0.094f,Math.min(width,height)*0.46f);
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
        String value=null;
        for(TextView t:labels){
            CharSequence s=t.getText();
            if(s!=null && s.length()==1 && Character.isDigit(s.charAt(0))){
                found=t;value=s.toString();
                String id=idName(t);
                if(id.equals("digit_text") || id.equals("digit"))break;
            }
        }
        if(found==null){restore();return;}
        if(found!=digit){restore();digit=found;originalColor=digit.getTextColors();}
        label=value;
        // The native label stays in the hierarchy with its text and accessibility.
        // Only its paint is transparent while the same static label is drawn by the lens.
        if(digit.getCurrentTextColor()!=Color.TRANSPARENT){
            originalColor=digit.getTextColors();digit.setTextColor(Color.TRANSPARENT);
        }
        for(TextView t:labels){
            if(t==digit)continue;
            String id=idName(t);
            CharSequence s=t.getText();
            if(id.contains("klondike") || id.contains("letters") ||
               (s!=null && s.length()>0 && s.length()<=6 && s.toString().matches("[A-Za-z ]+"))){
                if(!letters.contains(t)){letters.add(t);originalVisibility.add(t.getVisibility());}
                if(t.getVisibility()!=View.GONE)t.setVisibility(View.GONE);
            }
        }
    }
    void draw(Canvas canvas,float x,float y,float baseRadius,int alpha){
        if(label==null || digit==null || baseRadius<=0 || digit.getCurrentTextColor()!=Color.TRANSPARENT)return;
        // Match the reference's numeral ink height (not Android's font-size in sp).
        // At 1080px screen width, a 203px lens has a ~66px high numeral.
        ink.setTextSize(100f);
        ink.getTextBounds("8",0,1,glyphBounds);
        float em=100f*(baseRadius*2f*0.325f)/Math.max(1,glyphBounds.height());
        ink.setTextSize(em);
        ink.getTextBounds(label,0,label.length(),glyphBounds);
        ink.setColor(Color.WHITE);
        ink.setAlpha(Math.max(0,Math.min(255,alpha)));
        canvas.drawText(label,x,y-(glyphBounds.top+glyphBounds.bottom)*0.5f,ink);
    }
    void restore(){
        if(digit!=null && originalColor!=null && digit.getCurrentTextColor()==Color.TRANSPARENT)digit.setTextColor(originalColor);
        for(int i=0;i<letters.size();i++){
            TextView t=letters.get(i);
            if(t.getVisibility()==View.GONE)t.setVisibility(originalVisibility.get(i));
        }
        letters.clear();originalVisibility.clear();
        digit=null;originalColor=null;label=null;
    }
}
