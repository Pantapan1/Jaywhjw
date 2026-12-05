package com.rumblewild.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;
import java.io.File;

public class MainActivity extends Activity implements GameView.HostListener {

    private ConfigManager config;
    private GameView gameView;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        hideSystemUI();

        config = new ConfigManager(this);
        gameView = new GameView(this, config, this);
        setContentView(gameView);

        runStartupUpdateCheck();
    }

    private void runStartupUpdateCheck() {
        GitHubUpdater.checkUpdates(this, config, new GitHubUpdater.UpdateCallback() {
            @Override
            public void onStatus(String status, int progress) {
                gameView.setSplashStatus(status, progress);
            }

            @Override
            public void onApkUpdateAvailable(String newVersion, String changelog, String apkUrl) {
                ui.post(() -> showApkUpdateDialog(newVersion, changelog, apkUrl));
            }

            @Override
            public void onOtaUpdated(int newConfigVersion) {
                ui.post(() -> {
                    Toast.makeText(MainActivity.this, "Загружен OTA-патч #" + newConfigVersion + "!", Toast.LENGTH_LONG).show();
                    ui.postDelayed(() -> gameView.enterMenu(), 900);
                });
            }

            @Override
            public void onUpToDate() {
                ui.postDelayed(() -> gameView.enterMenu(), 900);
            }

            @Override
            public void onError(String message) {
                ui.postDelayed(() -> gameView.enterMenu(), 900);
            }
        });
    }

    private void showApkUpdateDialog(String newVersion, String changelog, String apkUrl) {
        new AlertDialog.Builder(this)
                .setTitle("Доступно обновление v" + newVersion)
                .setMessage(changelog)
                .setCancelable(false)
                .setPositiveButton("Обновить сейчас", (d, w) -> startApkDownload(apkUrl))
                .setNegativeButton("Позже", (d, w) -> gameView.enterMenu())
                .show();
    }

    private void startApkDownload(String apkUrl) {
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Скачивание обновления...")
                .setView(pb)
                .setCancelable(false)
                .show();

        GitHubUpdater.downloadApk(this, apkUrl, new GitHubUpdater.DownloadCallback() {
            @Override
            public void onProgress(int percent) {
                ui.post(() -> pb.setProgress(percent));
            }

            @Override
            public void onDownloaded(File apkFile) {
                ui.post(() -> {
                    dlg.dismiss();
                    GitHubUpdater.installApk(MainActivity.this, apkFile);
                });
            }

            @Override
            public void onError(String message) {
                ui.post(() -> {
                    dlg.dismiss();
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                    gameView.enterMenu();
                });
            }
        });
    }

    @Override
    public void onRequestDevPanel() {
        ui.post(() -> {
            EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            input.setHint("PIN разработчика (по умолчанию 1337)");

            new AlertDialog.Builder(this)
                    .setTitle("Панель разработчика")
                    .setView(input)
                    .setPositiveButton("Войти", (d, w) -> {
                        if (input.getText().toString().trim().equals(config.getDevPin())) {
                            startActivity(new Intent(this, DevPanelActivity.class));
                        } else {
                            Toast.makeText(this, "Неверный PIN", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
        });
    }

    @Override
    public void onRequestManualUpdateCheck() {
        ui.post(() -> Toast.makeText(this, "Проверяю обновления на GitHub...", Toast.LENGTH_SHORT).show());
        GitHubUpdater.checkUpdates(this, config, new GitHubUpdater.UpdateCallback() {
            @Override public void onStatus(String status, int progress) {}
            @Override public void onApkUpdateAvailable(String v, String log, String url) {
                ui.post(() -> showApkUpdateDialog(v, log, url));
            }
            @Override public void onOtaUpdated(int ver) {
                ui.post(() -> Toast.makeText(MainActivity.this, "Баланс обновлён до OTA #" + ver + "!", Toast.LENGTH_LONG).show());
            }
            @Override public void onUpToDate() {
                ui.post(() -> Toast.makeText(MainActivity.this, "Установлена актуальная версия!", Toast.LENGTH_SHORT).show());
            }
            @Override public void onError(String message) {
                ui.post(() -> Toast.makeText(MainActivity.this, "Ошибка: " + message, Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        config.load();
        gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        gameView.pause();
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
    }
}
