package com.guardpulse.app;

import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Jadual masuk kerja untuk PK Buffer sahaja.
 * Simpanan (pref "jadual"): satu baris setiap jadual, format "yyyy-MM-dd|P" (Pagi 0700-1900) atau "yyyy-MM-dd|M" (Malam 1900-0700).
 */
public class Jadual {
    static final String KEY = "jadual";
    static final long HOUR = 3600000L;

    static class E {
        String date;
        boolean pagi;
        long start;
        String shift() { return pagi ? "Pagi" : "Malam"; }
        String range() { return pagi ? "0700-1900" : "1900-0700"; }
    }

    static boolean isBuffer(SharedPreferences sp) {
        return !"Tetap".equals(sp.getString("pk", "Buffer"));
    }

    static long startOf(String ymd, boolean pagi) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd);
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            c.set(Calendar.HOUR_OF_DAY, pagi ? 7 : 19);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            return c.getTimeInMillis();
        } catch (Exception e) {
            return 0;
        }
    }

    /** Senarai jadual (tertib masa). Jadual yang shiftnya sudah tamat dibuang. */
    static List<E> load(SharedPreferences sp) {
        List<E> l = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (String s : sp.getString(KEY, "").split("\n")) {
            String[] p = s.trim().split("\\|");
            if (p.length != 2) continue;
            E e = new E();
            e.date = p[0];
            e.pagi = "P".equals(p[1]);
            e.start = startOf(p[0], e.pagi);
            if (e.start <= 0 || e.start + 12 * HOUR < now) continue;
            l.add(e);
        }
        Collections.sort(l, (a, b) -> Long.compare(a.start, b.start));
        return l;
    }

    static void save(SharedPreferences sp, List<E> l) {
        StringBuilder sb = new StringBuilder();
        for (E e : l) sb.append(sb.length() > 0 ? "\n" : "").append(e.date).append("|").append(e.pagi ? "P" : "M");
        sp.edit().putString(KEY, sb.toString()).apply();
    }

    /** @return false jika jadual yang sama sudah ada. */
    static boolean add(SharedPreferences sp, String ymd, boolean pagi) {
        List<E> l = load(sp);
        long st = startOf(ymd, pagi);
        for (E e : l) if (e.start == st) return false;
        E n = new E();
        n.date = ymd;
        n.pagi = pagi;
        n.start = st;
        l.add(n);
        save(sp, l);
        return true;
    }

    static void remove(SharedPreferences sp, long start) {
        List<E> l = load(sp);
        for (Iterator<E> it = l.iterator(); it.hasNext(); ) if (it.next().start == start) it.remove();
        save(sp, l);
    }

    static E find(SharedPreferences sp, long start) {
        for (E e : load(sp)) if (e.start == start) return e;
        return null;
    }

    static String label(E e) {
        String day = new SimpleDateFormat("EEE dd-MM-yyyy", new Locale("ms", "MY")).format(new Date(e.start)).toUpperCase();
        return day + "  •  " + (e.pagi ? "☀ Pagi " : "🌙 Malam ") + e.range();
    }
}
