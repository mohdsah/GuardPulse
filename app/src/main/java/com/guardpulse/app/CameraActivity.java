package com.guardpulse.app;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.File;

/** Kamera dalam app: lalai kamera DEPAN, boleh tukar ke BELAKANG (pilihan diingati). */
public class CameraActivity extends AppCompatActivity {
    PreviewView pv;
    ImageCapture ic;
    ProcessCameraProvider provider;
    SharedPreferences sp;
    File out;
    TextView tvLens;
    boolean back, busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_camera);
        sp = getSharedPreferences("gp", 0);
        String path = getIntent().getStringExtra("out");
        if (path == null) { setResult(RESULT_CANCELED); finish(); return; }
        out = new File(path);
        back = sp.getBoolean("cam_back", false);
        pv = (PreviewView) findViewById(R.id.previewView);
        tvLens = (TextView) findViewById(R.id.camLens);
        findViewById(R.id.camClose).setOnClickListener(v -> { setResult(RESULT_CANCELED); finish(); });
        findViewById(R.id.camSystem).setOnClickListener(v -> { setResult(RESULT_FIRST_USER); finish(); });
        findViewById(R.id.camShot).setOnClickListener(v -> shoot());
        findViewById(R.id.camFlip).setOnClickListener(v -> {
            back = !back;
            sp.edit().putBoolean("cam_back", back).apply();
            bind();
        });
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) start();
        else requestPermissions(new String[]{Manifest.permission.CAMERA}, 33);
    }

    @Override public void onRequestPermissionsResult(int rq, String[] p, int[] r) {
        super.onRequestPermissionsResult(rq, p, r);
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) start();
        else {
            Toast.makeText(this, "Kebenaran kamera diperlukan. Menggunakan kamera sistem.", Toast.LENGTH_LONG).show();
            setResult(RESULT_FIRST_USER); finish();
        }
    }

    void start() {
        final ListenableFuture<ProcessCameraProvider> f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            try { provider = f.get(); bind(); }
            catch (Exception e) { Toast.makeText(this, "Kamera gagal dibuka", Toast.LENGTH_LONG).show(); setResult(RESULT_FIRST_USER); finish(); }
        }, ContextCompat.getMainExecutor(this));
    }

    void bind() {
        if (provider == null) return;
        provider.unbindAll();
        Preview p = new Preview.Builder().build();
        p.setSurfaceProvider(pv.getSurfaceProvider());
        ic = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();
        try {
            provider.bindToLifecycle(this, back ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA, p, ic);
        } catch (Exception e) {
            // kamera yang dipilih tiada pada telefon - cuba yang satu lagi
            back = !back;
            try {
                provider.unbindAll();
                p = new Preview.Builder().build();
                p.setSurfaceProvider(pv.getSurfaceProvider());
                ic = new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();
                provider.bindToLifecycle(this, back ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA, p, ic);
            } catch (Exception e2) {
                Toast.makeText(this, "Kamera gagal dibuka", Toast.LENGTH_LONG).show();
                setResult(RESULT_FIRST_USER); finish(); return;
            }
        }
        tvLens.setText(back ? "KAMERA BELAKANG" : "KAMERA DEPAN");
    }

    void shoot() {
        if (ic == null || busy) return;
        busy = true;
        ic.takePicture(new ImageCapture.OutputFileOptions.Builder(out).build(), ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override public void onImageSaved(ImageCapture.OutputFileResults r) { setResult(RESULT_OK); finish(); }
                    @Override public void onError(ImageCaptureException e) {
                        busy = false;
                        Toast.makeText(CameraActivity.this, "Gagal ambil gambar, cuba lagi", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
