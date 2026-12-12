package com.revc.game;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.revc.game.databinding.ActivityMainBinding;

import org.libsdl.app.SDLActivity;

/**
 * Launcher: unpacks the bundled game data on the first start, then
 * starts the game activity with the path of that data.
 */
public class MainActivity extends AppCompatActivity {

    private static final String EXTRA_STORAGE_ROOT = "storage_root";

    private ActivityMainBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String installed = GameAssets.installedRoot(this);
        if (installed != null) {
            startGame(installed);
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

    private void startGame(String storageRoot) {
        Intent intent = new Intent(this, SDLActivity.class);
        intent.putExtra(EXTRA_STORAGE_ROOT, storageRoot);
        startActivity(intent);
        finish();
    }
}
