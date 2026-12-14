package com.guardpulse.app;

import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import java.text.SimpleDateFormat;
import java.util.*;

public class PhotoStamp {
    public static Bitmap stamp(Context c, String path, String[] lines, Date d, boolean verified) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true; BitmapFactory.decodeFile(path, o);
        int ss = 1; while (o.outWidth / ss > 2400) ss *= 2;
        o = new BitmapFactory.Options(); o.inSampleSize = ss;
        Bitmap src = BitmapFactory.decodeFile(path, o);
        int rot = 0;
        int ori = new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        if (ori == 6) rot = 90; else if (ori == 3) rot = 180; else if (ori == 8) rot = 270;
        if (rot != 0) { Matrix m = new Matrix(); m.postRotate(rot); src = Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true); }
        Bitmap bm = src.copy(Bitmap.Config.ARGB_8888, true);
        int w = bm.getWidth(), h = bm.getHeight();
        Canvas cv = new Canvas(bm);
        float bandH = Math.min(h * 0.72f, w * 0.78f), top = h - bandH;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xB0050B07); cv.drawRect(0, top, w, h, p);

        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.drawable.pikm_logo);
        float aspect = logo.getHeight() / (float) logo.getWidth();
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        // logo besar (kanan, antara baris 2 dan 5)
        float lw = w * 0.24f, lh = lw * aspect, lx = w - lw - w * 0.03f, ly = top + bandH * 0.355f;
        lp.setAlpha(235);
        cv.drawBitmap(logo, null, new RectF(lx, ly, lx + lw, ly + lh), lp);

        // jam dan tarikh
        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(w * 0.125f);
        cv.drawText(new SimpleDateFormat("hh : mm : ss  a", Locale.US).format(d), w / 2f, top + bandH * 0.17f, p);
        p.setTextSize(w * 0.035f); p.setColor(0xFFCFD8D2);
        cv.drawText(new SimpleDateFormat("dd-MM-yyyy EEEE", new Locale("ms", "MY")).format(d), w / 2f, top + bandH * 0.235f, p);
        p.setColor(0x55FFFFFF); p.setStrokeWidth(2); cv.drawLine(w * 0.03f, top + bandH * 0.265f, w * 0.97f, top + bandH * 0.265f, p);

        // baris maklumat (baris 2-5 dihadkan supaya tidak menimpa logo; baris terakhir lebar penuh)
        p.setTextAlign(Paint.Align.LEFT); p.setColor(Color.WHITE); p.setTypeface(Typeface.DEFAULT_BOLD);
        float y = top + bandH * 0.335f, step = bandH * 0.092f;
        for (int i = 0; i < lines.length; i++) {
            boolean last = i == lines.length - 1;
            float maxW = (i == 0 || last) ? w * 0.94f : w * 0.66f;
            float sz = w * 0.033f; p.setTextSize(sz);
            float tw = p.measureText(lines[i]); if (tw > maxW) p.setTextSize(sz * maxW / tw);
            cv.drawText(lines[i], w * 0.03f, y, p); y += step;
        }

        // Verified + logo kecil di bawah (tidak bertindih dengan baris terakhir)
        p.setTextSize(w * 0.042f);
        String vt = verified ? "Verified" : "GPS tidak disahkan";
        float tw = p.measureText(vt), base = h - bandH * 0.035f, sl = w * 0.055f;
        p.setTextAlign(Paint.Align.LEFT); p.setColor(verified ? 0xFF39FF6A : 0xFFFFB300);
        float sx = (w - (sl + w * 0.015f + tw)) / 2f;
        cv.drawBitmap(logo, null, new RectF(sx, base - sl * 0.85f, sx + sl, base - sl * 0.85f + sl * aspect), lp);
        cv.drawText(vt, sx + sl + w * 0.015f, base, p);
        return bm;
    }
}
