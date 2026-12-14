package com.guardpulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.*;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Galeri gambar Masuk/Pulang Kerja: cari, lihat, hantar dan padam dengan mudah. */
public class GalleryActivity extends Activity {
    static class Item { File f; boolean sel; String label; }

    SharedPreferences sp;
    GridView grid;
    TextView tvInfo, tvEmpty, bSelect, bAll, bSend, bDel, bOld;
    LinearLayout actions;
    final List<Item> items = new ArrayList<>();
    boolean selMode;
    int cell;
    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService pool = Executors.newFixedThreadPool(2);
    LruCache<String, Bitmap> cache;
    BaseAdapter adapter;
    static final Pattern NAME = Pattern.compile("GP_(\\d{4})(\\d{2})(\\d{2})_(\\d{2})(\\d{2})(\\d{2})(?:_(\\w+))?\\.jpg");

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_gallery);
        sp = getSharedPreferences("gp", 0);
        grid = (GridView) findViewById(R.id.gGrid);
        tvInfo = (TextView) findViewById(R.id.gInfo); tvEmpty = (TextView) findViewById(R.id.gEmpty);
        bSelect = (TextView) findViewById(R.id.gSelect); bAll = (TextView) findViewById(R.id.gAll);
        bSend = (TextView) findViewById(R.id.gSend); bDel = (TextView) findViewById(R.id.gDel); bOld = (TextView) findViewById(R.id.gOld);
        actions = (LinearLayout) findViewById(R.id.gActions);
        for (TextView t : new TextView[]{bSelect, bAll, bSend, bOld}) { t.setBackgroundResource(R.drawable.pill_off); t.setTextColor(0xFF9FE8B4); }
        int maxMem = (int) (Runtime.getRuntime().maxMemory() / 1024);
        cache = new LruCache<String, Bitmap>(maxMem / 8) {
            @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount() / 1024; }
        };
        cell = (getResources().getDisplayMetrics().widthPixels - dp(28) - dp(12)) / 3;
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); }
            public Object getItem(int i) { return items.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) { return cellView(items.get(i)); }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> {
            Item it = items.get(i);
            if (selMode) { it.sel = !it.sel; adapter.notifyDataSetChanged(); updateBar(); }
            else viewer(it);
        });
        grid.setOnItemLongClickListener((p, v, i, id) -> {
            if (!selMode) setSelMode(true);
            items.get(i).sel = true; adapter.notifyDataSetChanged(); updateBar(); return true;
        });
        findViewById(R.id.gBack).setOnClickListener(v -> finish());
        bSelect.setOnClickListener(v -> setSelMode(!selMode));
        bAll.setOnClickListener(v -> {
            boolean all = selected().size() < items.size();
            for (Item it : items) it.sel = all;
            adapter.notifyDataSetChanged(); updateBar();
        });
        bSend.setOnClickListener(v -> { List<File> l = new ArrayList<>(); for (Item it : selected()) l.add(it.f); shareFiles(l); });
        bDel.setOnClickListener(v -> confirmDelete(selected()));
        bOld.setOnClickListener(v -> deleteOld());
        cleanRaw();
        load();
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    static File photoDir(Context c) {
        File d = new File(c.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "GuardPulse");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    void cleanRaw() {
        File root = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        File[] fs = root == null ? null : root.listFiles();
        if (fs == null) return;
        long cut = System.currentTimeMillis() - 3600 * 1000L;
        for (File f : fs) if (f.getName().startsWith("raw_") && f.lastModified() < cut) f.delete();
    }

    void load() {
        items.clear();
        List<File> all = new ArrayList<>();
        File[] a = photoDir(this).listFiles(), r = getExternalFilesDir(Environment.DIRECTORY_PICTURES).listFiles();
        if (a != null) all.addAll(Arrays.asList(a));
        if (r != null) all.addAll(Arrays.asList(r)); // gambar versi lama (tanpa folder)
        for (File f : all) {
            String n = f.getName();
            if (!n.startsWith("GP_") || !n.endsWith(".jpg")) continue;
            Item it = new Item(); it.f = f; it.label = label(f); items.add(it);
        }
        Collections.sort(items, (x, y) -> Long.compare(y.f.lastModified(), x.f.lastModified()));
        long bytes = 0; for (Item it : items) bytes += it.f.length();
        tvInfo.setText(items.size() + " gambar  •  " + String.format(Locale.US, "%.1f MB", bytes / 1048576.0));
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        grid.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
        adapter.notifyDataSetChanged();
        updateBar();
    }

    String label(File f) {
        Matcher m = NAME.matcher(f.getName());
        if (m.matches()) {
            String t = m.group(7) == null ? "" : "  " + m.group(7);
            return m.group(3) + "/" + m.group(2) + " " + m.group(4) + ":" + m.group(5) + t;
        }
        return new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(f.lastModified()));
    }

    List<Item> selected() { List<Item> l = new ArrayList<>(); for (Item it : items) if (it.sel) l.add(it); return l; }

    void setSelMode(boolean on) {
        selMode = on;
        if (!on) for (Item it : items) it.sel = false;
        bSelect.setText(on ? "BATAL" : "PILIH");
        actions.setVisibility(on ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged(); updateBar();
    }

    void updateBar() {
        int n = selected().size();
        bDel.setAlpha(n > 0 ? 1f : 0.4f); bSend.setAlpha(n > 0 ? 1f : 0.4f);
        bAll.setText(n == items.size() && n > 0 ? "BUANG PILIHAN" : "PILIH SEMUA");
        if (selMode) bSend.setText("📤 HANTAR" + (n > 0 ? " (" + n + ")" : ""));
        if (selMode) bDel.setText("🗑 PADAM" + (n > 0 ? " (" + n + ")" : ""));
    }

    View cellView(final Item it) {
        FrameLayout fl = new FrameLayout(this);
        fl.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackgroundColor(0xFF0E1A12);
        final String path = it.f.getAbsolutePath();
        iv.setTag(path);
        Bitmap cb = cache.get(path);
        if (cb != null) iv.setImageBitmap(cb);
        else pool.execute(() -> {
            final Bitmap t = decode(path, 360);
            if (t == null) return;
            cache.put(path, t);
            ui.post(() -> { if (path.equals(iv.getTag())) iv.setImageBitmap(t); });
        });
        fl.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        TextView lb = new TextView(this);
        lb.setText(it.label); lb.setTextColor(0xFFFFFFFF); lb.setTextSize(10); lb.setGravity(Gravity.CENTER);
        lb.setBackgroundColor(0xAA000000); lb.setPadding(0, dp(3), 0, dp(3));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2); lp.gravity = Gravity.BOTTOM;
        fl.addView(lb, lp);
        if (selMode) {
            if (it.sel) { View dim = new View(this); dim.setBackgroundColor(0x6639FF6A); fl.addView(dim, new FrameLayout.LayoutParams(-1, -1)); }
            TextView ck = new TextView(this);
            ck.setText(it.sel ? "✔" : ""); ck.setGravity(Gravity.CENTER); ck.setTextColor(0xFF04210F); ck.setTextSize(14);
            ck.setBackgroundResource(it.sel ? R.drawable.pill_on : R.drawable.chip_bg);
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(26), dp(26)); cp.gravity = Gravity.TOP | Gravity.END; cp.setMargins(0, dp(5), dp(5), 0);
            fl.addView(ck, cp);
        }
        return fl;
    }

    static Bitmap decode(String path, int target) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int ss = 1; while (o.outWidth / (ss * 2) >= target) ss *= 2;
            o = new BitmapFactory.Options(); o.inSampleSize = ss;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) { return null; }
    }

    void viewer(final Item it) {
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xFF000000);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(decode(it.f.getAbsolutePath(), 1600));
        root.addView(iv, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView info = new TextView(this);
        info.setText(it.label); info.setTextColor(0xFFC9D3CC); info.setGravity(Gravity.CENTER); info.setPadding(0, dp(8), 0, dp(4));
        root.addView(info);
        LinearLayout row = new LinearLayout(this); row.setPadding(dp(14), dp(6), dp(14), dp(18));
        row.addView(btn("📤 HANTAR", false, v -> shareFiles(Collections.singletonList(it.f))), lpw());
        row.addView(btn("🗑 PADAM", true, v -> { d.dismiss(); confirmDelete(Collections.singletonList(it)); }), lpw());
        row.addView(btn("✕ TUTUP", false, v -> d.dismiss()), lpw());
        root.addView(row);
        d.setContentView(root);
        d.show();
    }

    LinearLayout.LayoutParams lpw() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1f); p.setMargins(dp(4), 0, dp(4), 0); return p; }

    TextView btn(String t, boolean danger, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t); b.setGravity(Gravity.CENTER); b.setTextSize(12); b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        b.setTextColor(danger ? 0xFFFFFFFF : 0xFF9FE8B4);
        b.setBackgroundResource(danger ? R.drawable.btn_out : R.drawable.pill_off);
        b.setOnClickListener(l);
        return b;
    }

    void shareFiles(List<File> fs) {
        if (fs.isEmpty()) { Toast.makeText(this, "Pilih gambar dahulu", Toast.LENGTH_SHORT).show(); return; }
        ArrayList<Uri> uris = new ArrayList<>();
        for (File f : fs) uris.add(FileProvider.getUriForFile(this, "com.guardpulse.app.fileprovider", f));
        Intent i = uris.size() == 1 ? new Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.get(0))
                : new Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        i.setType("image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setPackage("com.whatsapp");
        try { startActivity(i); } catch (Exception e) { i.setPackage(null); startActivity(Intent.createChooser(i, "Hantar gambar")); }
    }

    void confirmDelete(final List<Item> l) {
        if (l.isEmpty()) { Toast.makeText(this, "Pilih gambar dahulu", Toast.LENGTH_SHORT).show(); return; }
        new AlertDialog.Builder(this).setTitle("Padam " + l.size() + " gambar?")
                .setMessage("Gambar akan dipadam daripada app dan galeri telefon. Tidak boleh dikembalikan.")
                .setPositiveButton("Padam", (d, w) -> {
                    for (Item it : l) {
                        cache.remove(it.f.getAbsolutePath());
                        if (it.f.getAbsolutePath().equals(sp.getString("photo", ""))) sp.edit().remove("photo").apply();
                        deleteFromMediaStore(it.f.getName());
                        it.f.delete();
                    }
                    Toast.makeText(this, l.size() + " gambar dipadam", Toast.LENGTH_SHORT).show();
                    setSelMode(false); load();
                }).setNegativeButton("Batal", null).show();
    }

    void deleteOld() {
        final List<Item> old = new ArrayList<>();
        long cut = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        for (Item it : items) if (it.f.lastModified() < cut) old.add(it);
        if (old.isEmpty()) { Toast.makeText(this, "Tiada gambar lebih 30 hari", Toast.LENGTH_SHORT).show(); return; }
        confirmDelete(old);
    }

    void deleteFromMediaStore(String name) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 29)
                getContentResolver().delete(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        MediaStore.Images.Media.DISPLAY_NAME + "=? AND " + MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?",
                        new String[]{name, "Pictures/GuardPulse%"});
        } catch (Exception ignored) { }
    }

    @Override protected void onDestroy() { pool.shutdownNow(); super.onDestroy(); }
}
