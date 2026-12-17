package com.guardpulse.app;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

/** Popup skrin penuh: masa ronda, ronda belum selesai, masuk kerja dan pulang kerja (juga di skrin kunci). */
public class RondaPopupActivity extends Activity {
    TextView icon, title, time, msg, primary, close;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        setContentView(R.layout.activity_popup);
        icon = (TextView) findViewById(R.id.pIcon); title = (TextView) findViewById(R.id.pTitle); time = (TextView) findViewById(R.id.pTime);
        msg = (TextView) findViewById(R.id.pMsg); primary = (TextView) findViewById(R.id.pPrimary); close = (TextView) findViewById(R.id.pClose);
        close.setBackgroundResource(R.drawable.pill_off); close.setTextColor(0xFF9FE8B4);
        ImageView ph = (ImageView) findViewById(R.id.pPhoto);
        final float rad = 16 * getResources().getDisplayMetrics().density;
        ph.setClipToOutline(true);
        ph.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); }
        });
        bind(getIntent());
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); bind(i); }

    void openMain(String extra, int notifId) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(notifId);
        startActivity(new Intent(this, MainActivity.class).putExtra(extra, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    void bind(Intent in) {
        String type = in.getStringExtra("type"); if (type == null) type = "RING";
        final long slot = in.getLongExtra("slot", 0);
        time.setText(new SimpleDateFormat("hh:mm a", Locale.US).format(new Date()));
        close.setText("TUTUP");
        close.setOnClickListener(v -> finish());
        if (type.equals("BALIK")) {
            icon.setText("\ud83c\udfe0"); title.setText("MASA PULANG KERJA");
            msg.setText("Shift anda sudah tamat.\nJangan lupa tekan PULANG KERJA dan ambil gambar.");
            primary.setText("\ud83c\udfe0  PULANG KERJA");
            primary.setOnClickListener(v -> { if (slot > 0) Ronda.ackBalik(this, slot); openMain("do_out", 4); });
            close.setOnClickListener(v -> { if (slot > 0) Ronda.ackBalik(this, slot); finish(); });
        } else if (type.equals("MASUK")) {
            icon.setText("\ud83d\udfe2"); title.setText("MASA MASUK KERJA");
            msg.setText("Hampir waktu mula duty.\nTekan MASUK KERJA dan ambil gambar.");
            primary.setText("\ud83d\udfe2  MASUK KERJA");
            primary.setOnClickListener(v -> { if (slot > 0) Ronda.ackMasuk(this, slot); openMain("do_in", 5); });
            close.setOnClickListener(v -> { if (slot > 0) Ronda.ackMasuk(this, slot); finish(); });
        } else {
            boolean start = type.equals("START");
            close.setText("\ud83d\udd07  DIAMKAN BUNYI");
            close.setOnClickListener(v -> { AlarmSoundService.stop(this); finish(); });
            icon.setText(start ? "\ud83d\udd14" : "\u23f0");
            title.setText(start ? "MASA RONDA SEKARANG" : "RONDA BELUM SELESAI");
            if (slot > 0) {
                msg.setText("Ronda " + Ronda.fmt(slot) + (start ? " bermula.\nSila mulakan rondaan." : " belum ditanda selesai.\nBuat rondaan dan tekan SELESAI."));
                primary.setText("\u2714  TANDA RONDA SELESAI");
                primary.setOnClickListener(v -> { Ronda.ack(this, slot); Toast.makeText(this, "Ronda " + Ronda.fmt(slot) + " selesai", Toast.LENGTH_SHORT).show(); finish(); });
            } else {
                msg.setText("Ini ujian popup ronda.");
                primary.setText("OK");
                primary.setOnClickListener(v -> finish());
            }
        }
    }
}
