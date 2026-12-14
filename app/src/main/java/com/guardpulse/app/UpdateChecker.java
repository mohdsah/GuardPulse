package com.guardpulse.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Semak update dari GitHub Releases.
 * Tag release mesti ikut format: v1.9 atau 1.9 (versionName)
 * APK asset nama: app-debug.apk atau GuardPulse.apk
 */
public class UpdateChecker {
    private static final String REPO = "mohdsah/GuardPulse";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void check(Activity act, boolean silent) {
        EXEC.execute(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "GuardPulse");
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                if (c.getResponseCode() != 200) {
                    if (!silent) toast(act, "Tiada release atau ralat rangkaian");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONObject json = new JSONObject(sb.toString());
                String tag = json.optString("tag_name", "").replace("v", "").trim();
                String body = json.optString("body", "");
                String apkUrl = null;
                if (json.has("assets")) {
                    for (int i = 0; i < json.getJSONArray("assets").length(); i++) {
                        JSONObject a = json.getJSONArray("assets").getJSONObject(i);
                        String name = a.optString("name", "").toLowerCase();
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url");
                            break;
                        }
                    }
                }
                if (apkUrl == null) {
                    if (!silent) toast(act, "Tiada APK dalam release terkini");
                    return;
                }
                String current = act.getPackageManager()
                        .getPackageInfo(act.getPackageName(), 0).versionName;
                if (isNewer(tag, current)) {
                    String finalUrl = apkUrl;
                    MAIN.post(() -> showUpdateDialog(act, tag, body, finalUrl));
                } else {
                    if (!silent) toast(act, "Versi terkini: " + current);
                }
            } catch (Exception e) {
                if (!silent) toast(act, "Ralat semak update: " + e.getMessage());
            }
        });
    }

    private static boolean isNewer(String remote, String local) {
        try {
            String[] r = remote.split("\\.");
            String[] l = local.split("\\.");
            int len = Math.max(r.length, l.length);
            for (int i = 0; i < len; i++) {
                int rv = i < r.length ? Integer.parseInt(r[i].replaceAll("[^0-9]", "")) : 0;
                int lv = i < l.length ? Integer.parseInt(l[i].replaceAll("[^0-9]", "")) : 0;
                if (rv > lv) return true;
                if (rv < lv) return false;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static void showUpdateDialog(Activity act, String ver, String notes, String url) {
        if (act.isFinishing()) return;
        new AlertDialog.Builder(act)
                .setTitle("Update tersedia: v" + ver)
                .setMessage((notes == null || notes.isEmpty()) ? "Versi baru GuardPulse sudah sedia." : notes)
                .setPositiveButton("Muat turun & Pasang", (d, w) -> downloadAndInstall(act, url, ver))
                .setNegativeButton("Nanti", null)
                .show();
    }

    private static void downloadAndInstall(Activity act, String url, String ver) {
        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_SOURCE_SETTINGS)
                    .setData(Uri.parse("package:" + act.getPackageName())));
            Toast.makeText(act, "Benarkan pasang dari sumber ini, kemudian cuba semula", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle("GuardPulse v" + ver);
            req.setDescription("Memuat turun update...");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "GuardPulse-v" + ver + ".apk");
            final DownloadManager dm = (DownloadManager) act.getSystemService(Context.DOWNLOAD_SERVICE);
            final long id = dm.enqueue(req);
            final Context app = act.getApplicationContext();
            BroadcastReceiver done = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return;
                    try { app.unregisterReceiver(this); } catch (Exception ignored) { }
                    Uri u = dm.getUriForDownloadedFile(id);
                    if (u == null) return;
                    try {
                        c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (Exception ignored) { }
                }
            };
            ContextCompat.registerReceiver(app, done, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED);
            Toast.makeText(act, "Memuat turun... installer akan dibuka sendiri. Jika tidak, tekan notifikasi muat turun.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        }
    }

    private static void toast(Activity act, String msg) {
        MAIN.post(() -> Toast.makeText(act, msg, Toast.LENGTH_SHORT).show());
    }
}
