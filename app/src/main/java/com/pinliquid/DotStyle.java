package com.pinliquid;

import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import java.util.WeakHashMap;

/**
 * Preserve the system's real PIN indicator and its animated drawable state.
 * Only style existing indicator images; never read the PIN, create fake
 * placeholders, or count input events.
 */
final class DotStyle {
    private static final WeakHashMap<ImageView,Boolean> STYLED=new WeakHashMap<>();
    static void apply(View root){visit(root,false);}
    private static void visit(View v,boolean inDots){
        String n=v.getClass().getSimpleName();
        boolean shape=inDots||n.equals("PinShapeHintingView")||n.equals("PinShapeNonHintingView");
        if(shape && v instanceof ImageView){
            ImageView image=(ImageView)v;
            if(image.getWidth()>0 && image.getHeight()>0 && !STYLED.containsKey(image)){
                int pad=Math.round(Math.min(image.getWidth(),image.getHeight())*0.17f);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setPadding(Math.max(image.getPaddingLeft(),pad),Math.max(image.getPaddingTop(),pad),
                    Math.max(image.getPaddingRight(),pad),Math.max(image.getPaddingBottom(),pad));
                STYLED.put(image,Boolean.TRUE);
            }
        }
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++)visit(group.getChildAt(i),shape);
        }
    }
}
