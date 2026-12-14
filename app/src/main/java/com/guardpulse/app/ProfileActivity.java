package com.guardpulse.app;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;

public class ProfileActivity extends Activity {
    SharedPreferences sp;
    EditText name, site, unit, pkg, oldP, newP;
    ImageView avatar;
    boolean tetap;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_profile);
        sp = getSharedPreferences("gp", 0);
        tetap = "Tetap".equals(sp.getString("pk", "Buffer"));
        name = (EditText) findViewById(R.id.pfName); site = (EditText) findViewById(R.id.pfSite); unit = (EditText) findViewById(R.id.pfUnit);
        pkg = (EditText) findViewById(R.id.pfPkGroup); oldP = (EditText) findViewById(R.id.pfOld); newP = (EditText) findViewById(R.id.pfNew);
        avatar = (ImageView) findViewById(R.id.pfAvatar);
        name.setText(sp.getString("name", "")); site.setText(sp.getString("site", "")); unit.setText(sp.getString("unit", ""));
        pkg.setText(sp.getString("pkgroup", "")); pkg.setVisibility(tetap ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.pfId)).setText("🆔  ID: " + sp.getString("id", "-"));
        ((TextView) findViewById(R.id.pfPk)).setText("🚨  Status PK: " + (tetap ? "Tetap" : "Buffer"));
        TextView ph = (TextView) findViewById(R.id.pfPhoto);
        ph.setBackgroundResource(R.drawable.pill_off); ph.setTextColor(0xFF9FE8B4);
        ph.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 21));
        avatar.setOnClickListener(v -> ph.performClick());
        findViewById(R.id.pfBack).setOnClickListener(v -> finish());
        findViewById(R.id.pfSave).setOnClickListener(v -> save());
        TextView bk = (TextView) findViewById(R.id.pfBackup);
        bk.setBackgroundResource(R.drawable.pill_off); bk.setTextColor(0xFF9FE8B4);
        bk.setOnClickListener(v -> {
            String code = LoginActivity.backupCode(sp);
            if (code == null) { toast("Gagal jana kod backup"); return; }
            ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("GuardPulse backup", code));
            toast("Kod backup disalin. Simpan di tempat selamat (cth: WhatsApp 'Mesej kepada diri sendiri').");
        });
        showAvatar();
    }

    void showAvatar() {
        String a = sp.getString("avatar", null);
        if (a != null && new File(a).exists()) avatar.setImageBitmap(BitmapFactory.decodeFile(a));
        else avatar.setImageResource(R.drawable.logo);
    }

    void save() {
        String n = name.getText().toString().trim(), s = site.getText().toString().trim();
        if (n.isEmpty() || s.isEmpty()) { toast("Nama dan lokasi tugas tidak boleh kosong"); return; }
        if (tetap && Ronda.normPk(pkg.getText().toString()) == null) { toast("Unit PK mesti 1 atau 2 (PK1 / PK2)"); return; }
        SharedPreferences.Editor ed = sp.edit().putString("name", n).putString("site", s).putString("unit", unit.getText().toString().trim());
        if (tetap) { String pg = Ronda.normPk(pkg.getText().toString()); ed.putString("pkgroup", pg).putInt("ronda", pg.equals("PK1") ? 1 : 2); }
        String np = newP.getText().toString();
        if (!np.isEmpty() || !oldP.getText().toString().isEmpty()) {
            try {
                if (!LoginActivity.hash(oldP.getText().toString(), sp.getString("salt", "")).equals(sp.getString("passhash", ""))) { toast("Kata laluan lama salah"); return; }
                if (np.length() < 4) { toast("Kata laluan baharu minimum 4 aksara"); return; }
                ed.putString("passhash", LoginActivity.hash(np, sp.getString("salt", "")));
            } catch (Exception e) { toast("Ralat: " + e.getMessage()); return; }
        }
        ed.apply();
        toast("Profil disimpan");
        finish();
    }

    @Override protected void onActivityResult(int rq, int rs, Intent d) {
        if (rq == 21 && rs == RESULT_OK && d != null && d.getData() != null) {
            try {
                Uri u = d.getData();
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
                InputStream i1 = getContentResolver().openInputStream(u); BitmapFactory.decodeStream(i1, null, o); i1.close();
                int ss = 1; while (o.outWidth / ss > 1000) ss *= 2;
                o = new BitmapFactory.Options(); o.inSampleSize = ss;
                InputStream i2 = getContentResolver().openInputStream(u); Bitmap bm = BitmapFactory.decodeStream(i2, null, o); i2.close();
                int sz = Math.min(bm.getWidth(), bm.getHeight());
                Bitmap sq = Bitmap.createBitmap(bm, (bm.getWidth() - sz) / 2, (bm.getHeight() - sz) / 2, sz, sz);
                sq = Bitmap.createScaledBitmap(sq, 480, 480, true);
                File f = new File(getFilesDir(), "profile.jpg");
                FileOutputStream fo = new FileOutputStream(f); sq.compress(Bitmap.CompressFormat.JPEG, 90, fo); fo.close();
                sp.edit().putString("avatar", f.getAbsolutePath()).apply();
                avatar.setImageBitmap(sq);
            } catch (Exception e) { toast("Gagal tukar gambar"); }
        }
    }

    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
