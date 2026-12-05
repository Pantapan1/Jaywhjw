package com.rumblewild.game;

import android.util.Base64;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class GitHubPublisher {

    public interface PublishCallback {
        void onSuccess(String message);
        void onError(String error);
    }

    public static void pushFile(String repo, String token, String path, byte[] content, String commitMsg, PublishCallback cb) {
        new Thread(() -> {
            if (repo == null || !repo.contains("/") || token == null || token.isEmpty()) {
                cb.onError("Укажи репозиторий (owner/repo) и GitHub Token в настройках!");
                return;
            }
            try {
                String apiUrl = "https://api.github.com/repos/" + repo + "/contents/" + path;
                String existingSha = getFileSha(apiUrl, token);

                JSONObject body = new JSONObject();
                body.put("message", commitMsg);
                body.put("content", Base64.encodeToString(content, Base64.NO_WRAP));
                if (existingSha != null) {
                    body.put("sha", existingSha);
                }

                HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
                conn.setRequestMethod("PUT");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("User-Agent", "RumbleWild-DevPanel");

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }

                int code = conn.getResponseCode();
                if (code == 200 || code == 201) {
                    cb.onSuccess("Файл " + path + " успешно загружен на GitHub!");
                } else {
                    cb.onError("GitHub API ошибка " + code + ": " + readError(conn));
                }
            } catch (Exception e) {
                cb.onError("Ошибка отправки: " + e.getMessage());
            }
        }).start();
    }

    public static void triggerApkBuild(String repo, String token, String versionName, String changelog, PublishCallback cb) {
        new Thread(() -> {
            if (repo == null || !repo.contains("/") || token == null || token.isEmpty()) {
                cb.onError("Укажи репозиторий и GitHub Token!");
                return;
            }
            try {
                String apiUrl = "https://api.github.com/repos/" + repo + "/actions/workflows/build-apk.yml/dispatches";
                JSONObject inputs = new JSONObject();
                inputs.put("version_name", versionName);
                inputs.put("changelog", changelog);

                JSONObject body = new JSONObject();
                body.put("ref", "main");
                body.put("inputs", inputs);

                HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setRequestProperty("Authorization", "Bearer " + token);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setRequestProperty("User-Agent", "RumbleWild-DevPanel");

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }

                int code = conn.getResponseCode();
                if (code == 204 || code == 200) {
                    cb.onSuccess("Сборка APK v" + versionName + " запущена на GitHub Actions! Через ~2 мин появится новый релиз.");
                } else {
                    cb.onError("Ошибка запуска Actions (" + code + "): " + readError(conn));
                }
            } catch (Exception e) {
                cb.onError("Ошибка: " + e.getMessage());
            }
        }).start();
    }

    private static String getFileSha(String apiUrl, String token) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "RumbleWild-DevPanel");
            if (conn.getResponseCode() == 200) {
                String resp = readStream(conn.getInputStream());
                return new JSONObject(resp).optString("sha", null);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String readError(HttpURLConnection conn) {
        try {
            InputStream es = conn.getErrorStream();
            return es != null ? readStream(es) : "No details";
        } catch (Exception e) {
            return e.getMessage();
        }
    }

    private static String readStream(InputStream is) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line);
        return sb.toString();
    }
}
