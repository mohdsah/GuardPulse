package com.guardpulse.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

public class AboutActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        String ver;
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            ver = BuildConfig.VERSION_NAME;
        }

        TextView tvVer = findViewById(R.id.aboutVersion);
        if (tvVer != null) tvVer.setText("Versi " + ver + " (" + BuildConfig.VERSION_CODE + ")");

        findViewById(R.id.aboutBack).setOnClickListener(v -> finish());

        findViewById(R.id.aboutGithub).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/mohdsah/GuardPulse")));
            } catch (Exception e) {
                Toast.makeText(this, "Tidak dapat buka GitHub", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.aboutUpdate).setOnClickListener(v -> {
            if (BuildConfig.SELF_UPDATE) {
                UpdateChecker.check(this, false);
            } else {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=" + getPackageName())));
                } catch (Exception e) {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=" + getPackageName())));
                }
            }
        });
    }
}
