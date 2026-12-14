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
        float bandH = Math.min(h * 0.7f, w * 0.64f), top = h - bandH;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xB0050B07); cv.drawRect(0, top, w, h, p);

        // logo watermark
        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.drawable.logo);
        int ls = (int) (w * 0.27f);
        Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); lp.setAlpha(210);
        cv.drawBitmap(logo, null, new Rect(w - ls - (int) (w * 0.03f), (int) (top + bandH * 0.60f), w - (int) (w * 0.03f), (int) (top + bandH * 0.60f) + ls), lp);

        p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(w * 0.125f);
        cv.drawText(new SimpleDateFormat("hh : mm : ss  a", Locale.US).format(d), w / 2f, top + bandH * 0.19f, p);
        p.setTextSize(w * 0.035f); p.setColor(0xFFCFD8D2);
        cv.drawText(new SimpleDateFormat("dd-MM-yyyy EEEE", new Locale("ms", "MY")).format(d), w / 2f, top + bandH * 0.265f, p);
        p.setColor(0x55FFFFFF); p.setStrokeWidth(2); cv.drawLine(w * 0.03f, top + bandH * 0.30f, w * 0.97f, top + bandH * 0.30f, p);

        p.setTextAlign(Paint.Align.LEFT); p.setColor(Color.WHITE); p.setTypeface(Typeface.DEFAULT_BOLD);
        float y = top + bandH * 0.385f, step = bandH * 0.105f, maxW = w * 0.94f;
        for (String ln : lines) {
            float sz = w * 0.033f; p.setTextSize(sz);
            float tw = p.measureText(ln); if (tw > maxW) p.setTextSize(sz * maxW / tw);
            cv.drawText(ln, w * 0.03f, y, p); y += step;
        }
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(w * 0.045f);
        p.setColor(verified ? 0xFF39FF6A : 0xFFFFB300);
        cv.drawText(verified ? "Verified" : "GPS tidak disahkan", w / 2f, h - bandH * 0.035f, p);
        return bm;
    }
}
