package com.revc.game;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.widget.Toast;

import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Actividad principal del juego.
 *
 * Le indica al motor nativo (via el argumento "--dir", que ya soporta en
 * todas las plataformas) que busque los archivos del juego (data/, models/,
 * audio/, anim/, etc.) en una carpeta simple y visible en cualquier
 * explorador de archivos: el almacenamiento interno del dispositivo,
 * carpeta "reVC" (por ej. "Almacenamiento interno/reVC").
 *
 * Evita depender de Android/data/com.revc.game/files o de un OBB, que la
 * mayoría de usuarios no sabe ubicar ni gestionar.
 */
public class GameActivity extends SDLActivity {

    /**
     * Nombre de la carpeta con los archivos del juego, en la raíz del almacenamiento
     * interno. Viene de BuildConfig (ver productFlavors en build.gradle) para que
     * cada edición (standard, longnight, ...) use su propia carpeta sin tocar la
     * de las demás -- son apps instaladas por separado (applicationId distinto).
     */
    public static final String GAME_FOLDER_NAME = BuildConfig.GAME_FOLDER_NAME;

    private static final int REQUEST_LEGACY_STORAGE_PERMISSION = 1001;

    public static File getGameDir() {
        File dir = new File(Environment.getExternalStorageDirectory(), GAME_FOLDER_NAME);
        // Fall back to a folder named "reVC" when it already holds the game data.
        if (!new File(dir, "data/gta_vc.dat").exists()) {
            File alt = new File(Environment.getExternalStorageDirectory(), "reVC");
            if (new File(alt, "data/gta_vc.dat").exists())
                return alt;
        }
        return dir;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Android exige llamar a super.onCreate() siempre, sin importar qué
        // rama tomemos después (si no, ActivityThread tira
        // SuperNotCalledException y la app crashea antes de mostrar nada).
        // SDLActivity.onCreate() carga las libs nativas y prepara la
        // superficie, pero el hilo nativo (SDLThread, donde arranca
        // realmente el motor) no se lanza ahí -- se lanza recién en
        // handleNativeState() cuando la superficie está lista Y onResume()
        // ya se llamó. Por eso, si falta el permiso, alcanza con hacer
        // finish() antes de que la activity llegue a onResume(): la
        // superficie nunca se vuelve válida y el motor nunca llega a
        // intentar leer archivos que no puede.
        super.onCreate(savedInstanceState);

        File gameDir = getGameDir();
        if (!gameDir.exists()) {
            gameDir.mkdirs();
        }

        if (!hasFullStorageAccess()) {
            requestFullStorageAccess();
            // El usuario reabre la app luego de conceder el permiso.
            finish();
            return;
        }

        ensureGameControllerDb(gameDir);
        applyRenderResolution();

        // Draw the game (and our touch controls) behind the camera cutout
        // consistently in landscape, instead of the system letterboxing
        // around it -- our TouchControlsView reads the actual safe-area
        // insets and steers controls clear of it either way, but the game
        // view itself should still fill the whole screen.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        // libreVC.so is already loaded at this point (loadLibraries(), called
        // from within super.onCreate(), just did it), so TouchControlsView's
        // native methods resolve fine without a separate System.loadLibrary.
        mLayout.addView(new TouchControlsView(this),
                new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /**
     * Draws the game at the resolution of the selected graphics mode and lets
     * Android scale it to the screen. 70% gives about half the pixels to draw,
     * which is the biggest speed gain while driving. The touch pad stays at
     * the full screen resolution, so the controls stay sharp.
     */
    private void applyRenderResolution() {
        int percent = GameSettings.getRenderScalePercent(this);
        if (percent >= 100) {
            GameSettings.setActiveRenderScale(1.0f);
            return;
        }

        try {
            DisplayMetrics metrics = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
            int longSide = Math.max(metrics.widthPixels, metrics.heightPixels);
            int shortSide = Math.min(metrics.widthPixels, metrics.heightPixels);
            int renderLong = Math.max(320, Math.round(longSide * percent / 100f / 8f) * 8);
            int renderShort = Math.max(240, Math.round(shortSide * percent / 100f / 8f) * 8);

            mSurface.getHolder().setFixedSize(renderLong, renderShort);
            GameSettings.setActiveRenderScale((float) renderLong / (float) longSide);
            Log.i("reVC", "Render resolution " + renderLong + "x" + renderShort
                    + " (" + percent + "% of " + longSide + "x" + shortSide + ")");
        } catch (Exception e) {
            // If the phone does not accept a fixed surface size, keep full
            // resolution instead of risking a broken picture.
            GameSettings.setActiveRenderScale(1.0f);
            Log.w("reVC", "Could not set render resolution: " + e);
        }
    }

    @Override
    protected String[] getArguments() {
        return new String[]{
                "--dir", getGameDir().getAbsolutePath(),
                "--fps", "60",
                "--lod", String.format(Locale.US, "%.2f", GameSettings.getLodScale(this))
        };
    }

    @Override
    protected String[] getLibraries() {
        // The CMake target is "reVC", so the binary is "libreVC.so".
        // Load SDL, OpenAL and mpg123 first, then the game library.
        return new String[]{"SDL2", "openal", "mpg123", "reVC"};
    }

    /**
     * gamecontrollerdb.txt es la base de mapeos de SDL2 para reconocer
     * mandos físicos (sobre todo Bluetooth genéricos que Android no
     * identifica como "GameController" de por sí -- sin esta base, SDL2 no
     * sabe qué botón físico corresponde a cada botón lógico, D-Pad
     * incluido). No es contenido del juego -- es la base de datos
     * open-source de SDL (https://github.com/mdqinc/SDL_GameControllerDB,
     * licencia MIT), así que la empaquetamos en la app y la copiamos sola
     * a la carpeta del juego si todavía no está, en vez de depender de que
     * el usuario la traiga junto con sus propios archivos.
     */
    private void ensureGameControllerDb(File gameDir) {
        File dst = new File(gameDir, "gamecontrollerdb.txt");
        if (dst.exists()) return;
        try (InputStream in = getAssets().open("gamecontrollerdb.txt");
             OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } catch (IOException e) {
            // No crítico: sin esto, algunos mandos genéricos no se
            // reconocen, pero el juego sigue funcionando con los que sí
            // (y con los controles táctiles) igual.
        }
    }

    private boolean hasFullStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestFullStorageAccess() {
        Toast.makeText(this,
                "Give the app access to all files and open reVC again.\n"
                        + "Copy the game files into: Internal storage/" + GAME_FOLDER_NAME,
                Toast.LENGTH_LONG).show();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_LEGACY_STORAGE_PERMISSION);
        }

        finish();
    }
}
