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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import java.io.File;

public class MainActivity extends Activity implements GameView.HostListener {

    private ConfigManager config;
    private PlayerProfile profile;
    private OnlineClient online;
    private GameView gameView;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        hideSystemUI();

        config = new ConfigManager(this);
        profile = new PlayerProfile(this);
        online = new OnlineClient();
        gameView = new GameView(this, config, profile, online, this);
        setContentView(gameView);

        runStartupUpdateCheck();
    }

    private void runStartupUpdateCheck() {
        GitHubUpdater.checkUpdates(this, config, new GitHubUpdater.UpdateCallback() {
            @Override public void onStatus(String status, int progress) { gameView.setSplashStatus(status, progress); }
            @Override public void onApkUpdateAvailable(String v, String log, String url) { ui.post(() -> showApkUpdateDialog(v, log, url)); }
            @Override public void onOtaUpdated(int ver) {
                ui.post(() -> {
                    Toast.makeText(MainActivity.this, "Установлен OTA-патч #" + ver + "!", Toast.LENGTH_LONG).show();
                    ui.postDelayed(() -> gameView.enterLobby(), 850);
                });
            }
            @Override public void onUpToDate() { ui.postDelayed(() -> gameView.enterLobby(), 850); }
            @Override public void onError(String msg) { ui.postDelayed(() -> gameView.enterLobby(), 850); }
        });
    }

    private void showApkUpdateDialog(String newVersion, String changelog, String apkUrl) {
        new AlertDialog.Builder(this)
                .setTitle("Доступно обновление v" + newVersion)
                .setMessage(changelog)
                .setCancelable(false)
                .setPositiveButton("Обновить сейчас", (d, w) -> startApkDownload(apkUrl))
                .setNegativeButton("Позже", (d, w) -> gameView.enterLobby())
                .show();
    }

    private void startApkDownload(String apkUrl) {
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Скачивание APK...").setView(pb).setCancelable(false).show();
        GitHubUpdater.downloadApk(this, apkUrl, new GitHubUpdater.DownloadCallback() {
            @Override public void onProgress(int percent) { ui.post(() -> pb.setProgress(percent)); }
            @Override public void onDownloaded(File apkFile) { ui.post(() -> { dlg.dismiss(); GitHubUpdater.installApk(MainActivity.this, apkFile); }); }
            @Override public void onError(String msg) { ui.post(() -> { dlg.dismiss(); onShowToast(msg); gameView.enterLobby(); }); }
        });
    }

    @Override
    public void onRequestDevPanel() {
        ui.post(() -> {
            EditText input = new EditText(this);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            input.setHint("PIN разработчика (по умолчанию 1337)");
            new AlertDialog.Builder(this)
                    .setTitle("🛠 Панель разработчика")
                    .setView(input)
                    .setPositiveButton("Войти", (d, w) -> {
                        if (input.getText().toString().trim().equals(config.getDevPin())) {
                            startActivity(new Intent(this, DevPanelActivity.class));
                        } else {
                            onShowToast("Неверный PIN");
                        }
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
        });
    }

    @Override
    public void onRequestOnlineRoomDialog() {
        ui.post(() -> {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(36, 20, 36, 10);
            EditText etNick = new EditText(this); etNick.setHint("Твой ник"); etNick.setText(profile.playerName);
            EditText etRoom = new EditText(this); etRoom.setHint("Код комнаты (например: WILD1)"); etRoom.setText(config.defaultRoom);
            box.addView(etNick); box.addView(etRoom);
            new AlertDialog.Builder(this)
                    .setTitle("🌐 Онлайн-комната (" + config.region + ")")
                    .setView(box)
                    .setPositiveButton("Подключиться", (d, w) -> {
                        profile.playerName = etNick.getText().toString().trim();
                        profile.save();
                        config.defaultRoom = etRoom.getText().toString().trim().toUpperCase();
                        online.connect(config.onlineServerUrl, config.defaultRoom, profile.playerName, profile.selectedHeroId, new OnlineClient.Listener() {
                            @Override public void onConnected(String id, String room, int team) { onShowToast("Подключено к комнате " + room + "!"); }
                            @Override public void onRemoteFire(String pid, float ang, boolean sup) {}
                            @Override public void onDisconnected(String reason) { onShowToast("Онлайн отключён: " + reason); }
                        });
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
        });
    }

    @Override
    public void onRequestManualUpdateCheck() {
        onShowToast("Проверяю обновления на GitHub...");
        GitHubUpdater.checkUpdates(this, config, new GitHubUpdater.UpdateCallback() {
            @Override public void onStatus(String s, int p) {}
            @Override public void onApkUpdateAvailable(String v, String log, String url) { ui.post(() -> showApkUpdateDialog(v, log, url)); }
            @Override public void onOtaUpdated(int ver) { ui.post(() -> { gameView.reloadAssets(); onShowToast("OTA-патч #" + ver + " загружен!"); }); }
            @Override public void onUpToDate() { onShowToast("Установлена последняя версия!"); }
            @Override public void onError(String msg) { onShowToast("Ошибка: " + msg); }
        });
    }

    @Override
    public void onShowToast(String msg) {
        ui.post(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        config.load();
        gameView.reloadAssets();
        gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        gameView.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        online.disconnect();
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
    }
}
