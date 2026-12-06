package com.pinliquid;

import android.app.WallpaperManager;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import de.robv.android.xposed.XposedBridge;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class WallpaperSource {
    interface Callback { void ready(Bitmap bitmap); }
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Bitmap cached;
    private static long at;
    private static Bitmap soften(Bitmap input) {
        int w=42,h=Math.max(1,Math.round(w*input.getHeight()/(float)input.getWidth()));
        Bitmap tiny=Bitmap.createScaledBitmap(input,w,h,true);
        Bitmap soft=Bitmap.createBitmap(input.getWidth(),input.getHeight(),Bitmap.Config.ARGB_8888);
        Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm=new ColorMatrix(new float[]{0.64f,0,0,0,0, 0,0.64f,0,0,0, 0,0,0.64f,0,0, 0,0,0,1,0});
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        new Canvas(soft).drawBitmap(tiny,null,new android.graphics.Rect(0,0,soft.getWidth(),soft.getHeight()),p);
        return soft;
    }
    static void load(Context context, Callback cb) {
        Context ctx = context.getApplicationContext();
        if (ctx == null) ctx = context;
        final Context app = ctx;
        WORK.execute(() -> {
            long now = android.os.SystemClock.elapsedRealtime();
            if (cached == null || now-at > 15000) {
                Bitmap raw = null;
                try {
                    // The module runs in SystemUI, not its standalone application process.
                    // Only use wallpaper access already granted to the host; otherwise use the lens fallback.
                    if (app.checkSelfPermission("android.permission.READ_WALLPAPER_INTERNAL") == PackageManager.PERMISSION_GRANTED
                            || Environment.isExternalStorageManager()) {
                        WallpaperManager wm = WallpaperManager.getInstance(app);
                        raw = read(wm, WallpaperManager.FLAG_LOCK);
                        if (raw == null) raw = read(wm, WallpaperManager.FLAG_SYSTEM);
                    }
                } catch (Throwable ignored) {}
                if (raw != null) {
                    // Original GlassLock v5 wallpaper preparation: 400px and 1.37 saturation.
                    int w=400;
                    int h=Math.max(1,Math.round(w*raw.getHeight()/(float)raw.getWidth()));
                    Bitmap small=Bitmap.createScaledBitmap(raw,w,h,true);
                    Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                    ColorMatrix sat=new ColorMatrix();sat.setSaturation(1.37f);
                    Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
                    p.setColorFilter(new ColorMatrixColorFilter(sat));
                    new Canvas(out).drawBitmap(small,0,0,p);
                    cached=soften(out);
                    XposedBridge.log("PinLiquid: dark soft wallpaper sample ready "+w+"x"+h);
                } else {
                    cached=null;
                    XposedBridge.log("PinLiquid: wallpaper unavailable; transparent edge-only fallback (no refraction)");
                }
                at=now;
            }
            Bitmap result=cached;
            UI.post(() -> cb.ready(result));
        });
    }
    // Host permission is checked before this call; a revoked permission is handled by the fallback.
    @SuppressLint("MissingPermission")
    private static Bitmap read(WallpaperManager wm,int flag) {
        try (ParcelFileDescriptor fd = wm.getWallpaperFile(flag)) {
            if (fd == null) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds=true;
            BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(),null,o);
            if(o.outWidth<=0 || o.outHeight<=0) return null;
            int sample=1;
            while (Math.max(o.outWidth,o.outHeight)/sample > 1400) sample*=2;
            try (ParcelFileDescriptor second=wm.getWallpaperFile(flag)) {
                if(second==null)return null;
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inSampleSize=sample;
                return BitmapFactory.decodeFileDescriptor(second.getFileDescriptor(),null,opts);
            }
        } catch(Throwable ignored) { return null; }
    }
}
