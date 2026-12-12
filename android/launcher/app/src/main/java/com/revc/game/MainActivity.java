package com.revc.game;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.revc.game.databinding.ActivityMainBinding;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Launcher: unpacks the bundled game data on the first start, then
 * starts the game activity with the path of that data.
 * If the game crashed on the last start, its crash report is shown first.
 */
public class MainActivity extends AppCompatActivity {

    private static final String EXTRA_STORAGE_ROOT = "storage_root";
    private static final int MAX_REPORT_CHARS = 12000;

    private ActivityMainBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String installed = GameAssets.installedRoot(this);
        if (installed != null) {
            showLastCrashOrStart(installed);
            return;
        }

        binding.progress.setIndeterminate(true);
        binding.statusText.setText(R.string.status_preparing);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String root = GameAssets.install(MainActivity.this, new GameAssets.ProgressListener() {
                        @Override
                        public void onProgress(final int percent, final String message) {
                            handler.post(new Runnable() {
                                @Override
                                public void run() {
                                    binding.progress.setIndeterminate(percent <= 0);
                                    binding.progress.setProgress(percent);
                                    binding.statusText.setText(message);
                                }
                            });
                        }
                    });
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            startGame(root);
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            binding.progress.setVisibility(View.GONE);
                            binding.statusText.setText(getString(R.string.status_failed, e.getMessage()));
                        }
                    });
                }
            }
        }, "GameAssetsInstaller").start();
    }

    /** Shows the crash report of the last run, or starts the game. */
    private void showLastCrashOrStart(final String storageRoot) {
        final File report = new File(storageRoot, "crash_log.txt");
        if (!report.isFile()) {
            startGame(storageRoot);
            return;
        }

        String text = readText(report);
        new AlertDialog.Builder(this)
                .setTitle(R.string.crash_title)
                .setMessage(text)
                .setPositiveButton(R.string.crash_start, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startGame(storageRoot);
                    }
                })
                .setNegativeButton(R.string.crash_clear, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        report.delete();
                        startGame(storageRoot);
                    }
                })
                .setCancelable(false)
                .show();
    }

    private static String readText(File file) {
        StringBuilder sb = new StringBuilder();
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) > 0 && sb.length() < MAX_REPORT_CHARS)
                sb.append(new String(buffer, 0, read, "UTF-8"));
        } catch (IOException e) {
            return "Could not read " + file.getName();
        }
        if (sb.length() == 0)
            return "Empty report";
        if (sb.length() > MAX_REPORT_CHARS)
            return sb.substring(sb.length() - MAX_REPORT_CHARS);
        return sb.toString();
    }

    private void startGame(String storageRoot) {
        Intent intent = new Intent(this, SDLActivity.class);
        intent.putExtra(EXTRA_STORAGE_ROOT, storageRoot);
        startActivity(intent);
        finish();
    }
}
