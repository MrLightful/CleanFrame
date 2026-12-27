package local.cleanframe.tv;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.util.Log;

import java.io.ByteArrayOutputStream;

final class CatalogArtwork {
    private final PackageManager packages;
    private final LruCache<String, byte[]> cache = new LruCache<String, byte[]>(4 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, byte[] png) {
            return png.length;
        }
    };

    CatalogArtwork(PackageManager packages) {
        this.packages = packages;
    }

    byte[] forPackage(String id) {
        try {
            Intent launch = packages.getLeanbackLaunchIntentForPackage(id);
            if (launch == null || launch.getComponent() == null) return null;
            String key = id + ":" + packages.getPackageInfo(id, 0).lastUpdateTime;
            byte[] png = cache.get(key);
            if (png != null) return png;

            ActivityInfo activity = packages.getActivityInfo(launch.getComponent(), 0);
            Drawable artwork = activity.loadBanner(packages);
            if (artwork == null && activity.getIconResource() != 0) artwork = activity.loadIcon(packages);
            if (artwork == null) return null;

            png = renderPng(artwork);
            if (png != null) cache.put(key, png);
            return png;
        } catch (PackageManager.NameNotFoundException error) {
            return null;
        } catch (RuntimeException error) {
            Log.w("CleanFrame", "Could not load installed app artwork for " + id, error);
            return null;
        }
    }

    private static byte[] renderPng(Drawable artwork) {
        int intrinsicWidth = Math.max(1, artwork.getIntrinsicWidth());
        int intrinsicHeight = Math.max(1, artwork.getIntrinsicHeight());
        float scale = Math.min(320f / intrinsicWidth, 180f / intrinsicHeight);
        int width = Math.max(1, Math.round(intrinsicWidth * scale));
        int height = Math.max(1, Math.round(intrinsicHeight * scale));
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            artwork.setBounds(0, 0, width, height);
            artwork.draw(new Canvas(bitmap));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            return bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes) ? bytes.toByteArray() : null;
        } finally {
            bitmap.recycle();
        }
    }
}
