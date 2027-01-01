package com.bithextransit.util;

import android.graphics.Bitmap;





public final class BitmapCompat {

    private BitmapCompat() {
    }

    public static int getByteCount(Bitmap bitmap) {
        if (bitmap == null) {
            return 0;
        }
        if (android.os.Build.VERSION.SDK_INT >= 12) {
            return bitmap.getByteCount();
        }
        return bitmap.getRowBytes() * bitmap.getHeight();
    }
}
