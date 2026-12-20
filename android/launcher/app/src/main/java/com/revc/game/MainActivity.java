package com.revc.game;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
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
 * Start screen with a Vice City sunset look.
 *
 * It shows if the game data, file access and MP3 songs are ready, lets the
 * player pick a graphics mode for their phone, and starts the game on a tap.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_LEGACY_STORAGE_PERMISSION = 1001;

    private static final int COLOR_GREEN = Color.parseColor("#6EF2A5");
    private static final int COLOR_RED = Color.parseColor("#FF7A90");
    private static final int COLOR_AMBER = Color.parseColor("#FFD36B");
    private static final int COLOR_CYAN = Color.parseColor("#6FE7FF");
    private static final int COLOR_DARK_TEXT = Color.parseColor("#FF120A2A");
    private static final int COLOR_SOFT = Color.parseColor("#CCFFFFFF");
    private static final int COLOR_DIM = Color.parseColor("#99FFFFFF");

    private TextView dataValue;
    private TextView accessValue;
    private TextView mp3Value;
    private TextView folderView;
    private TextView profileDescription;
    private Button accessButton;
    private Button startButton;
    private final Button[] profileButtons = new Button[GameSettings.PROFILE_COUNT];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        installCrashLogHandler();
        note("LAUNCHER: start screen opened");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor("#08031C"));
            getWindow().setNavigationBarColor(Color.parseColor("#05030F"));
        }

        FrameLayout wrapper = new FrameLayout(this);
        wrapper.addView(new ViceBackdropView(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        wrapper.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(18), dp(34), dp(18), dp(26));
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Header ---------------------------------------------------------
        TextView badge = new TextView(this);
        badge.setText("ANDROID EDITION");
        badge.setTextColor(Color.parseColor("#FFD9F7FF"));
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setLetterSpacing(0.18f);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(14), dp(6), dp(14), dp(6));
        badge.setBackground(makePill(Color.parseColor("#3322D3EE"), Color.parseColor("#804DE8FF")));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeParams.bottomMargin = dp(10);
        root.addView(badge, badgeParams);

        TextView title = new TextView(this);
        title.setText("reVC");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 60);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.02f);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(22f, 0f, 4f, Color.parseColor("#B3FF2E93"));
        root.addView(title);

        View accentBar = new View(this);
        accentBar.setBackground(makeAccentBar());
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(dp(72), dp(4));
        barParams.topMargin = dp(2);
        barParams.bottomMargin = dp(12);
        root.addView(accentBar, barParams);

        TextView subtitle = new TextView(this);
        subtitle.setText("Vice City on your phone");
        subtitle.setTextColor(COLOR_SOFT);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        subtitle.setLetterSpacing(0.04f);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"));
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.bottomMargin = dp(20);
        root.addView(subtitle, subtitleParams);

        // --- Main glass card ------------------------------------------------
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(makeGlassCard());
        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.addView(sectionLabel("GAME STATUS"));

        LinearLayout statusPanel = new LinearLayout(this);
        statusPanel.setOrientation(LinearLayout.VERTICAL);
        statusPanel.setPadding(dp(14), dp(4), dp(14), dp(4));
        statusPanel.setBackground(makeGlassPanel());
        LinearLayout.LayoutParams panelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.topMargin = dp(10);
        card.addView(statusPanel, panelParams);

        dataValue = addStatusRow(statusPanel, "Game data", COLOR_CYAN);
        addDivider(statusPanel);
        accessValue = addStatusRow(statusPanel, "File access", COLOR_AMBER);
        addDivider(statusPanel);
        mp3Value = addStatusRow(statusPanel, "MP3 songs", COLOR_CYAN);

        folderView = new TextView(this);
        folderView.setTextColor(COLOR_DIM);
        folderView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        folderView.setPadding(dp(4), dp(9), dp(4), 0);
        card.addView(folderView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Graphics mode --------------------------------------------------
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sectionParams.topMargin = dp(20);
        card.addView(sectionLabel("GRAPHICS MODE"), sectionParams);

        LinearLayout profileRow = new LinearLayout(this);
        profileRow.setOrientation(LinearLayout.HORIZONTAL);
        profileRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams profileRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        profileRowParams.topMargin = dp(10);
        card.addView(profileRow, profileRowParams);

        for (int i = 0; i < GameSettings.PROFILE_COUNT; i++) {
            final int profile = i;
            Button chip = new Button(this);
            chip.setText(GameSettings.getProfileName(profile));
            chip.setAllCaps(true);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setLetterSpacing(0.04f);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, 0, 0, 0);
            chip.setMinWidth(0);
            chip.setMinimumWidth(0);
            chip.setMinHeight(0);
            chip.setMinimumHeight(0);
            chip.setIncludeFontPadding(false);
            chip.setStateListAnimator(null);
            chip.setOnClickListener(v -> selectProfile(profile));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
            chipParams.leftMargin = dp(4);
            chipParams.rightMargin = dp(4);
            profileRow.addView(chip, chipParams);
            profileButtons[i] = chip;
        }

        profileDescription = new TextView(this);
        profileDescription.setTextColor(COLOR_SOFT);
        profileDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        profileDescription.setLineSpacing(dp(2), 1f);
        profileDescription.setPadding(dp(4), dp(9), dp(4), 0);
        card.addView(profileDescription, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- Buttons --------------------------------------------------------
        startButton = new Button(this);
        startButton.setText("START GAME");
        startButton.setAllCaps(true);
        startButton.setTextColor(COLOR_DARK_TEXT);
        startButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        startButton.setTypeface(Typeface.DEFAULT_BOLD);
        startButton.setLetterSpacing(0.08f);
        startButton.setIncludeFontPadding(false);
        startButton.setPadding(dp(12), 0, dp(12), 0);
        startButton.setMinHeight(0);
        startButton.setMinimumHeight(0);
        startButton.setStateListAnimator(null);
        startButton.setBackground(makePrimaryButton());
        startButton.setOnClickListener(v -> startGame());
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        startParams.topMargin = dp(20);
        card.addView(startButton, startParams);

        accessButton = new Button(this);
        accessButton.setText("GIVE FILE ACCESS");
        accessButton.setAllCaps(true);
        accessButton.setTextColor(Color.WHITE);
        accessButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        accessButton.setTypeface(Typeface.DEFAULT_BOLD);
        accessButton.setLetterSpacing(0.05f);
        accessButton.setIncludeFontPadding(false);
        accessButton.setPadding(dp(12), 0, dp(12), 0);
        accessButton.setMinHeight(0);
        accessButton.setMinimumHeight(0);
        accessButton.setStateListAnimator(null);
        accessButton.setBackground(makeSecondaryButton());
        accessButton.setOnClickListener(v -> openAllFilesSettings());
        LinearLayout.LayoutParams accessParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        accessParams.topMargin = dp(10);
        card.addView(accessButton, accessParams);

        // --- Tips -----------------------------------------------------------
        LinearLayout tipsPanel = new LinearLayout(this);
        tipsPanel.setOrientation(LinearLayout.VERTICAL);
        tipsPanel.setPadding(dp(16), dp(14), dp(16), dp(14));
        tipsPanel.setBackground(makeGlassPanel());
        LinearLayout.LayoutParams tipsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tipsParams.topMargin = dp(14);
        root.addView(tipsPanel, tipsParams);

        tipsPanel.addView(sectionLabel("HOW TO SET UP"));
        TextView tips = new TextView(this);
        tips.setText("1  Copy the game files to Internal storage/VCDATA.\n"
                + "2  Put your .mp3 songs in VCDATA/MP3.\n"
                + "3  In a car, press RADIO until the MP3 station plays.");
        tips.setTextColor(COLOR_SOFT);
        tips.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tips.setLineSpacing(dp(4), 1f);
        tips.setPadding(0, dp(8), 0, 0);
        tipsPanel.addView(tips);

        TextView footer = new TextView(this);
        footer.setText("Version " + BuildConfig.VERSION_NAME + "  -  Smooth by default");
        footer.setTextColor(COLOR_DIM);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(14);
        root.addView(footer, footerParams);

        refreshProfileSelection();
        setContentView(wrapper);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void selectProfile(int profile) {
        if (GameSettings.getProfile(this) == profile) return;
        GameSettings.setProfile(this, profile);
        refreshProfileSelection();
        note("LAUNCHER: graphics profile=" + GameSettings.getProfileName(profile));
    }

    private void refreshProfileSelection() {
        int active = GameSettings.getProfile(this);
        for (int i = 0; i < profileButtons.length; i++) {
            boolean selected = (i == active);
            Button chip = profileButtons[i];
            chip.setBackground(makeProfileChip(selected));
            chip.setTextColor(selected ? COLOR_DARK_TEXT : Color.WHITE);
        }
        profileDescription.setText(GameSettings.getProfileDescription(active));
    }

    private void refresh() {
        File gameDir = GameActivity.getGameDir();
        boolean hasData = new File(gameDir, "data/gta_vc.dat").exists();
        boolean access = hasFullStorageAccess();

        int mp3Count = countMp3Files(gameDir, 0);
        note("LAUNCHER: version=" + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE
                + ") folder=" + gameDir + " data=" + hasData + " access=" + access
                + " mp3=" + mp3Count + " profile=" + GameSettings.getProfileName(GameSettings.getProfile(this)));

        dataValue.setText(hasData ? "READY" : "MISSING");
        dataValue.setTextColor(hasData ? COLOR_GREEN : COLOR_RED);
        accessValue.setText(access ? "ALLOWED" : "NOT ALLOWED");
        accessValue.setTextColor(access ? COLOR_GREEN : COLOR_AMBER);

        if (mp3Count > 0) {
            mp3Value.setText(mp3Count + (mp3Count == 1 ? " SONG READY" : " SONGS READY"));
            mp3Value.setTextColor(COLOR_CYAN);
        } else {
            mp3Value.setText("NONE FOUND");
            mp3Value.setTextColor(COLOR_AMBER);
        }

        folderView.setText("Folder: " + gameDir.getAbsolutePath());

        accessButton.setVisibility(access ? View.GONE : View.VISIBLE);
        startButton.setEnabled(access && hasData);
        startButton.setAlpha((access && hasData) ? 1f : 0.45f);
    }

    private TextView addStatusRow(LinearLayout parent, String label, int dotColor) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));

        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(dotColor);
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotParams.rightMargin = dp(10);
        row.addView(dot, dotParams);

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(COLOR_SOFT);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView value = new TextView(this);
        value.setText("...");
        value.setTextColor(Color.WHITE);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        value.setLetterSpacing(0.04f);
        value.setGravity(Gravity.END);
        row.addView(value, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return value;
    }

    private void addDivider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(Color.parseColor("#22FFFFFF"));
        parent.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
    }

    private TextView sectionLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.parseColor("#B8FFFFFF"));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setLetterSpacing(0.16f);
        return label;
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

    private Drawable makeRipple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#66FFFFFF")), content, null);
    }

    private Drawable makeAccentBar() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#FF4D9A"), Color.parseColor("#FFFFA24D")});
        d.setCornerRadius(dp(2));
        return d;
    }

    private Drawable makePill(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(30));
        d.setColor(fill);
        d.setStroke(dp(1), stroke);
        return d;
    }

    private Drawable makeGlassCard() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#8C160D36"), Color.parseColor("#7308051A")});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(28));
        d.setStroke(dp(1), Color.parseColor("#59FFFFFF"));
        return d;
    }

    private Drawable makeGlassPanel() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(18));
        d.setColor(Color.parseColor("#4D060314"));
        d.setStroke(dp(1), Color.parseColor("#26FFFFFF"));
        return d;
    }

    private Drawable makeProfileChip(boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(14));
        if (selected) {
            d.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            d.setColors(new int[]{Color.parseColor("#FF5FA2"), Color.parseColor("#FFB36B")});
        } else {
            d.setColor(Color.parseColor("#33000000"));
            d.setStroke(dp(1), Color.parseColor("#40FFFFFF"));
        }
        return makeRipple(d);
    }

    private Drawable makePrimaryButton() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#6EF2A5"), Color.parseColor("#5BE3FF")});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(20));
        return makeRipple(d);
    }

    private Drawable makeSecondaryButton() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#99FF4D9A"), Color.parseColor("#99FF8A5B")});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(dp(18));
        d.setStroke(dp(1), Color.parseColor("#66FFFFFF"));
        return makeRipple(d);
    }
}
