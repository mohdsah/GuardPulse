package com.guardpulse.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.drawerlayout.widget.DrawerLayout;
import android.graphics.Bitmap;
import android.provider.MediaStore;
import androidx.core.content.FileProvider;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity implements LocationListener {
    SharedPreferences sp;
    DrawerLayout drawer;
    TextView tvClock, tvDate, tvGps, tvNext, tvLog, tvShift, tvStatus, tvSound, bPagi, bMalam, bR1, bR2,
            tvGreet, tvWho, tvMeta, tvDuty, tvCountdown, tvSeq, tvRondaState, btnAck, btnIn, btnOut;
    ImageView ivAvatar;
    Location loc;
    final Handler h = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("gp", 0);
        if (!sp.getBoolean("loggedin", false)) { startActivity(new Intent(this, LoginActivity.class)); finish(); return; }
        setContentView(R.layout.activity_main);
        drawer = findViewById(R.id.drawer);
        tvClock = f(R.id.tvClock); tvDate = f(R.id.tvDate); tvGps = f(R.id.tvGps); tvNext = f(R.id.tvNext);
        tvLog = f(R.id.tvLog); tvShift = f(R.id.tvShift); tvStatus = f(R.id.tvStatus); tvSound = f(R.id.tvSound);
        tvGreet = f(R.id.tvGreet); tvWho = f(R.id.tvWho); tvMeta = f(R.id.tvMeta); tvDuty = f(R.id.tvDuty);
        tvCountdown = f(R.id.tvCountdown); tvSeq = f(R.id.tvSeq); tvRondaState = f(R.id.tvRondaState); btnAck = f(R.id.btnAck);
        btnIn = f(R.id.btnIn); btnOut = f(R.id.btnOut); ivAvatar = (ImageView) findViewById(R.id.ivAvatar);
        ivAvatar.setClipToOutline(true);
        ((ImageView) findViewById(R.id.dLogo)).setClipToOutline(false);
        bPagi = f(R.id.btnPagi); bMalam = f(R.id.btnMalam); bR1 = f(R.id.btnR1); bR2 = f(R.id.btnR2);

        f(R.id.btnMenu).setOnClickListener(v -> drawer.openDrawer(Gravity.START));
        bPagi.setOnClickListener(v -> { sp.edit().putString("shift", "Pagi").apply(); refresh(); Ronda.scheduleNext(this); });
        bMalam.setOnClickListener(v -> { sp.edit().putString("shift", "Malam").apply(); refresh(); Ronda.scheduleNext(this); });
        bR1.setOnClickListener(v -> pickRonda(1));
        bR2.setOnClickListener(v -> pickRonda(2));
        btnIn.setOnClickListener(v -> punch(true));
        btnOut.setOnClickListener(v -> punch(false));
        btnAck.setOnClickListener(v -> ackRonda());
        View.OnClickListener openReport = v -> { drawer.closeDrawers(); startActivity(new Intent(this, ReportActivity.class)); };
        f(R.id.btnReport).setOnClickListener(openReport); f(R.id.dReport).setOnClickListener(openReport);
        f(R.id.btnShare).setOnClickListener(v -> share());
        f(R.id.btnPickSound).setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("audio/*"), 9));
        f(R.id.btnTestSound).setOnClickListener(v -> testSound());

        View.OnClickListener openProfile = v -> { drawer.closeDrawers(); startActivity(new Intent(this, ProfileActivity.class)); };
        f(R.id.dEditProfile).setOnClickListener(openProfile); f(R.id.dName).setOnClickListener(openProfile); findViewById(R.id.dLogo).setOnClickListener(openProfile);
        styleBtn(f(R.id.dEditProfile));
        f(R.id.dUpdate).setOnClickListener(v -> UpdateChecker.check(this, false));
        f(R.id.dTestRonda).setOnClickListener(v -> { testRonda(); drawer.closeDrawers(); });
        f(R.id.dAlarmPerm).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            else Toast.makeText(this, "Tidak perlu pada Android ini", Toast.LENGTH_SHORT).show();
        });
        View.OnClickListener openGallery = v -> { drawer.closeDrawers(); startActivity(new Intent(this, GalleryActivity.class)); };
        f(R.id.btnGallery).setOnClickListener(openGallery); f(R.id.dGallery).setOnClickListener(openGallery);
        f(R.id.dStopSound).setOnClickListener(v -> { AlarmSoundService.stop(this); Toast.makeText(this, "Bunyi alarm dihentikan", Toast.LENGTH_SHORT).show(); });
        f(R.id.dPopupPerm).setOnClickListener(v -> {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent())
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
            else {
                Toast.makeText(this, "Popup dibenarkan. Pastikan notifikasi GuardPulse dihidupkan.", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            }
        });
        f(R.id.dBattery).setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        f(R.id.dLogout).setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Log keluar?")
                .setPositiveButton("Ya", (d, w) -> { sp.edit().putBoolean("loggedin", false).putBoolean("onduty", false).apply(); startActivity(new Intent(this, LoginActivity.class)); finish(); })
                .setNegativeButton("Batal", null).show());
        f(R.id.dExit).setOnClickListener(v -> finishAffinity());
        for (int id : new int[]{R.id.btnPickSound, R.id.btnTestSound, R.id.btnShare, R.id.btnReport, R.id.dReport, R.id.dPopupPerm, R.id.dStopSound, R.id.btnGallery, R.id.dGallery}) styleBtn(f(id));
        for (int id : new int[]{R.id.dUpdate, R.id.dTestRonda, R.id.dAlarmPerm, R.id.dBattery, R.id.dLogout, R.id.dExit}) styleBtn(f(id));
        f(R.id.dBattery).setBackgroundResource(R.drawable.btn_out); f(R.id.dBattery).setPadding(0,0,0,0);
        ((TextView) f(R.id.dBattery)).setTextColor(0xFFFFFFFF);

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        else requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        refresh(); Ronda.scheduleNext(this); tick();
        long nowMs = System.currentTimeMillis();
        if (nowMs - sp.getLong("upd_last", 0) > 12L * 3600 * 1000) { sp.edit().putLong("upd_last", nowMs).apply(); UpdateChecker.check(this, true); }
        handleDuty(getIntent());
        if (getIntent().getBooleanExtra("welcome", false))
            Toast.makeText(this, "Selamat datang, " + sp.getString("name", "") + " 👋", Toast.LENGTH_LONG).show();
    }

    TextView f(int id) { return findViewById(id); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); handleDuty(i); }

    /** Dibuka daripada popup/notifikasi: terus ke kamera Masuk Kerja / Pulang Kerja. */
    void handleDuty(Intent i) {
        if (i == null) return;
        if (i.getBooleanExtra("do_out", false)) { i.removeExtra("do_out"); punch(false); }
        else if (i.getBooleanExtra("do_in", false)) { i.removeExtra("do_in"); punch(true); }
    }
    void styleBtn(TextView t) { t.setBackgroundResource(R.drawable.pill_off); t.setTextColor(0xFF9FE8B4); }

    @Override protected void onResume() { super.onResume(); startGps(); if (tvClock != null) { refresh(); Ronda.scheduleNext(this); } }
    @Override protected void onPause() { super.onPause(); ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { startGps(); }

    void startGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        try {
            // Update setiap 8 saat, minimum 5 meter — lebih mesra bateri
            ((LocationManager) getSystemService(LOCATION_SERVICE))
                    .requestLocationUpdates(LocationManager.GPS_PROVIDER, 8000, 5, this);
        } catch (Exception e) { }
    }

    void style(TextView t, boolean on) {
        t.setBackgroundResource(on ? R.drawable.pill_on : R.drawable.pill_off);
        t.setTextColor(on ? 0xFF04210F : 0xFF9FE8B4);
    }

    String pkTag() { return " • PK" + sp.getInt("ronda", 1); }
    boolean isTetap() { return "Tetap".equals(sp.getString("pk", "Buffer")); }

    String pendingRaw;

    void punch(boolean in) {
        boolean on = sp.getBoolean("onduty", false);
        if (in && on) { Toast.makeText(this, "Anda sudah masuk kerja", Toast.LENGTH_SHORT).show(); return; }
        if (!in && !on) { Toast.makeText(this, "Anda belum masuk kerja", Toast.LENGTH_SHORT).show(); return; }
        File raw = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "raw_" + System.currentTimeMillis() + ".jpg");
        pendingRaw = raw.getAbsolutePath();
        sp.edit().putString("pend", in ? "in" : "out").putString("pendraw", pendingRaw).apply();
        try {
            startActivityForResult(new Intent(this, CameraActivity.class).putExtra("out", pendingRaw), 10);
        } catch (Exception e) { startSystemCamera(in, raw); }
    }

    /** Kamera sistem (cadangan jika kamera dalam app tidak berfungsi). Ikut pilihan depan/belakang. */
    void startSystemCamera(boolean in, File raw) {
        try {
            boolean back = sp.getBoolean("cam_back", false);
            Uri u = FileProvider.getUriForFile(this, "com.guardpulse.app.fileprovider", raw);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, u)
                    .putExtra("android.intent.extras.CAMERA_FACING", back ? 0 : 1).putExtra("android.intent.extras.LENS_FACING_FRONT", back ? 0 : 1)
                    .putExtra("android.intent.extra.USE_FRONT_CAMERA", !back)
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, 10);
        } catch (Exception e) {
            Toast.makeText(this, "Kamera tidak dapat dibuka. Direkod tanpa gambar.", Toast.LENGTH_LONG).show();
            record(in, null);
        }
    }
        void finishPhoto(boolean in) {
        final String raw = sp.getString("pendraw", null);
        if (raw == null) return;
        final Date now = new Date();
        final boolean ok = loc != null;
        final String shift = sp.getString("shift", "Malam"); final int r = sp.getInt("ronda", 1);
        final String[] lines = {
            "📍  " + sp.getString("site", "-"),
            "👤  " + sp.getString("name", "-") + "  (ID: " + sp.getString("id", "-") + ")",
            "🏢  " + sp.getString("unit", "-"),
            "🧭  " + (ok ? String.format(Locale.US, "%.2f°N %.2f°E", loc.getLatitude(), loc.getLongitude()) : "Tiada lokasi GPS"),
            "🚨  Status PK: " + sp.getString("pk", "Buffer"),
            (in ? "☑  Masuk Kerja" : "☑  Pulang Kerja") + " • " + shift + pkTag() + " • Rondan " + r + " • " + Ronda.range(shift, r)
        };
        Toast.makeText(this, "Memproses gambar...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                Bitmap bm = PhotoStamp.stamp(this, raw, lines, now, ok);
                File out = new File(GalleryActivity.photoDir(this), "GP_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now) + (in ? "_MASUK" : "_PULANG") + ".jpg");
                FileOutputStream fo = new FileOutputStream(out); bm.compress(Bitmap.CompressFormat.JPEG, 90, fo); fo.close();
                new File(raw).delete();
                saveToGallery(out);
                runOnUiThread(() -> record(in, out.getAbsolutePath()));
            } catch (Exception e) {
                runOnUiThread(() -> { Toast.makeText(this, "Gagal cap gambar: " + e.getMessage(), Toast.LENGTH_LONG).show(); record(in, null); });
            }
        }).start();
    }

    void saveToGallery(File f) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, f.getName()); cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GuardPulse");
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                OutputStream os = getContentResolver().openOutputStream(u);
                FileInputStream fi = new FileInputStream(f); byte[] buf = new byte[8192]; int n;
                while ((n = fi.read(buf)) > 0) os.write(buf, 0, n);
                fi.close(); os.close();
            }
        } catch (Exception e) { }
    }

    void share() {
        String msg = "GuardPulse\nNama: " + sp.getString("name", "-") + "\nTempat: " + sp.getString("site", "-") + "\nShift: " + sp.getString("shift", "Malam")
                + " / Rondan " + sp.getInt("ronda", 1) + "\n" + sp.getString("last", "Belum ada rekod.");
        if (loc != null) msg += "\nhttps://maps.google.com/?q=" + loc.getLatitude() + "," + loc.getLongitude();
        Intent i = new Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, msg).setPackage("com.whatsapp");
        String ph = sp.getString("photo", null);
        if (ph != null && new File(ph).exists()) {
            i.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(this, "com.guardpulse.app.fileprovider", new File(ph)))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else i.setType("text/plain");
        try { startActivity(i); } catch (Exception e) { i.setPackage(null); startActivity(Intent.createChooser(i, "Hantar")); }
    }

    @Override protected void onActivityResult(int rq, int rs, Intent d) {
        if (rq == 10) {
            boolean in = "in".equals(sp.getString("pend", "in"));
            if (rs == RESULT_OK) finishPhoto(in);
            else if (rs == RESULT_FIRST_USER) startSystemCamera(in, new File(sp.getString("pendraw", "")));
            else Toast.makeText(this, "Gambar dibatalkan, tiada rekod dibuat.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (rq == 9 && rs == RESULT_OK && d != null && d.getData() != null) {
            try { getContentResolver().takePersistableUriPermission(d.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (Exception e) { }
            sp.edit().putString("sound", d.getData().toString()).apply(); refresh();
        }
    }


    @Override public void onLocationChanged(Location l) {
        loc = l;
        String ll = String.format(Locale.US, "%.5f, %.5f", l.getLatitude(), l.getLongitude());
        sp.edit().putString("lastll", ll).apply();
        tvGps.setText("📍  Lokasi disahkan  " + ll + "  (±" + Math.round(l.getAccuracy()) + " m)");
        tvGps.setTextColor(0xFF39FF6A);
    }

    void tick() {
        Date d = new Date();
        tvClock.setText(new SimpleDateFormat("hh:mm a", Locale.US).format(d));
        tvDate.setText(new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("ms", "MY")).format(d));
        updateRonda();
        h.postDelayed(this::tick, 1000);
    }

    String greeting() {
        int hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return hr < 5 ? "Selamat malam" : hr < 12 ? "Selamat pagi" : hr < 15 ? "Selamat tengah hari" : hr < 19 ? "Selamat petang" : "Selamat malam";
    }

    void updateRonda() {
        tvGreet.setText("👋  Selamat datang  •  " + greeting());
        long now = System.currentTimeMillis();
        long ns = Ronda.nextSlot(this);
        if (ns > 0) {
            long diff = ns - now; long m = diff / 60000, sec = (diff / 1000) % 60;
            tvNext.setText(Ronda.fmt(ns));
            tvCountdown.setText(m >= 60 ? "Dalam " + (m / 60) + " jam " + (m % 60) + " min" : "Dalam " + m + " min " + String.format(Locale.US, "%02d", sec) + " saat");
            tvSeq.setText("🔔 " + Ronda.fmt(ns - 10 * Ronda.MIN) + " bersedia (senyap)\n🔊 " + Ronda.fmt(ns) + " bunyi 1 kali\n⏰ " + Ronda.fmt(ns + 5 * Ronda.MIN) + " bunyi setiap 5 minit sehingga ditanda selesai (maks. 1 jam)");
        } else { tvNext.setText("--"); tvCountdown.setText(""); tvSeq.setText(""); }

        long cur = Ronda.currentSlot(this), ack = sp.getLong("ackslot", 0);
        boolean canAck = false;
        if (cur == 0) { tvRondaState.setText("Tiada ronda aktif sekarang"); tvRondaState.setTextColor(0xFF7F9A88); }
        else if (cur == ack) {
            tvRondaState.setText("✔  Ronda " + Ronda.fmt(cur) + " selesai pada " + Ronda.fmt(sp.getLong("ackat", cur)));
            tvRondaState.setTextColor(0xFF39FF6A);
        } else {
            tvRondaState.setText("⏳  Ronda " + Ronda.fmt(cur) + " sedang berjalan - belum ditanda selesai");
            tvRondaState.setTextColor(0xFFFFB300); canAck = true;
        }
        btnAck.setAlpha(canAck ? 1f : 0.35f);
    }

    void ackRonda() {
        long cur = Ronda.currentSlot(this);
        if (cur == 0) { Toast.makeText(this, "Belum masa ronda", Toast.LENGTH_SHORT).show(); return; }
        if (cur == sp.getLong("ackslot", 0)) { Toast.makeText(this, "Ronda ini sudah ditanda selesai", Toast.LENGTH_SHORT).show(); return; }
        Ronda.ack(this, cur);
        refresh();
        Toast.makeText(this, "Ronda " + Ronda.fmt(cur) + " selesai. Peringatan dihentikan.", Toast.LENGTH_SHORT).show();
    }

    void pickRonda(int r) {
        if (isTetap()) { Toast.makeText(this, "PK Tetap: ikut unit PK anda (" + sp.getString("pkgroup", "") + ")", Toast.LENGTH_SHORT).show(); return; }
        sp.edit().putInt("ronda", r).apply(); refresh(); Ronda.scheduleNext(this);
    }

    void refresh() {
        if (isTetap()) { String pg = Ronda.normPk(sp.getString("pkgroup", "")); if (pg != null) sp.edit().putInt("ronda", pg.equals("PK1") ? 1 : 2).apply(); }
        String s = sp.getString("shift", "Malam"); int r = sp.getInt("ronda", 1);
        style(bPagi, s.equals("Pagi")); style(bMalam, s.equals("Malam")); style(bR1, r == 1); style(bR2, r == 2);
        tvShift.setText("🕑  " + s + pkTag() + " • Duty " + Ronda.dutyRange(s) + "\n⏰  Ronda " + r + ": " + Ronda.times(s, r));
        boolean on = sp.getBoolean("onduty", false);
        tvStatus.setText(on ? "🟢 Sedang bertugas" : "⚪ Belum masuk kerja");
        tvDuty.setText(on ? "● BERTUGAS" : "○ TIDAK BERTUGAS");
        tvDuty.setTextColor(on ? 0xFF39FF6A : 0xFF7F9A88);
        btnIn.setAlpha(on ? 0.35f : 1f); btnOut.setAlpha(on ? 1f : 0.35f);
        String[] lg = sp.getString("log", "").split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lg.length && i < 6; i++) if (!lg[i].isEmpty()) sb.append(sb.length() > 0 ? "\n" : "").append(lg[i]);
        tvLog.setText(sb.length() == 0 ? "Belum ada rekod." : sb.toString());

        String nm = sp.getString("name", "Nama Pengawal");
        boolean tt = "Tetap".equals(sp.getString("pk", "Buffer"));
        tvWho.setText(nm);
        tvMeta.setText((tt ? "PK TETAP" : "BUFFER") + " • " + sp.getString("id", "-") + (tt ? " • " + sp.getString("pkgroup", "") : "") + "\n" + sp.getString("site", ""));
        String av = sp.getString("avatar", null);
        boolean hasAv = av != null && new File(av).exists();
        android.graphics.Bitmap bmp = hasAv ? android.graphics.BitmapFactory.decodeFile(av) : null;
        if (bmp != null) { ivAvatar.setImageBitmap(bmp); ((ImageView) findViewById(R.id.dLogo)).setImageBitmap(bmp); }
        else { ivAvatar.setImageResource(R.drawable.logo); ((ImageView) findViewById(R.id.dLogo)).setImageResource(R.drawable.logo); }

        ((TextView) f(R.id.dName)).setText(nm);
        ((TextView) f(R.id.dSite)).setText(sp.getString("site", "Lokasi tugas"));
        ((TextView) f(R.id.dUnit)).setText(sp.getString("unit", ""));
        ((TextView) f(R.id.dRole)).setText("🚨 Status PK: " + (tt ? "Tetap" : "Buffer") + "  •  ID: " + sp.getString("id", "-"));
        ((TextView) f(R.id.dJadual)).setText(tt ? "Unit PK: " + sp.getString("pkgroup", "-") : "");
        tvSound.setText("Bunyi: " + (sp.getString("sound", null) == null ? "Default (tet tet tet)" : "Pilihan sendiri"));
        updateRonda();
    }

    void testRonda() {
        Ronda.scheduleTest(this, 10000);
        Toast.makeText(this, "Penggera ujian dalam 10 saat", Toast.LENGTH_SHORT).show();
    }

    void testSound() { Ronda.play(this, 6000, null); }

    void record(boolean in, String photo) {
        String what = in ? "MASUK KERJA" : "PULANG KERJA";
        String line = what + "  " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date())
                + (loc != null ? String.format(Locale.US, "  (%.5f, %.5f)", loc.getLatitude(), loc.getLongitude()) : "  (tiada GPS)");
        Ronda.addLog(sp, line);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(in ? 5 : 4);
        SharedPreferences.Editor ed = sp.edit().putBoolean("onduty", in);
        if (photo != null) ed.putString("photo", photo);
        ed.apply();
        refresh();
        Toast.makeText(this, what + " direkod", Toast.LENGTH_SHORT).show();
    }

    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
}
