package com.bithextransit.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

public abstract class BaseActivity extends Activity {

    private static Typeface cachedTypeface;
    private static boolean typefaceLoaded = false;

    public static Typeface getAppTypeface(Context ctx) {
        if (typefaceLoaded) return cachedTypeface;
        typefaceLoaded = true;
        String[] candidates = {"fonts/Vazirmatn.ttf", "fonts/IRANSans.ttf", "fonts/Vazir.ttf"};
        for (String path : candidates) {
            try {
                cachedTypeface = Typeface.createFromAsset(ctx.getAssets(), path);
                return cachedTypeface;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        applyFont(getWindow().getDecorView());
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        applyFont(getWindow().getDecorView());
    }

    public void applyFont(View v) {
        Typeface tf = getAppTypeface(this);
        if (tf == null) return;
        if (v instanceof TextView) {
            ((TextView) v).setTypeface(tf);
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyFont(vg.getChildAt(i));
            }
        }
    }
}
