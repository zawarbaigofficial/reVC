package com.revc.game;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Start screen.
 *
 * This screen stays open. It shows if the game data is in place and if the
 * phone gives the app access to the files. The game then starts only when the
 * user taps the button, so the app never closes by itself on start.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_LEGACY_STORAGE_PERMISSION = 1001;

    private TextView statusView;
    private Button accessButton;
    private Button startButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        installCrashLogHandler();
        note("LAUNCHER: start screen opened");

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#101418"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("reVC Mobile");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextColor(Color.parseColor("#C8D0D8"));
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        statusView.setPadding(0, dp(16), 0, dp(16));
        root.addView(statusView);

        accessButton = new Button(this);
        accessButton.setText("GIVE FILE ACCESS");
        accessButton.setOnClickListener(v -> openAllFilesSettings());
        root.addView(accessButton);

        startButton = new Button(this);
        startButton.setText("START GAME");
        startButton.setOnClickListener(v -> startGame());
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        startParams.topMargin = dp(12);
        root.addView(startButton, startParams);

        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#8899A6"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hint.setPadding(0, dp(20), 0, 0);
        hint.setGravity(Gravity.START);
        hint.setText("Put the game files in the folder VCDATA in the internal storage.\n"
                + "The folder must have: data, models, audio, anim, txd, text.");
        root.addView(hint);

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        File gameDir = GameActivity.getGameDir();
        boolean hasData = new File(gameDir, "data/gta_vc.dat").exists();
        boolean access = hasFullStorageAccess();

        note("LAUNCHER: folder=" + gameDir + " data=" + hasData + " access=" + access);

        StringBuilder text = new StringBuilder();
        text.append("Game folder: ").append(gameDir.getAbsolutePath()).append("\n\n");
        text.append(hasData ? "Game data: FOUND" : "Game data: NOT FOUND").append("\n\n");
        text.append(access ? "File access: ALLOWED" : "File access: NOT ALLOWED");
        statusView.setText(text.toString());

        accessButton.setVisibility(access ? TextView.GONE : TextView.VISIBLE);
        startButton.setEnabled(access && hasData);
    }

    private void startGame() {
        if (!hasFullStorageAccess()) {
            Toast.makeText(this, "First give the app access to all files.", Toast.LENGTH_LONG).show();
            openAllFilesSettings();
            return;
        }
        if (!new File(GameActivity.getGameDir(), "data/gta_vc.dat").exists()) {
            Toast.makeText(this, "No game data in " + GameActivity.getGameDir().getAbsolutePath(),
                    Toast.LENGTH_LONG).show();
            return;
        }
        note("LAUNCHER: starting the game");
        startActivity(new Intent(this, GameActivity.class));
    }

    private void openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                    return;
                } catch (Exception ignored) {
                }
            }
            Toast.makeText(this, "Open Settings > Apps > reVC Mobile > Special access > All files.",
                    Toast.LENGTH_LONG).show();
        } else {
            androidx.core.app.ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_LEGACY_STORAGE_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refresh();
    }

    private boolean hasFullStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Writes any Java crash to the game folder, so the next report has a reason.
     */
    private void installCrashLogHandler() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            writeCrash(error);
            if (previous != null) {
                previous.uncaughtException(thread, error);
            }
        });
    }

    private void writeCrash(Throwable error) {
        File dir = GameActivity.getGameDir();
        if (!dir.exists()) {
            dir.mkdirs();
        }
        try (PrintWriter out = new PrintWriter(new FileWriter(new File(dir, "crash_java.txt"), true))) {
            out.println("[" + stamp() + "] " + error);
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            out.println(trace.toString());
        } catch (Exception ignored) {
        }
    }

    private void note(String line) {
        Log.i("reVC", line);
        File dir = GameActivity.getGameDir();
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        try (FileWriter out = new FileWriter(new File(dir, "app_log.txt"), true)) {
            out.write("[" + stamp() + "] " + line + "\n");
        } catch (Exception ignored) {
        }
    }

    private static String stamp() {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
