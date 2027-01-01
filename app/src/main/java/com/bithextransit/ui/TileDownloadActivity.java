package com.bithextransit.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.bithextransit.BitHexTransitApp;
import com.bithextransit.R;
import com.bithextransit.data.network.TileDownloadService;
import com.bithextransit.data.prefs.SharedPrefs;
import com.bithextransit.util.DeviceCapabilities;
import com.bithextransit.util.NetworkCapability;
import com.bithextransit.util.PersianDigits;

public class TileDownloadActivity extends BaseActivity {

    private int selectedZoom = 12;
    private boolean downloading = false;

    private LinearLayout optLight, optMedium, optFull;
    private Button btnDownload, btnSkip, btnCancel;
    private ProgressBar progress;
    private TextView tvProgress, tvDeviceHint;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_tile_download);

        Typeface tf = getAppTypeface(this);
        applyFontDeep(findViewById(android.R.id.content));

        optLight = (LinearLayout) findViewById(R.id.opt_light);
        optMedium = (LinearLayout) findViewById(R.id.opt_medium);
        optFull = (LinearLayout) findViewById(R.id.opt_full);
        btnDownload = (Button) findViewById(R.id.btn_download);
        btnSkip = (Button) findViewById(R.id.btn_skip);
        btnCancel = (Button) findViewById(R.id.btn_cancel);
        progress = (ProgressBar) findViewById(R.id.progress);
        tvProgress = (TextView) findViewById(R.id.tv_progress);
        tvDeviceHint = (TextView) findViewById(R.id.tv_device_hint);

        
        int rec = DeviceCapabilities.recommendZoomMax(this);
        String recText = DeviceCapabilities.recommendDescription(this);
        tvDeviceHint.setText("توصیه: " + recText);

        if (rec == 12) {
            ((TextView) findViewById(R.id.tv_opt_light_rec)).setText("★ توصیه شده برای این گوشی");
        } else if (rec == 13) {
            ((TextView) findViewById(R.id.tv_opt_medium_rec)).setText("★ توصیه شده برای این گوشی");
        } else {
            ((TextView) findViewById(R.id.tv_opt_full_rec)).setText("★ توصیه شده برای این گوشی");
        }

        selectedZoom = rec;
        updateSelection();

        optLight.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (!downloading) { selectedZoom = 12; updateSelection(); } }
        });
        optMedium.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (!downloading) { selectedZoom = 13; updateSelection(); } }
        });
        optFull.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (!downloading) { selectedZoom = 14; updateSelection(); } }
        });

        if (!NetworkCapability.canUseOnlineDownload()) {
            btnDownload.setEnabled(false);
            btnDownload.setText("دانلود آنلاین در این دستگاه ممکن نیست");
            btnDownload.setTextColor(0xFF9E9E9E);
            btnSkip.setText("ادامه با نقشه آفلاین");
            btnSkip.setVisibility(View.VISIBLE);
            tvDeviceHint.setText(NetworkCapability.getUnavailableReason());
            tvDeviceHint.setTextColor(0xFFB71C1C);
        }

        btnDownload.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startDownload(); }
        });

        btnSkip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BitHexTransitApp.getInstance().getSharedPrefs().setTilesDownloaded(true);
                goMain();
            }
        });

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                TileDownloadService.cancel();
            }
        });
    }

    private void updateSelection() {
        optLight.setBackgroundColor(selectedZoom == 12 ? 0xFFE8F5E9 : 0xFFFFFFFF);
        optMedium.setBackgroundColor(selectedZoom == 13 ? 0xFFE8F5E9 : 0xFFFFFFFF);
        optFull.setBackgroundColor(selectedZoom == 14 ? 0xFFE8F5E9 : 0xFFFFFFFF);
    }

    private void startDownload() {
        downloading = true;
        btnDownload.setVisibility(View.GONE);
        btnSkip.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        tvProgress.setVisibility(View.VISIBLE);
        btnCancel.setVisibility(View.VISIBLE);
        optLight.setEnabled(false);
        optMedium.setEnabled(false);
        optFull.setEnabled(false);

        TileDownloadService.download(this, 10, selectedZoom, new TileDownloadService.Callback() {
            @Override public void onProgress(final int done, final int total, final int failed) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        progress.setMax(total);
                        progress.setProgress(done);
                        tvProgress.setText(PersianDigits.toPersian(done) + " از " + PersianDigits.toPersian(total)
                            + " کاشی — ناموفق: " + PersianDigits.toPersian(failed));
                    }
                });
            }

            @Override public void onDone(final int done, final int failed, final boolean cancelled) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        downloading = false;
                        if (cancelled) {
                            Toast.makeText(TileDownloadActivity.this, "لغو شد", Toast.LENGTH_SHORT).show();
                            resetUi();
                            return;
                        }
                        if (done < 10) {
                            Toast.makeText(TileDownloadActivity.this,
                                "دانلود ناموفق. احتمالاً به خاطر TLS 1.2 در این دستگاه.",
                                Toast.LENGTH_LONG).show();
                            resetUi();
                            return;
                        }
                        SharedPrefs prefs = BitHexTransitApp.getInstance().getSharedPrefs();
                        prefs.setTilesDownloaded(true);
                        prefs.setTileZoomMax(selectedZoom);
                        Toast.makeText(TileDownloadActivity.this,
                            "دانلود کامل: " + PersianDigits.toPersian(done) + " کاشی", Toast.LENGTH_LONG).show();
                        goMain();
                    }
                });
            }

            @Override public void onError(final String message, final Throwable t) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        downloading = false;
                        Toast.makeText(TileDownloadActivity.this,
                            "خطا: " + message, Toast.LENGTH_LONG).show();
                        resetUi();
                    }
                });
            }
        });
    }

    private void resetUi() {
        btnDownload.setVisibility(View.VISIBLE);
        btnSkip.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
        tvProgress.setVisibility(View.GONE);
        btnCancel.setVisibility(View.GONE);
        optLight.setEnabled(true);
        optMedium.setEnabled(true);
        optFull.setEnabled(true);
    }

    private void goMain() {
        startActivity(new Intent(TileDownloadActivity.this, MainActivity.class));
        finish();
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
