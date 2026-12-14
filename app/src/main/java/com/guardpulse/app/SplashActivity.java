package com.guardpulse.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

/** Skrin pelancaran: logo + gambar pondok pengawal, kemudian terus ke log masuk / skrin utama. */
public class SplashActivity extends Activity {
    final Handler h = new Handler(Looper.getMainLooper());
    int step = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_splash);
        findViewById(R.id.spBox).animate().alpha(1f).setDuration(900).start();
        final TextView dots = (TextView) findViewById(R.id.spDots);
        final String[] frames = {"●  ○  ○", "○  ●  ○", "○  ○  ●"};
        h.post(new Runnable() { @Override public void run() { dots.setText(frames[step++ % 3]); h.postDelayed(this, 350); } });
        h.postDelayed(() -> {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        }, 2000);
    }

    @Override protected void onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy(); }
}
