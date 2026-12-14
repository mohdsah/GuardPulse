package com.guardpulse.app;

import android.app.*;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Logik jadual ronda + peringatan shift:
 *  - PREP  : 10 minit sebelum ronda (senyap)
 *  - START : masa ronda (bunyi 1 kali + popup)
 *  - RING  : ulang setiap 5 minit sehingga ditanda SELESAI
 *  - MASUK : peringatan clock-in awal (~10 min sebelum 07:00 / 19:00)
 *  - BALIK : peringatan clock-out sedikit lewat (+5 min selepas 19:00 / 07:00)
 *
 * Shift sebenar (duty):
 *  - Pagi  : 07:00 – 19:00
 *  - Malam : 19:00 – 07:00
 */
public class Ronda {
    static final long MIN = 60000L;

    static class Ev {
        long t;
        String type;
        long slot;
    }

    /** Jam ronda ikut shift dan PK (Rondan 1 = PK1, Rondan 2 = PK2). */
    static int[] hours(String shift, int ronda) {
        if ("Pagi".equals(shift)) return ronda == 1 ? new int[]{8, 12, 16} : new int[]{10, 14, 18};
        return ronda == 1 ? new int[]{20, 0, 4} : new int[]{22, 2, 6};
    }

    static boolean isSlot(int[] hrs, int hour) {
        for (int x : hrs) if (x == hour) return true;
        return false;
    }

    static int[] hoursNow(Context c) {
        SharedPreferences sp = prefs(c);
        return hours(sp.getString("shift", "Malam"), sp.getInt("ronda", 1));
    }

    /** Julat ronda (untuk paparan). */
    static String range(String shift, int ronda) {
        if ("Pagi".equals(shift)) return ronda == 1 ? "08:00 AM - 04:00 PM" : "10:00 AM - 06:00 PM";
        return ronda == 1 ? "08:00 PM - 04:00 AM" : "10:00 PM - 06:00 AM";
    }

    /** Julat duty sebenar (untuk paparan). */
    static String dutyRange(String shift) {
        return "Pagi".equals(shift) ? "07:00 AM - 07:00 PM" : "07:00 PM - 07:00 AM";
    }

