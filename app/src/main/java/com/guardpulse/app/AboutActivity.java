package com.guardpulse.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

/** Skrin "Tentang Aplikasi" / pembangun. Tukar nilai di bawah untuk kemas kini maklumat. */
public class AboutActivity extends Activity {
    static final String DEV_NAME = "PelituN";
    static final String GITHUB = "https://github.com/mohdsah/GuardPulse";
    static final String ISSUES = "https://github.com/mohdsah/GuardPulse/issues";
    static final String PRIVACY = "https://mohdsah.github.io/GuardPulse/privacy.html";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_about);
        ((TextView) findViewById(R.id.abVersion)).setText("Versi " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")");
        ((TextView) findViewById(R.id.abDev)).setText(DEV_NAME);
        findViewById(R.id.abBack).setOnClickListener(v -> finish());
        TextView gh = (TextView) findViewById(R.id.abGithub), pv = (TextView) findViewById(R.id.abPrivacy);
        for (TextView t : new TextView[]{gh, pv}) { t.setBackgroundResource(R.drawable.pill_off); t.setTextColor(0xFF9FE8B4); }
        gh.setOnClickListener(v -> open(ISSUES));
        pv.setOnClickListener(v -> open(PRIVACY));
    }

    void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { Toast.makeText(this, "Tiada pelayar web", Toast.LENGTH_SHORT).show(); }
    }
}
