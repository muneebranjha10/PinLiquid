package com.pinliquid;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.DisplayMetrics;
import android.view.View;

/** Wallpaper-only soft background. Does not draw, copy or obscure native controls. */
final class BlurBackdrop extends Drawable {
    private final View host;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Paint scrim=new Paint();
    private final int[] loc=new int[2];
    private final Matrix matrix=new Matrix();
    private Bitmap bitmap;
    private BitmapShader texture;
    private int alpha=255;
    BlurBackdrop(View host){this.host=host;}
    void setWallpaper(Bitmap b){
        bitmap=b;
        texture=b==null?null:new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        paint.setShader(texture);
        invalidateSelf();
    }
    @Override public void draw(Canvas canvas){
        if(bitmap==null||texture==null)return;
        Rect bounds=getBounds();
        if(bounds.isEmpty())return;
        DisplayMetrics m=new DisplayMetrics();
        if(host.getDisplay()!=null)host.getDisplay().getRealMetrics(m);
        else m.setTo(host.getResources().getDisplayMetrics());
        host.getLocationOnScreen(loc);
        float s=Math.max(m.widthPixels/(float)bitmap.getWidth(),m.heightPixels/(float)bitmap.getHeight());
        float ox=(m.widthPixels-bitmap.getWidth()*s)*0.5f-loc[0];
        float oy=(m.heightPixels-bitmap.getHeight()*s)*0.5f-loc[1];
        matrix.setScale(s,s);matrix.postTranslate(ox,oy);
        texture.setLocalMatrix(matrix);
        paint.setAlpha(alpha);
        canvas.drawRect(bounds,paint);
    }
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
