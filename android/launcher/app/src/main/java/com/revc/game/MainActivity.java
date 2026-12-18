package com.revc.game;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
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

        getWindow().setBackgroundDrawable(makeWindowBackground());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(20);
        root.setPadding(pad, dp(32), pad, dp(32));
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Glass title card.
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(24), dp(24), dp(24), dp(24));
        card.setBackground(makeGlassCard());
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dp(8);
        root.addView(card, cardParams);

        TextView title = new TextView(this);
        title.setText("reVC Mobile");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(8f, 0f, 2f, Color.parseColor("#80000000"));
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Vice City on your phone");
        subtitle.setTextColor(Color.parseColor("#D0FFFFFF"));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        card.addView(subtitle);

        statusView = new TextView(this);
        statusView.setTextColor(Color.WHITE);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusView.setPadding(dp(16), dp(16), dp(16), dp(16));
        statusView.setBackground(makeGlassPanel());
        card.addView(statusView);

        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(18);
        card.addView(buttonRow, rowParams);

        accessButton = new Button(this);
        accessButton.setText("GIVE FILE ACCESS");
        accessButton.setTextColor(Color.WHITE);
        accessButton.setBackground(makeGlassButton(Color.parseColor("#FF5A6B")));
        accessButton.setOnClickListener(v -> openAllFilesSettings());
        LinearLayout.LayoutParams accessParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        accessParams.rightMargin = dp(8);
        buttonRow.addView(accessButton, accessParams);

        startButton = new Button(this);
        startButton.setText("START GAME");
        startButton.setTextColor(Color.WHITE);
        startButton.setBackground(makeGlassButton(Color.parseColor("#4CAF50")));
        startButton.setOnClickListener(v -> startGame());
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        startParams.leftMargin = dp(8);
        buttonRow.addView(startButton, startParams);

        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#B0FFFFFF"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hint.setPadding(dp(4), dp(20), dp(4), 0);
        hint.setGravity(Gravity.CENTER);
        hint.setText("Put the game files in the folder VCDATA in the internal storage.\n"
                + "The folder must have: data, models, audio, anim, txd, text.\n"
                + "Put your songs (.mp3) in VCDATA/MP3. In a car press RADIO to switch to MP3.");
        root.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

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

        int mp3Count = countMp3Files(gameDir, 0);
        note("LAUNCHER: version=" + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE
                + ") folder=" + gameDir + " data=" + hasData + " access=" + access + " mp3=" + mp3Count);

        StringBuilder text = new StringBuilder();
        text.append("App version: ").append(BuildConfig.VERSION_NAME)
                .append(" (").append(BuildConfig.VERSION_CODE).append(")\n\n");
        text.append("Game folder\n").append(gameDir.getAbsolutePath()).append("\n\n");
        text.append(hasData ? "Game data: FOUND" : "Game data: NOT FOUND").append("\n");
        text.append(access ? "File access: ALLOWED" : "File access: NOT ALLOWED").append("\n");
        text.append("MP3 files: ").append(mp3Count).append("  (put songs in VCDATA/MP3)");
        statusView.setText(text.toString());

        accessButton.setVisibility(access ? TextView.GONE : TextView.VISIBLE);
        startButton.setEnabled(access && hasData);
        startButton.setAlpha((access && hasData) ? 1f : 0.45f);
        accessButton.setAlpha(access ? 0.45f : 1f);
    }

    // Counts .mp3 files the same way the game does: files in the game folder,
    // in folders with mp3/music/audio in the name, and in their subfolders.
    private int countMp3Files(File dir, int depth) {
        int count = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            if (f.isDirectory()) {
                String n = f.getName().toLowerCase(Locale.US);
                if (n.contains("mp3") || n.contains("music") || n.equals("audio"))
                    count += countMp3Files(f, 1);
                else if (depth > 0)
                    count += countMp3Files(f, depth - 1);
            } else if (f.getName().toLowerCase(Locale.US).endsWith(".mp3")) {
                count++;
            }
        }
        return count;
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

    private android.graphics.drawable.Drawable makeWindowBackground() {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0B1220"), Color.parseColor("#1A2433")});
        return d;
    }

    private android.graphics.drawable.Drawable makeGlassCard() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(22));
        d.setColor(Color.parseColor("#26FFFFFF"));
        d.setStroke(dp(1), Color.parseColor("#55FFFFFF"));
        return d;
    }

    private android.graphics.drawable.Drawable makeGlassPanel() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(16));
        d.setColor(Color.parseColor("#1AFFFFFF"));
        d.setStroke(dp(1), Color.parseColor("#33FFFFFF"));
        return d;
    }

    private android.graphics.drawable.Drawable makeGlassButton(int accent) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(16));
        d.setColor(Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)));
        d.setStroke(dp(1), Color.parseColor("#66FFFFFF"));
        RippleDrawable ripple = new RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#66FFFFFF")), d, null);
        return ripple;
    }
}