package com.bithextransit.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.bithextransit.R;
import com.bithextransit.BitHexTransitApp;
import com.bithextransit.data.prefs.SharedPrefs;

public class ProfileActivity extends Activity {

    private EditText etFirstName;
    private EditText etLastName;
    private Button btnSave;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.activity_profile);

        etFirstName = findViewById(R.id.et_first_name);
        etLastName = findViewById(R.id.et_last_name);
        btnSave = findViewById(R.id.btn_save);

        SharedPrefs prefs = BitHexTransitApp.getInstance().getSharedPrefs();
        etFirstName.setText(prefs.getFirstName() != null ? prefs.getFirstName() : "");
        etLastName.setText(prefs.getLastName() != null ? prefs.getLastName() : "");

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setFirstName(etFirstName.getText().toString().trim());
                prefs.setLastName(etLastName.getText().toString().trim());
                Toast.makeText(ProfileActivity.this, "اطلاعات ذخیره شد", Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        TextView tvBack = findViewById(R.id.tv_back);
        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }
}
