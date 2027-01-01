package com.bithextransit.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.bithextransit.R;

public class AboutActivity extends BaseActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_about);

        Typeface tf = getAppTypeface(this);

        applyFontDeep(findViewById(android.R.id.content));

        Button btnHelp = (Button) findViewById(R.id.btn_help_about);
        if (btnHelp != null) {
            btnHelp.setTypeface(tf);
            btnHelp.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startActivity(new Intent(AboutActivity.this, HelpActivity.class));
                }
            });
        }

        Button btnClose = (Button) findViewById(R.id.btn_close_about);
        if (btnClose != null) {
            btnClose.setTypeface(tf);
            btnClose.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
        }
    }

    private void applyFontDeep(View v) {
        Typeface tf = getAppTypeface(this);
        if (tf == null || v == null) return;
        if (v instanceof TextView) ((TextView) v).setTypeface(tf);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) applyFontDeep(vg.getChildAt(i));
        }
    }
}
