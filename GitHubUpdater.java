package com.rumblewild.game;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class GitHubUpdater {

    public interface UpdateCallback {
        void onStatus(String status, int progress);
        void onApkUpdateAvailable(String newVersion, String changelog, String apkUrl);
        void onOtaUpdated(int newConfigVersion);
        void onUpToDate();
        void onError(String message);
    }

    public interface DownloadCallback {
        void onProgress(int percent);
        void onDownloaded(File apkFile);
        void onError(String message);
    }

    public static void checkUpdates(Context ctx, ConfigManager cfg, UpdateCallback cb) {
        new Thread(() -> {
            String repo = cfg.getRepo();
            if (repo == null || !repo.contains("/") || repo.startsWith("YOUR_USER")) {
                cb.onStatus("Оффлайн режим (репозиторий не настроен)", 100);
                cb.onUpToDate();
                return;
            }

            try {
                cb.onStatus("Проверка новой версии APK...", 25);
                String apiUrl = "https://api.github.com/repos/" + repo + "/releases/latest";
                String relBody = httpGet(apiUrl, cfg.getToken());
                if (relBody != null) {
                    JSONObject rel = new JSONObject(relBody);
                    String tag = rel.optString("tag_name", "").replace("v", "").trim();
                    String changelog = rel.optString("body", "Новое обновление Rumble Wild!");
                    String apkUrl = null;
                    JSONArray assets = rel.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.getJSONObject(i);
                            if (a.optString("name", "").endsWith(".apk")) {
                                apkUrl = a.optString("browser_download_url", "");
                                break;
                            }
                        }
                    }
                    if (!tag.isEmpty() && apkUrl != null && !apkUrl.isEmpty()
                            && compareVersions(tag, BuildConfig.VERSION_NAME) > 0) {
                        cb.onStatus("Найдена новая версия v" + tag + "!", 100);
                        cb.onApkUpdateAvailable(tag, changelog, apkUrl);
                        return;
                    }
                }

                cb.onStatus("Проверка OTA-баланса и карт...", 65);
                String rawUrl = "https://raw.githubusercontent.com/" + repo + "/main/game_config.json";
                String cfgBody = httpGet(rawUrl, cfg.getToken());
                if (cfgBody != null) {
                    JSONObject remote = new JSONObject(cfgBody);
                    int remoteVer = remote.optInt("configVersion", 1);
                    if (remoteVer > cfg.configVersion) {
                        cfg.saveJsonString(cfgBody);
                        cb.onStatus("Загружено OTA-обновление #" + remoteVer + "!", 100);
                        cb.onOtaUpdated(remoteVer);
                        return;
                    }
                }

                cb.onStatus("У вас последняя версия!", 100);
                cb.onUpToDate();
            } catch (Exception e) {
                cb.onStatus("Игра готова (оффлайн)", 100);
                cb.onError(e.getMessage() != null ? e.getMessage() : "Ошибка сети");
            }
        }).start();
    }

    public static void downloadApk(Context ctx, String apkUrl, DownloadCallback cb) {
        new Thread(() -> {
            try {
                URL url = new URL(apkUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.connect();

                int total = conn.getContentLength();
                File outFile = new File(ctx.getCacheDir(), "rumble_wild_update.apk");
                try (InputStream is = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int read;
                    long downloaded = 0;
                    while ((read = is.read(buf)) != -1) {
                        fos.write(buf, 0, read);
                        downloaded += read;
                        if (total > 0) {
                            cb.onProgress((int) ((downloaded * 100L) / total));
                        }
                    }
                }
                cb.onDownloaded(outFile);
            } catch (Exception e) {
                cb.onError("Ошибка загрузки APK: " + e.getMessage());
            }
        }).start();
    }

    public static void installApk(Context ctx, File apkFile) {
        Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", apkFile);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(intent);
    }

    private static String httpGet(String urlStr, String token) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", "RumbleWild-Android");
            if (token != null && !token.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (conn.getResponseCode() == 200) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                    return sb.toString();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static int compareVersions(String v1, String v2) {
        String[] p1 = v1.split("\\.");
        String[] p2 = v2.split("\\.");
        int len = Math.max(p1.length, p2.length);
        for (int i = 0; i < len; i++) {
            int n1 = i < p1.length ? parseIntSafe(p1[i]) : 0;
            int n2 = i < p2.length ? parseIntSafe(p2[i]) : 0;
            if (n1 != n2) return Integer.compare(n1, n2);
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (Exception e) { return 0; }
    }
}
