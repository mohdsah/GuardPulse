package com.guardpulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.os.Bundle;
import android.util.Base64;
import android.widget.*;
import java.security.MessageDigest;
import java.security.SecureRandom;

public class LoginActivity extends Activity {
    SharedPreferences sp;
    boolean register, tetap;
    String genBuf, genTet;
    TextView title, bBuf, bTet, go, sw;
    EditText id, pass, name, site, unit, extra;
    LinearLayout regBox;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("gp", 0);
        if (sp.getBoolean("loggedin", false)) { startActivity(new Intent(this, MainActivity.class)); finish(); return; }
        setContentView(R.layout.activity_login);
        title = (TextView) findViewById(R.id.lgTitle); bBuf = (TextView) findViewById(R.id.roleBuffer); bTet = (TextView) findViewById(R.id.roleTetap);
        go = (TextView) findViewById(R.id.btnGo); sw = (TextView) findViewById(R.id.btnSwitch);
        id = (EditText) findViewById(R.id.etId); pass = (EditText) findViewById(R.id.etPass); name = (EditText) findViewById(R.id.etName);
        site = (EditText) findViewById(R.id.etSite); unit = (EditText) findViewById(R.id.etUnit); extra = (EditText) findViewById(R.id.etExtra);
        regBox = (LinearLayout) findViewById(R.id.regBox);
        java.util.Random rnd = new java.util.Random();
        genBuf = "Buff" + (10 + rnd.nextInt(90)); genTet = "PKT" + (100 + rnd.nextInt(900));
        tetap = "Tetap".equals(sp.getString("pk", "Buffer"));
        register = !sp.contains("passhash");
        bBuf.setOnClickListener(v -> { tetap = false; render(); });
        bTet.setOnClickListener(v -> { tetap = true; render(); });
        sw.setOnClickListener(v -> {
            if (!register) {
                new AlertDialog.Builder(this).setTitle("Daftar akaun baru?").setMessage("Akaun lama pada telefon ini akan diganti.")
                        .setPositiveButton("Teruskan", (d, w) -> { register = true; render(); }).setNegativeButton("Batal", null).show();
            } else if (sp.contains("passhash")) { register = false; render(); }
            else showRestore();
        });
        go.setOnClickListener(v -> { if (register) doRegister(); else doLogin(); });
        render();
    }

    void style(TextView t, boolean on) {
        t.setBackgroundResource(on ? R.drawable.pill_on : R.drawable.pill_off);
        t.setTextColor(on ? 0xFF04210F : 0xFF9FE8B4);
    }

    void render() {
        style(bBuf, !tetap); style(bTet, tetap);
        regBox.setVisibility(register ? android.view.View.VISIBLE : android.view.View.GONE);
        findViewById(R.id.roleRow).setVisibility(register ? android.view.View.VISIBLE : android.view.View.GONE);
        extra.setHint("Unit PK (isi 1 atau 2)");
        extra.setVisibility(register && tetap ? android.view.View.VISIBLE : android.view.View.GONE);
        title.setText(register ? "Daftar akaun " + (tetap ? "PK Tetap" : "Buffer") : "Log masuk • " + sp.getString("name", ""));
        go.setText(register ? "DAFTAR & MASUK" : "LOG MASUK");
        sw.setText(register ? (sp.contains("passhash") ? "Sudah ada akaun? Log masuk" : "Sudah ada akaun? Pulihkan akaun") : "Daftar akaun baru");
        if (register) { id.setEnabled(false); id.setText(tetap ? genTet : genBuf); }
        else { id.setEnabled(true); id.setText(sp.getString("id", "")); }
    }

    static String hash(String pw, String salt) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return Base64.encodeToString(md.digest((salt + pw).getBytes("UTF-8")), Base64.NO_WRAP);
    }

    /** Kod backup akaun (ID, nama, lokasi, hash kata laluan). Kata laluan sebenar TIDAK disimpan. */
    static String backupCode(SharedPreferences sp) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            for (String k : new String[]{"salt", "passhash", "id", "name", "site", "unit", "pk", "pkgroup"}) o.put(k, sp.getString(k, ""));
            o.put("ronda", sp.getInt("ronda", 1));
            return "GP1:" + Base64.encodeToString(o.toString().getBytes("UTF-8"), Base64.NO_WRAP);
        } catch (Exception e) { return null; }
    }

    static boolean restore(SharedPreferences sp, String code) {
        try {
            code = code.trim();
            if (!code.startsWith("GP1:")) return false;
            org.json.JSONObject o = new org.json.JSONObject(new String(Base64.decode(code.substring(4), Base64.NO_WRAP), "UTF-8"));
            if (o.optString("passhash").isEmpty() || o.optString("salt").isEmpty() || o.optString("id").isEmpty()) return false;
            SharedPreferences.Editor ed = sp.edit().clear()
                    .putString("salt", o.getString("salt")).putString("passhash", o.getString("passhash"))
                    .putString("id", o.getString("id")).putString("name", o.optString("name")).putString("site", o.optString("site"))
                    .putString("unit", o.optString("unit")).putString("pk", o.optString("pk", "Buffer")).putBoolean("loggedin", false);
            if ("Tetap".equals(o.optString("pk"))) ed.putString("pkgroup", o.optString("pkgroup")).putInt("ronda", o.optInt("ronda", 1));
            ed.apply();
            return true;
        } catch (Exception e) { return false; }
    }

    void showRestore() {
        final EditText et = new EditText(this);
        et.setHint("Tampal kod backup (GP1:...)");
        et.setSingleLine(false);
        new AlertDialog.Builder(this).setTitle("Pulihkan akaun")
                .setMessage("Tampal kod backup dari Profil > SALIN KOD BACKUP (telefon lama / sebelum reinstall).")
                .setView(et)
                .setPositiveButton("Pulihkan", (d, w) -> {
                    if (restore(sp, et.getText().toString())) { toast("Akaun dipulihkan. Log masuk dengan kata laluan anda."); register = false; render(); }
                    else toast("Kod backup tidak sah");
                })
                .setNegativeButton("Batal", null).show();
    }

    void doRegister() {
        String i = id.getText().toString().trim(), p = pass.getText().toString(), n = name.getText().toString().trim(), s = site.getText().toString().trim();
        if (i.isEmpty() || n.isEmpty() || s.isEmpty()) { toast("Isi ID, nama dan lokasi tugas"); return; }
        if (p.length() < 4) { toast("Kata laluan minimum 4 aksara"); return; }
        if (tetap && Ronda.normPk(extra.getText().toString()) == null) { toast("Unit PK mesti 1 atau 2 (PK1 / PK2)"); return; }
        try {
            byte[] sb = new byte[12]; new SecureRandom().nextBytes(sb);
            String salt = Base64.encodeToString(sb, Base64.NO_WRAP);
            SharedPreferences.Editor ed = sp.edit().clear()
                    .putString("salt", salt).putString("passhash", hash(p, salt))
                    .putString("id", i).putString("name", n).putString("site", s).putString("unit", unit.getText().toString().trim())
                    .putString("pk", tetap ? "Tetap" : "Buffer").putBoolean("loggedin", true);
            if (tetap) { String pg = Ronda.normPk(extra.getText().toString()); ed.putString("pkgroup", pg).putInt("ronda", pg.equals("PK1") ? 1 : 2); }
            ed.apply();
            Toast.makeText(this, "ID anda: " + i + " (ingat untuk log masuk)", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class).putExtra("welcome", true)); finish();
        } catch (Exception e) { toast("Ralat: " + e.getMessage()); }
    }

    void doLogin() {
        try {
            String salt = sp.getString("salt", "");
            boolean ok = id.getText().toString().trim().equalsIgnoreCase(sp.getString("id", "")) && hash(pass.getText().toString(), salt).equals(sp.getString("passhash", ""));
            if (!ok) { toast("ID atau kata laluan salah"); return; }
            sp.edit().putBoolean("loggedin", true).apply();
            startActivity(new Intent(this, MainActivity.class).putExtra("welcome", true)); finish();
        } catch (Exception e) { toast("Ralat: " + e.getMessage()); }
    }

    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
