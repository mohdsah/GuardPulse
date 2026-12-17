package com.guardpulse.app;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;

/** Bunyi alarm ronda yang berulang (loop) sehingga ditekan SELESAI / STOP, atau diganti oleh peringatan 5 minit seterusnya. */
public class AlarmSoundService extends Service {
    static Notification pendNotif;
    static int pendId = 3;
    static boolean removeOnStop = false;

    MediaPlayer mp;
    final Handler h = new Handler(Looper.getMainLooper());

    static void play(Context c, int id, Notification n, int maxMs) {
        play(c, id, n, maxMs, null, 0);
    }

    static void play(Context c, int id, Notification n, int maxMs, String popupType, long slot) {
        pendId = id; pendNotif = n; removeOnStop = false;
        Intent i = new Intent(c, AlarmSoundService.class).putExtra("max", maxMs);
        if (popupType != null) {
            i.putExtra("popupType", popupType).putExtra("slot", slot).putExtra("doPopup", true);
        }
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    /** FGS pendek hanya untuk buka popup di atas app lain (WhatsApp dsb.) tanpa bunyi panjang. */
    static void playPopupOnly(Context c, int id, Notification n, String popupType, long slot) {
        pendId = id; pendNotif = n; removeOnStop = false;
        Intent i = new Intent(c, AlarmSoundService.class)
                .putExtra("max", 8000)
                .putExtra("silent", true)
                .putExtra("doPopup", true)
                .putExtra("popupType", popupType)
                .putExtra("slot", slot);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    }

    /** Hentikan bunyi sahaja (notifikasi kekal supaya masih boleh tekan SELESAI). */
    static void stop(Context c) {
        try { c.stopService(new Intent(c, AlarmSoundService.class)); } catch (Exception ignored) { }
    }

    /** Hentikan bunyi dan buang notifikasi (ronda sudah selesai). */
    static void stopAndClear(Context c) { removeOnStop = true; stop(c); }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        Notification n = pendNotif;
        if (n == null) n = fallback();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(pendId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(pendId, n);
        } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }

        int max = i != null ? i.getIntExtra("max", 300000) : 300000;
        boolean silent = i != null && i.getBooleanExtra("silent", false);
        h.removeCallbacksAndMessages(null);
        if (!silent) startSound();

        // Dari FGS, activity start lebih berjaya di atas WhatsApp / app lain
        if (i != null && i.getBooleanExtra("doPopup", false)) {
            final String pt = i.getStringExtra("popupType");
            final long slot = i.getLongExtra("slot", 0);
            if (pt != null) {
                Runnable open = () -> {
                    try { startActivity(AlarmReceiver.popupIntent(this, pt, slot)); } catch (Exception ignored) { }
                };
                open.run();
                h.postDelayed(open, 500);
                h.postDelayed(open, 1500);
            }
        }
        h.postDelayed(this::stopSelf, max);
        return START_NOT_STICKY;
    }

    Notification fallback() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "ring") : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Alarm ronda").setContentText("Bunyi alarm ronda").build();
    }

    void startSound() {
        release();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            String s = Ronda.prefs(this).getString("sound", null);
            if (s != null) mp.setDataSource(this, Uri.parse(s));
            else {
                AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.tet_tet);
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
            }
            mp.setLooping(true);
            mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnPreparedListener(m -> m.start());
            mp.setOnErrorListener((m, w, e) -> true);
            mp.prepareAsync();
        } catch (Exception e) { release(); }
    }

    void release() {
        if (mp != null) {
            try { mp.stop(); } catch (Exception ignored) { }
            try { mp.release(); } catch (Exception ignored) { }
            mp = null;
        }
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        release();
        try { stopForeground(removeOnStop ? Service.STOP_FOREGROUND_REMOVE : Service.STOP_FOREGROUND_DETACH); } catch (Exception ignored) { }
        removeOnStop = false;
        super.onDestroy();
    }
}
