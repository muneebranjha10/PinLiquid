package com.pinliquid;

import android.app.WallpaperManager;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
                    // Two-step resampling softens the wallpaper without retaining a full-size bitmap.
                    int w = Math.min(180, raw.getWidth());
                    int h = Math.max(1, Math.round(w * raw.getHeight() / (float)raw.getWidth()));
                    Bitmap small = Bitmap.createScaledBitmap(raw, w, h, true);
                    int tw=Math.max(1,w/2), th=Math.max(1,h/2);
                    Bitmap blur=Bitmap.createScaledBitmap(small,tw,th,true);
                    cached=Bitmap.createScaledBitmap(blur,w,h,true);
                } else {
                    cached=null;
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
