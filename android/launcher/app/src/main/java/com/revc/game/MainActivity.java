package com.revc.game;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.revc.game.databinding.ActivityMainBinding;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Launcher: finds the game data on the phone and starts the game.
 * The game data is not in the APK. The user copies it to internal storage,
 * for example to /storage/emulated/0/VCGameData.
 * If the game crashed on the last start, its crash report is shown first.
 */
public class MainActivity extends AppCompatActivity {

    private static final String EXTRA_STORAGE_ROOT = "storage_root";
    private static final int REQUEST_STORAGE = 1;
    private static final int MAX_REPORT_CHARS = 12000;

    private ActivityMainBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean started;
    private boolean searching;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.grantButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestStorageAccess();
            }
        });
        binding.checkButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                findDataAndStart();
            }
        });

        findDataAndStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The user may come back from the app settings after allowing access.
        if (started) {
            started = false;
            findDataAndStart();
        }
    }

    private void findDataAndStart() {
        if (searching)
            return;
        searching = true;

        binding.progress.setVisibility(View.VISIBLE);
        binding.statusText.setText(R.string.status_searching);
        binding.grantButton.setVisibility(View.GONE);
        binding.checkButton.setVisibility(View.GONE);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final String root = GameAssets.findRoot(getApplicationContext());
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        searching = false;
                        if (root != null)
                            showLastCrashOrStart(root);
                        else
                            showNeedData();
                    }
                });
            }
        }, "GameDataFinder").start();
    }

    /** Shows the folder the user must fill, and the access button. */
    private void showNeedData() {
        LogFile.append(GameAssets.suggestedPath(), "No game data found");
        binding.progress.setVisibility(View.GONE);
        boolean access = hasStorageAccess();
        if (access) {
            binding.statusText.setText(getString(R.string.status_need_data,
                    GameAssets.suggestedPath()));
            binding.grantButton.setVisibility(View.GONE);
        } else {
            binding.statusText.setText(getString(R.string.status_no_access,
                    GameAssets.suggestedPath()));
            binding.grantButton.setVisibility(View.VISIBLE);
        }
        binding.checkButton.setVisibility(View.VISIBLE);
    }

    private boolean hasStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (Throwable t) {
                return false;
            }
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception ignored) {
                }
            }
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[] {
                            Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                    }, REQUEST_STORAGE);
        }
        started = true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_STORAGE) {
            findDataAndStart();
        }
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
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "?";
        LogFile.append(storageRoot, "Start the game. Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")"
                + ", ABI " + abi
                + ", " + Build.MANUFACTURER + " " + Build.MODEL);

        Intent intent = new Intent(this, SDLActivity.class);
        intent.putExtra(EXTRA_STORAGE_ROOT, storageRoot);
        startActivity(intent);
        finish();
    }
}
