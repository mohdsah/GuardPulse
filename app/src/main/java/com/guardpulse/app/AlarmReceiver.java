package com.guardpulse.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.Build;
import android.os.PowerManager;
import java.util.concurrent.atomic.AtomicBoolean;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            Ronda.scheduleNext(c);
            return;
        }

        String type = i.getStringExtra("type");
        if (type == null) type = "TEST";
        long slot = i.getLongExtra("slot", 0);

        if ("ACK".equals(type)) {
            Ronda.ack(c, slot);
            return;
        }
        if ("ACK_BALIK".equals(type)) {
            Ronda.ackBalik(c, slot);
            return;
        }
        if ("ACK_MASUK".equals(type)) {
            Ronda.ackMasuk(c, slot);
            return;
        }
        if ("STOP".equals(type)) {
            AlarmSoundService.stop(c);
            return;
        }

        SharedPreferences sp = Ronda.prefs(c);

        // Jika sudah di-ack, jangan bunyi RING lagi
        if ("RING".equals(type) && slot == sp.getLong("ackslot", 0)) {
            Ronda.scheduleNext(c);
            return;
        }

        boolean test = "TEST".equals(type);
        if (test) type = "RING";

        // Pastikan CPU aktif sebentar supaya notifikasi & bunyi diproses
        try {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            @SuppressWarnings("deprecation")
            PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GuardPulse:RondaAlarm");
            wl.acquire(12000);
        } catch (Exception ignored) {}

        boolean svc = post(c, type, slot);

        if (!test) Ronda.scheduleNext(c);

        final PendingResult pr = goAsync();
        final AtomicBoolean fin = new AtomicBoolean(false);
        Runnable done = () -> {
            if (fin.compareAndSet(false, true)) pr.finish();
        };

        // PREP / MASUK / BALIK — tiada bunyi ronda panjang
        if ("PREP".equals(type) || "BALIK".equals(type) || "MASUK".equals(type)) {
            done.run();
        } else if (svc) {
            // Bunyi berulang dikendalikan oleh AlarmSoundService
            done.run();
        } else {
            Ronda.play(c, "START".equals(type) ? 6000 : 12000, done);
        }
    }

    boolean post(Context c, String type, long slot) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);

        String chId;
        String chName;
        int importance;
        long[] vibPattern;
        boolean silent;

        switch (type) {
            case "PREP":
                chId = "prep";
                chName = "Bersedia ronda (senyap)";
                importance = NotificationManager.IMPORTANCE_DEFAULT;
                vibPattern = null;
                silent = true;
                break;
            case "START":
                chId = "start";
                chName = "Masa ronda (penting)";
                importance = NotificationManager.IMPORTANCE_HIGH;
                vibPattern = new long[]{0, 400, 200, 400, 200, 600};
                silent = false;
                break;
            case "MASUK":
                chId = "masuk";
                chName = "Peringatan masuk kerja";
                importance = NotificationManager.IMPORTANCE_HIGH;
                vibPattern = new long[]{0, 250, 150, 250, 150, 400};
                silent = false;
                break;
            case "BALIK":
                chId = "balik";
                chName = "Peringatan pulang kerja";
                importance = NotificationManager.IMPORTANCE_HIGH;
                vibPattern = new long[]{0, 300, 150, 300, 150, 300};
                silent = false;
                break;
            default: // RING
                chId = "ring";
                chName = "Peringatan ronda berulang";
                importance = NotificationManager.IMPORTANCE_HIGH;
                vibPattern = new long[]{0, 500, 250, 500, 250, 700};
                silent = false;
                break;
        }

        // Saluran _wa: IMPORTANCE_MAX supaya popup naik di atas WhatsApp
        if (!"PREP".equals(type)) {
            chId = chId + "_wa";
            importance = NotificationManager.IMPORTANCE_MAX;
        }

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(chId, chName, importance);
            ch.setDescription("Notifikasi GuardPulse untuk ronda dan shift");
            ch.enableLights(true);
            ch.setLightColor(Color.GREEN);
            ch.setShowBadge(true);
            if (silent || vibPattern == null) {
                ch.enableVibration(false);
                ch.setSound(null, null);
            } else {
                ch.enableVibration(true);
                ch.setVibrationPattern(vibPattern);
                ch.setSound(null, null);
            }
            if ("START".equals(type) || "RING".equals(type)) {
                ch.setBypassDnd(true);
            }
            nm.createNotificationChannel(ch);
        }

        String when = slot > 0 ? Ronda.fmt(slot) : "ujian";
        SharedPreferences spn = Ronda.prefs(c);
        String nama = spn.getString("name", "Khamis le Kasimin");
        String idPk = spn.getString("id", "-");
        String site = spn.getString("site", "");
        String pkStatus = "Tetap".equals(spn.getString("pk", "Buffer")) ? "PK Tetap" : "Buffer";
        int rondaNo = spn.getInt("ronda", 1);
        String who = nama + " (" + idPk + ") • " + pkStatus + " R" + rondaNo;

        String title, text;
        int id;
        int color = 0xFF39FF6A;

        switch (type) {
            case "PREP":
                title = "⏳ Bersedia ronda • " + nama;
                text = who + "\nRonda bermula pukul " + when + ". Sila bersedia."
                        + (site.isEmpty() ? "" : "\n📍 " + site);
                id = 1;
                color = 0xFFFFB300;
                break;
            case "START":
                title = "🔔 MASA RONDA • " + nama;
                text = who + "\nRonda " + when + " bermula sekarang. Sila mulakan rondaan dan tekan SELESAI selepas selesai."
                        + (site.isEmpty() ? "" : "\n📍 " + site);
                id = 2;
                nm.cancel(1);
                break;
            case "MASUK":
                title = "🟢 MASUK KERJA • " + nama;
                text = who + "\nHampir pukul 7:00. Tekan MASUK KERJA + ambil selfie (scan awal dari 6:50 dibenarkan)."
                        + (site.isEmpty() ? "" : "\n📍 " + site);
                id = 5;
                color = 0xFF39FF6A;
                break;
            case "BALIK":
                title = "🏠 PULANG KERJA • " + nama;
                text = who + "\nShift sudah tamat (+5 minit). Jangan lupa tekan PULANG KERJA + ambil selfie."
                        + (site.isEmpty() ? "" : "\n📍 " + site);
                id = 4;
                color = 0xFF4FC3F7;
                break;
            default: // RING
                title = "⚠️ Ronda belum selesai • " + nama;
                text = who + "\nRonda " + when + " masih berjalan. Buat rondaan dan tekan SELESAI."
                        + (site.isEmpty() ? "" : "\n📍 " + site);
                id = 3;
                color = 0xFFFF5252;
                break;
        }

        Intent openIntent = new Intent(c, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(c, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(c, chId);
        } else {
            b = new Notification.Builder(c);
            b.setPriority(Notification.PRIORITY_HIGH);
            if (vibPattern != null) b.setVibrate(vibPattern);
        }

        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(color);

        // Full-screen intent + buka popup di atas WhatsApp / app lain
        if (!"PREP".equals(type)) {
            Intent pu = popupIntent(c, type, slot);
            int rc = "START".equals(type) ? 61 : "MASUK".equals(type) ? 63 : "BALIK".equals(type) ? 64 : 62;
            PendingIntent fs = PendingIntent.getActivity(c, rc, pu, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.setFullScreenIntent(fs, true);
            b.setContentIntent(fs);
            if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_MAX);
            launchPopup(c, type, slot);
        }

        // Action buttons
        if (("START".equals(type) || "RING".equals(type)) && slot > 0) {
            Intent a = new Intent(c, AlarmReceiver.class)
                    .putExtra("type", "ACK")
                    .putExtra("slot", slot);
            PendingIntent api = PendingIntent.getBroadcast(c, 50, a,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, "\u2713 SELESAI RONDA", api).build());
        }

        if ("BALIK".equals(type) && slot > 0) {
            Intent a = new Intent(c, AlarmReceiver.class)
                    .putExtra("type", "ACK_BALIK")
                    .putExtra("slot", slot);
            PendingIntent api = PendingIntent.getBroadcast(c, 51, a,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, "Faham", api).build());
        }

        if ("MASUK".equals(type) && slot > 0) {
            Intent a = new Intent(c, AlarmReceiver.class)
                    .putExtra("type", "ACK_MASUK")
                    .putExtra("slot", slot);
            PendingIntent api = PendingIntent.getBroadcast(c, 52, a,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, "Faham", api).build());
        }

        boolean loud = "START".equals(type) || "RING".equals(type);
        if (loud) {
            Intent st = new Intent(c, AlarmReceiver.class).putExtra("type", "STOP");
            PendingIntent stp = PendingIntent.getBroadcast(c, 53, st, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(new Notification.Action.Builder(null, "\ud83d\udd07 STOP BUNYI", stp).build());
            b.setDeleteIntent(stp);
        }

        if ("PREP".equals(type) && Build.VERSION.SDK_INT >= 26) {
            b.setTimeoutAfter(10 * 60 * 1000L);
        }

        Notification built = b.build();
        if (loud) {
            try {
                AlarmSoundService.play(c, id, built, slot > 0 ? 300000 : 20000, type, slot);
                return true;
            } catch (Exception ignored) { }
        }
        // MASUK / BALIK: FGS pendek supaya popup keluar di atas app lain
        if (!"PREP".equals(type) && !loud) {
            try {
                AlarmSoundService.playPopupOnly(c, id, built, type, slot);
                return true;
            } catch (Exception ignored) { }
        }
        nm.notify(id, built);
        return false;
    }

    static Intent popupIntent(Context c, String type, long slot) {
        return new Intent(c, RondaPopupActivity.class)
                .putExtra("type", type)
                .putExtra("slot", slot)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                        | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    }

    /** Cuba buka popup walaupun WhatsApp / app lain sedang dibuka. */
    static void launchPopup(Context c, String type, long slot) {
        final Intent pu = popupIntent(c, type, slot);
        Runnable tryOpen = () -> {
            try { c.startActivity(pu); } catch (Exception ignored) { }
        };
        tryOpen.run();
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.postDelayed(tryOpen, 400);
        h.postDelayed(tryOpen, 1200);
        h.postDelayed(tryOpen, 2500);
    }
}
