package com.bithextransit.ui;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.bithextransit.R;
import com.bithextransit.BitHexTransitApp;
import com.bithextransit.data.prefs.SharedPrefs;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

public class VerificationActivity extends Activity {

    private EditText etCode;
    private Button btnVerify;
    private TextView tvResend;
    private String mobile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_verification);

        mobile = getIntent().getStringExtra("mobile");

        etCode = findViewById(R.id.et_verification_code);
        btnVerify = findViewById(R.id.btn_verify);
        tvResend = findViewById(R.id.tv_resend);

        btnVerify.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String code = etCode.getText().toString().trim();
                if (TextUtils.isEmpty(code)) {
                    Toast.makeText(VerificationActivity.this, "لطفا کد تاییدیه را وارد کنید", Toast.LENGTH_SHORT).show();
                    return;
                }
                new VerifyCodeTask().execute(code);
            }
        });

        tvResend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(VerificationActivity.this, "کد دوباره ارسال شد", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private class VerifyCodeTask extends AsyncTask<String, Void, String> {
        private ProgressDialog dialog;

        @Override
        protected void onPreExecute() {
            dialog = ProgressDialog.show(VerificationActivity.this, null, "در حال تایید...", true, false);
        }

        @Override
        protected String doInBackground(String... params) {
            String code = params[0];
            try {
                Map<String, Object> body = new HashMap<>();
                body.put("mobileNumber", mobile);
                body.put("verificationCode", code);
                String json = new org.json.JSONObject(body).toString();

                final String[] result = new String[1];
                final Exception[] error = new Exception[1];

                com.bithextransit.data.network.ApiClient.post(
                    "VerificationCode",
                    null,
                    json,
                    new com.bithextransit.data.network.ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(String response) {
                            result[0] = response;
                        }
                        @Override
                        public void onError(Exception e) {
                            error[0] = e;
                        }
                    },
                    true
                );

                int waited = 0;
                while (result[0] == null && error[0] == null && waited < 100) {
                    try { Thread.sleep(100); } catch (InterruptedException ie) {}
                    waited++;
                }

                if (error[0] != null) throw error[0];
                return result[0];
            } catch (Exception e) {
                return null;
            }
        }

        @Override
        protected void onPostExecute(String response) {
            dialog.dismiss();
            if (response != null) {
                try {
                    JSONObject obj = new JSONObject(response);
                    String token = obj.optString("token", null);
                    String userId = obj.optString("userId", null);

                    if (token != null) {
                        SharedPrefs prefs = BitHexTransitApp.getInstance().getSharedPrefs();
                        prefs.setToken(token);
                        prefs.setUserId(userId);
                        prefs.setNotFirstOpen(true);

                        Toast.makeText(VerificationActivity.this, "ثبت‌نام با موفقیت انجام شد", Toast.LENGTH_SHORT).show();
                        startActivity(new Intent(VerificationActivity.this, MainActivity.class));
                        finish();
                    } else {
                        Toast.makeText(VerificationActivity.this, "کد تاییدیه نادرست است", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(VerificationActivity.this, "خطا در تایید کد", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(VerificationActivity.this, "خطا در برقراری ارتباط", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
