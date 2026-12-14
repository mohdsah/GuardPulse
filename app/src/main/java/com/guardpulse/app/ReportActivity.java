package com.guardpulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class ReportActivity extends Activity {
    static final String ALAT = "1.Buku Laporan - 01\n2.Buku Pelawat - 01";
    static final String CP = "1.Cp1..Rumah guru,kantin,kls gemilang. Pra sekolah.\n2.Cp2..Bangunan RMT,stor sukan,makmal.\n3.Cp3..Pjbt Am,bilik msyurt,bilik comter,.\n4.Cp4..Bangunan bilik guru,bilik darjh,dewan terbuka..";
    static final String SIANG = "1.0800 AM.\n2.1000 AM\n3.1200 AM\n4.1400 PM\n5.1600 PM\n6.1800 PM";
    static final String MALAM = "1.2000 PM\n2.2200 PM\n3.0000 PM\n4.0200 AM\n5.0400 AM\n6.0600 AM";
    static final String CATAT = "ROANDAAN KAWASAN CP1 HINGGA CP4 KEADAAN BAIK..\nTIADA LAPORAN..";
    static final String[] KEYS = {"rp_siang", "rp_malam", "rp_ganti", "rp_cuti"};
    static final int[] DEFROWS = {2, 2, 1, 1};

    SharedPreferences sp;
    EditText etLokasi, etMasa, etTarikh, etHari, etName, etAlat, etCp, etSiang, etMalam, etCatat;
    LinearLayout[] boxes = new LinearLayout[4];
    final boolean[] manual = new boolean[3];
    boolean prog = false;
    final android.os.Handler hh = new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable autoTick = new Runnable() { @Override public void run() { updateAuto(); hh.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_report);
        sp = getSharedPreferences("gp", 0);
        etLokasi = e(R.id.etLokasi); etMasa = e(R.id.etMasa); etTarikh = e(R.id.etTarikh); etHari = e(R.id.etHari); etName = e(R.id.etName);
        etAlat = e(R.id.etAlat); etCp = e(R.id.etCp); etSiang = e(R.id.etSiang); etMalam = e(R.id.etMalam); etCatat = e(R.id.etCatat);
        boxes[0] = (LinearLayout) findViewById(R.id.secSiang); boxes[1] = (LinearLayout) findViewById(R.id.secMalam);
        boxes[2] = (LinearLayout) findViewById(R.id.secGanti); boxes[3] = (LinearLayout) findViewById(R.id.secCuti);
        int[] adds = {R.id.addSiang, R.id.addMalam, R.id.addGanti, R.id.addCuti};

        etLokasi.setText(sp.getString("rp_lokasi", "SK KIPAKU TAMBUNAN"));
        etName.setText(sp.getString("rp_name", sp.getString("name", "")));
        etAlat.setText(sp.getString("rp_alat", ALAT)); etCp.setText(sp.getString("rp_cp", CP));
        etSiang.setText(sp.getString("rp_msiang", SIANG)); etMalam.setText(sp.getString("rp_mmalam", MALAM));
        etCatat.setText(sp.getString("rp_catat", CATAT));
        for (int i = 0; i < 4; i++) {
            final int k = i;
            String saved = sp.getString(KEYS[i], null);
            if (saved == null) for (int r = 0; r < DEFROWS[i]; r++) addRow(boxes[i], "");
            else for (String n : saved.split("\n", -1)) if (!n.trim().isEmpty()) addRow(boxes[i], n);
            if (boxes[i].getChildCount() == 0) addRow(boxes[i], "");
            findViewById(adds[i]).setOnClickListener(v -> addRow(boxes[k], ""));
        }
        EditText[] auto = {etMasa, etTarikh, etHari};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            auto[i].addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
                public void onTextChanged(CharSequence a, int b, int c, int d) { }
                public void afterTextChanged(android.text.Editable e) { if (!prog) manual[idx] = true; }
            });
        }
        updateAuto();
        findViewById(R.id.btnNow).setOnClickListener(v -> { manual[0] = manual[1] = manual[2] = false; updateAuto(); Toast.makeText(this, "Masa, tarikh dan hari ikut sistem (auto)", Toast.LENGTH_SHORT).show(); });
        findViewById(R.id.rpBack).setOnClickListener(v -> finish());
        TextView pv = (TextView) findViewById(R.id.btnPreview);
        pv.setBackgroundResource(R.drawable.pill_off); pv.setTextColor(0xFF9FE8B4);
        pv.setOnClickListener(v -> preview());
        findViewById(R.id.btnSend).setOnClickListener(v -> send());
    }

    EditText e(int id) { return (EditText) findViewById(id); }
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    void setAuto(EditText et, int idx, String v) {
        if (manual[idx] || et.getText().toString().equals(v)) return;
        prog = true; et.setText(v); prog = false;
    }

    /** Masa, tarikh dan hari dikemas kini automatik selagi tidak diedit sendiri. */
    void updateAuto() {
        Date d = new Date();
        setAuto(etMasa, 0, new SimpleDateFormat("hh:mm a", Locale.US).format(d).toUpperCase());
        setAuto(etTarikh, 1, new SimpleDateFormat("dd-MM-yyyy", Locale.US).format(d));
        setAuto(etHari, 2, new SimpleDateFormat("EEEE", new Locale("ms", "MY")).format(d).toUpperCase());
    }

    @Override protected void onResume() { super.onResume(); hh.post(autoTick); }
    void addRow(final LinearLayout box, String name) {
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.topMargin = dp(6); row.setLayoutParams(rp);
        TextView lb = new TextView(this);
        lb.setTextColor(0xFF39FF6A); lb.setTextSize(14); lb.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); lb.setMinWidth(dp(66));
        EditText et = new EditText(this);
        et.setHint("Nama"); et.setText(name); et.setTextColor(0xFFFFFFFF); et.setHintTextColor(0xFF6B8574); et.setTextSize(14);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS); et.setBackgroundResource(R.drawable.edit_bg);
        et.setPadding(dp(14), dp(10), dp(14), dp(10)); et.setMinHeight(dp(46));
        et.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView x = new TextView(this);
        x.setText("✕"); x.setTextColor(0xFFFF5252); x.setTextSize(18); x.setGravity(Gravity.CENTER);
        x.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        x.setOnClickListener(v -> { box.removeView(row); renumber(box); });
        row.addView(lb); row.addView(et); row.addView(x);
        box.addView(row); renumber(box);
    }

    void renumber(LinearLayout box) {
        for (int i = 0; i < box.getChildCount(); i++) ((TextView) ((LinearLayout) box.getChildAt(i)).getChildAt(0)).setText((i + 1) + ". PK.");
    }

    List<String> names(LinearLayout box) {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < box.getChildCount(); i++) {
            String n = ((EditText) ((LinearLayout) box.getChildAt(i)).getChildAt(1)).getText().toString().trim();
            if (!n.isEmpty()) l.add(n);
        }
        return l;
    }

    String list(LinearLayout box) {
        List<String> n = names(box);
        if (n.isEmpty()) return "TIADA";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n.size(); i++) sb.append(i > 0 ? "\n" : "").append(i + 1).append(". PK. ").append(n.get(i));
        return sb.toString();
    }

    String t(EditText x) { return x.getText().toString().trim(); }

    String build() {
        return "LOKASI: " + t(etLokasi) + "\n"
                + "MASA : " + t(etMasa) + "\n"
                + "TARIKH: " + t(etTarikh) + "\n"
                + "HARI : " + t(etHari) + "\n"
                + "LAPORAN: PK. " + t(etName) + "\n\n"
                + "Serah peralatan seperti :\n" + t(etAlat) + "\n\n"
                + "PENGAWAL BERTUGAS SHIF SIANG (0700-1900)\n" + list(boxes[0]) + "\n\n"
                + "PENGAWAL BERTUGAS SHIFT MALAM \n(1900-0700)\n" + list(boxes[1]) + "\n\n"
                + "PENGAWAL PENGANTI\n" + list(boxes[2]) + "\n\n"
                + "PENGAWAL BERCUTI\n" + list(boxes[3]) + "\n\n"
                + "Lokasi rondaan kuncian.\n" + t(etCp) + "\n\n"
                + "Masa rondaan siang.\n" + t(etSiang) + "\n\n"
                + "Masa rondaan malam.\n" + t(etMalam) + "\n\n"
                + t(etCatat) + "\n\n"
                + "Sekian laporan.";
    }

    void save() {
        SharedPreferences.Editor ed = sp.edit().putString("rp_lokasi", t(etLokasi)).putString("rp_name", t(etName)).putString("rp_alat", t(etAlat))
                .putString("rp_cp", t(etCp)).putString("rp_msiang", t(etSiang)).putString("rp_mmalam", t(etMalam)).putString("rp_catat", t(etCatat));
        for (int i = 0; i < 4; i++) ed.putString(KEYS[i], android.text.TextUtils.join("\n", names(boxes[i])));
        ed.apply();
    }

    @Override protected void onPause() { super.onPause(); hh.removeCallbacks(autoTick); save(); }

    void preview() {
        TextView tv = new TextView(this);
        tv.setText(build()); tv.setTextSize(13); tv.setPadding(dp(20), dp(16), dp(20), dp(8)); tv.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this); sv.addView(tv);
        new AlertDialog.Builder(this).setTitle("Pratonton laporan").setView(sv).setPositiveButton("Tutup", null).show();
    }

    void send() {
        if (t(etName).isEmpty()) { Toast.makeText(this, "Isi nama pada ruang LAPORAN: PK.", Toast.LENGTH_SHORT).show(); return; }
        updateAuto();
        save();
        Ronda.addLog(sp, "LAPORAN HARIAN DIHANTAR  " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date()));
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, build()).setPackage("com.whatsapp");
        try { startActivity(i); } catch (Exception ex) { i.setPackage(null); startActivity(Intent.createChooser(i, "Hantar laporan")); }
    }
}