    static String times(String shift, int ronda) {
        StringBuilder sb = new StringBuilder();
        for (int h : hours(shift, ronda)) {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, h);
            c.set(Calendar.MINUTE, 0);
            sb.append(sb.length() > 0 ? "  /  " : "")
              .append(new SimpleDateFormat("h:mm a", Locale.US).format(c.getTime()));
        }
        return sb.toString();
    }

    /** "PK1"/"PK2" daripada input pengguna (1, 2, PK1, pk 2...), atau null jika tidak sah. */
    static String normPk(String in) {
        if (in == null) return null;
        String t = in.replaceAll("[^0-9]", "");
        return t.equals("1") ? "PK1" : t.equals("2") ? "PK2" : null;
    }

    static String fmt(long t) {
        return new SimpleDateFormat("h:mm a", Locale.US).format(new Date(t));
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("gp", 0);
    }

    static Ev pick(Ev b, long t, String type, long slot, long now) {
        if (t > now + 1000 && (b == null || t < b.t)) {
            Ev e = new Ev();
            e.t = t;
            e.type = type;
            e.slot = slot;
            return e;
        }
        return b;
    }

    /**
     * Masa duty start & end (jam sebenar 07:00 / 19:00).
     * Pagi  : start 07:00, end 19:00
     * Malam : start 19:00, end 07:00 (esok)
     */
    static long[] nextDutyTimes(Context c) {
        SharedPreferences sp = prefs(c);
        String shift = sp.getString("shift", "Malam");
        boolean pagi = "Pagi".equals(shift);
        long now = System.currentTimeMillis();

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        // Cari start & end terdekat dalam 48 jam
        long start = 0, end = 0;
        for (int i = 0; i < 48; i++) {
            int h = cal.get(Calendar.HOUR_OF_DAY);
            int m = cal.get(Calendar.MINUTE);
            long t = cal.getTimeInMillis();

            if (pagi) {
                // Start 07:00
                if (h == 7 && m == 0 && t > now) {
                    if (start == 0) start = t;
                }
                // End 19:00
                if (h == 19 && m == 0 && t > now) {
                    if (end == 0) end = t;
                }
            } else {
                // Malam: start 19:00
                if (h == 19 && m == 0 && t > now) {
                    if (start == 0) start = t;
                }
                // End 07:00
                if (h == 7 && m == 0 && t > now) {
                    if (end == 0) end = t;
                }
            }
            cal.add(Calendar.HOUR_OF_DAY, 1);
            cal.set(Calendar.MINUTE, 0);
        }
        return new long[]{start, end};
    }

    /** Masa peringatan MASUK = 10 minit sebelum duty start (06:50 / 18:50). */
    static long nextMasukTime(Context c) {
        long[] de = nextDutyTimes(c);
        long start = de[0];
        if (start <= 0) return 0;
        long remind = start - 10 * MIN; // 06:50 atau 18:50
        long now = System.currentTimeMillis();
        return remind > now + 1000 ? remind : 0;
    }

    /** Masa peringatan BALIK = 5 minit selepas duty end (19:05 / 07:05). */
    static long nextBalikTime(Context c) {
        long[] de = nextDutyTimes(c);
        long end = de[1];
        if (end <= 0) return 0;
        long remind = end + 5 * MIN; // 19:05 atau 07:05
        long now = System.currentTimeMillis();
        return remind > now + 1000 ? remind : 0;
    }

    /** Peristiwa penggera seterusnya mengikut shift dan status ronda yang sudah ditanda. */
    static Ev nextEvent(Context c) {
        SharedPreferences sp = prefs(c);
        int[] hrs = hoursNow(c);
        long ack = sp.getLong("ackslot", 0);
        long now = System.currentTimeMillis();
        long balikAck = sp.getLong("balikack", 0);
        long masukAck = sp.getLong("masukack", 0);

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.HOUR_OF_DAY, -2);

        Ev best = null;

        // Cari peristiwa ronda
        for (int i = 0; i < 60; i++) {
            if (isSlot(hrs, cal.get(Calendar.HOUR_OF_DAY))) {
                long s = cal.getTimeInMillis();
                best = pick(best, s - 10 * MIN, "PREP", s, now);
                best = pick(best, s, "START", s, now);
                if (s != ack) {
                    for (int k = 1; k <= 12; k++) {
                        best = pick(best, s + 5 * k * MIN, "RING", s, now);
                    }
                }
            }
            cal.add(Calendar.HOUR_OF_DAY, 1);
        }

        // Peringatan MASUK (clock-in awal)
        long masuk = nextMasukTime(c);
        if (masuk > 0 && masuk != masukAck) {
            best = pick(best, masuk, "MASUK", masuk, now);
        }

        // Peringatan BALIK (clock-out lambat sikit +5 min)
        long balik = nextBalikTime(c);
        if (balik > 0 && balik != balikAck) {
            best = pick(best, balik, "BALIK", balik, now);
        }

        return best;
    }

    /** Slot ronda yang sedang berjalan (permulaan <= sekarang), atau 0. */
    static long currentSlot(Context c) {
        int[] hrs = hoursNow(c);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return isSlot(hrs, cal.get(Calendar.HOUR_OF_DAY)) ? cal.getTimeInMillis() : 0;
    }

    /** Permulaan ronda seterusnya selepas sekarang. */
    static long nextSlot(Context c) {
        int[] hrs = hoursNow(c);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 60; i++) {
            if (cal.getTimeInMillis() > now && isSlot(hrs, cal.get(Calendar.HOUR_OF_DAY))) {
                return cal.getTimeInMillis();
            }
            cal.add(Calendar.HOUR_OF_DAY, 1);
        }
        return 0;
    }

    static void setExact(Context c, long t, PendingIntent pi) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.set(AlarmManager.RTC_WAKEUP, t, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        }
    }

    static void scheduleNext(Context c) {
        Ev e = nextEvent(c);
        if (e == null) return;
        Intent i = new Intent(c, AlarmReceiver.class)
                .putExtra("type", e.type)
                .putExtra("slot", e.slot);
        int req = 7;
        if ("BALIK".equals(e.type)) req = 9;
        else if ("MASUK".equals(e.type)) req = 10;
        PendingIntent pi = PendingIntent.getBroadcast(c, req, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        setExact(c, e.t, pi);
    }

    static void scheduleTest(Context c, long inMs) {
        Intent i = new Intent(c, AlarmReceiver.class)
                .putExtra("type", "TEST")
                .putExtra("slot", -1L);
        PendingIntent pi = PendingIntent.getBroadcast(c, 8, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        setExact(c, System.currentTimeMillis() + inMs, pi);
    }

    static void addLog(SharedPreferences sp, String line) {
        String[] old = sp.getString("log", "").split("\n");
        StringBuilder sb = new StringBuilder(line);
        for (int i = 0; i < old.length && i < 39; i++) {
            if (!old[i].isEmpty()) sb.append("\n").append(old[i]);
        }
        sp.edit().putString("log", sb.toString()).putString("last", line).apply();
    }

    static void ack(Context c, long slot) {
        if (slot <= 0) return;
        SharedPreferences sp = prefs(c);
        String ll = sp.getString("lastll", "");
        String t = new SimpleDateFormat("hh:mm a", Locale.US).format(new Date());
        addLog(sp, "RONDA " + fmt(slot) + " SELESAI  " + t + (ll.isEmpty() ? "  (tiada GPS)" : "  (" + ll + ")"));
        sp.edit().putLong("ackslot", slot).putLong("ackat", System.currentTimeMillis()).apply();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        AlarmSoundService.stopAndClear(c);
        nm.cancel(1);
        nm.cancel(2);
        nm.cancel(3);
        scheduleNext(c);
    }

    /** Tanda peringatan balik sudah dilayan. */
    static void ackBalik(Context c, long slot) {
        prefs(c).edit().putLong("balikack", slot).apply();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(4);
        scheduleNext(c);
    }

    /** Tanda peringatan masuk sudah dilayan. */
    static void ackMasuk(Context c, long slot) {
        prefs(c).edit().putLong("masukack", slot).apply();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel(5);
        scheduleNext(c);
    }

    /** Main bunyi ronda (fail pilihan pengguna, atau bunyi lalai "tet tet tet"). */
    static void play(Context c, int maxMs, Runnable done) {
        final AtomicBoolean fin = new AtomicBoolean(false);
        final MediaPlayer mp = new MediaPlayer();
        final Runnable finish = () -> {
            if (fin.compareAndSet(false, true)) {
                try { mp.stop(); } catch (Exception ignored) {}
                try { mp.release(); } catch (Exception ignored) {}
                if (done != null) done.run();
            }
        };
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            String s = prefs(c).getString("sound", null);
            if (s != null) {
                mp.setDataSource(c, Uri.parse(s));
            } else {
                AssetFileDescriptor afd = c.getResources().openRawResourceFd(R.raw.tet_tet);
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
            }
            mp.setOnCompletionListener(m -> finish.run());
            mp.setOnErrorListener((m, w, e) -> { finish.run(); return true; });
            mp.setOnPreparedListener(MediaPlayer::start);
            mp.prepareAsync();
            new Handler(Looper.getMainLooper()).postDelayed(finish, maxMs);
        } catch (Exception e) {
            finish.run();
        }
    }
}
