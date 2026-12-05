package com.rumblewild.game;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class ConfigManager {
    private static final String PREFS = "rumble_wild_prefs";
    private static final String KEY_REPO = "github_repo";
    private static final String KEY_TOKEN = "github_token";
    private static final String KEY_PIN = "dev_pin";
    private static final String LOCAL_CONFIG_FILE = "game_config.json";

    public int configVersion = 1;
    public String news = "Добро пожаловать в Rumble Wild!";
    public int gemSpawnIntervalMs = 5500;
    public int winGems = 10;
    public List<HeroStats> heroes = new ArrayList<>();
    public GameMap map = new GameMap();

    private final Context context;

    public ConfigManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        load();
    }

    public void load() {
        String jsonStr = readLocalFile();
        if (jsonStr == null) {
            jsonStr = readAssetFile();
        }
        if (jsonStr != null) {
            parseJson(jsonStr);
        }
    }

    public boolean saveJsonString(String jsonStr) {
        try {
            parseJson(jsonStr);
            File f = new File(context.getFilesDir(), LOCAL_CONFIG_FILE);
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(jsonStr.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public String toJsonString() {
        JSONObject root = new JSONObject();
        try {
            root.put("configVersion", configVersion);
            root.put("news", news);
            root.put("gemSpawnIntervalMs", gemSpawnIntervalMs);
            root.put("winGems", winGems);
            JSONArray hArr = new JSONArray();
            for (HeroStats h : heroes) hArr.put(h.toJson());
            root.put("heroes", hArr);
            root.put("map", map.toJson());
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void parseJson(String jsonStr) {
        try {
            JSONObject root = new JSONObject(jsonStr);
            configVersion = root.optInt("configVersion", 1);
            news = root.optString("news", "Rumble Wild");
            gemSpawnIntervalMs = root.optInt("gemSpawnIntervalMs", 5500);
            winGems = root.optInt("winGems", 10);
            heroes.clear();
            JSONArray hArr = root.optJSONArray("heroes");
            if (hArr != null) {
                for (int i = 0; i < hArr.length(); i++) {
                    heroes.add(HeroStats.fromJson(hArr.getJSONObject(i)));
                }
            }
            map = GameMap.fromJson(root.optJSONObject("map"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String readLocalFile() {
        File f = new File(context.getFilesDir(), LOCAL_CONFIG_FILE);
        if (!f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f)) {
            return readStream(fis);
        } catch (Exception e) {
            return null;
        }
    }

    private String readAssetFile() {
        try (InputStream is = context.getAssets().open(LOCAL_CONFIG_FILE)) {
            return readStream(is);
        } catch (Exception e) {
            return null;
        }
    }

    private String readStream(InputStream is) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line).append('\n');
        return sb.toString();
    }

    public String getRepo() {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getString(KEY_REPO, BuildConfig.DEFAULT_GITHUB_REPO);
    }

    public void setRepo(String repo) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_REPO, repo.trim()).apply();
    }

    public String getToken() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TOKEN, "");
    }

    public void setToken(String token) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TOKEN, token.trim()).apply();
    }

    public String getDevPin() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN, "1337");
    }

    public void setDevPin(String pin) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PIN, pin.trim()).apply();
    }
}
