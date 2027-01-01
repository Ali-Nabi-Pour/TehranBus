package com.bithextransit.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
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

public class RegistrationActivity extends Activity {

    private EditText etMobileNumber;
    private Button btnSendCode;
    private TextView tvLoginInstead;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_registration);

        etMobileNumber = findViewById(R.id.et_mobile_number);
        btnSendCode = findViewById(R.id.btn_send_code);
        tvLoginInstead = findViewById(R.id.tv_login_instead);

        btnSendCode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String mobile = etMobileNumber.getText().toString().trim();
                if (TextUtils.isEmpty(mobile)) {
                    Toast.makeText(RegistrationActivity.this, "لطفا شماره موبایل را وارد کنید", Toast.LENGTH_SHORT).show();
                    return;
                }
                new SendVerificationCodeTask().execute(mobile);
            }
        });

        tvLoginInstead.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(RegistrationActivity.this, MainActivity.class));
                finish();
            }
        });
    }

    private class SendVerificationCodeTask extends AsyncTask<String, Void, String> {
        private ProgressDialog dialog;

        @Override
        protected void onPreExecute() {
            dialog = ProgressDialog.show(RegistrationActivity.this, null, "در حال ارسال کد...", true, false);
        }

        @Override
        protected String doInBackground(String... params) {
            String mobile = params[0];
            try {
                Map<String, Object> body = new HashMap<>();
                body.put("mobileNumber", mobile);
                String json = new org.json.JSONObject(body).toString();

                final String[] result = new String[1];
                final Exception[] error = new Exception[1];

                com.bithextransit.data.network.ApiClient.post(
                    "VerificationRequest",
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
                    String message = obj.optString("message", "کد تاییدیه ارسال شد");
                    Toast.makeText(RegistrationActivity.this, message, Toast.LENGTH_LONG).show();

                    SharedPrefs prefs = BitHexTransitApp.getInstance().getSharedPrefs();
                    prefs.setMobileNumber(etMobileNumber.getText().toString().trim());

                    Intent intent = new Intent(RegistrationActivity.this, VerificationActivity.class);
                    intent.putExtra("mobile", etMobileNumber.getText().toString().trim());
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(RegistrationActivity.this, "خطا در ارسال کد", Toast.LENGTH_SHORT).show();
                }
            } else {
                showErrorDialog("خطا در برقراری ارتباط. لطفا دوباره تلاش کنید.");
            }
        }
    }

    private void showErrorDialog(String message) {
        new AlertDialog.Builder(this)
            .setMessage(message)
            .setPositiveButton("باشه", null)
            .show();
    }
}
