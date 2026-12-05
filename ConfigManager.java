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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ConfigManager {
    private static final String PREFS = "rumble_wild_prefs_v2";
    private static final String KEY_REPO = "github_repo";
    private static final String KEY_TOKEN = "github_token";
    private static final String KEY_PIN = "dev_pin";
    private static final String LOCAL_CONFIG_FILE = "game_config.json";

    public int configVersion = 2;
    public String news = "Добро пожаловать в Rumble Wild v2.0!";
    public boolean maintenanceMode = false;
    public String maintenanceMessage = "Идут технические работы.";
    public String gameMode = "GEM_GRAB"; // GEM_GRAB, SHOWDOWN, BOUNTY
    public int matchDurationSec = 150;
    public int gemSpawnIntervalMs = 5000;
    public int winGems = 10;
    public boolean nightMode = false;
    public String eventModifier = "NONE"; // NONE, MADNESS_2X, SPEED_BOOST, LOW_GRAVITY
    public float coinMultiplier = 1.0f;
    public float trophyMultiplier = 1.0f;
    public boolean unlockAllHeroes = false;

    // Online settings
    public boolean onlineEnabled = true;
    public String onlineServerUrl = "wss://echo.websocket.events";
    public String defaultRoom = "WILD1";
    public String region = "EU-EAST";
    public int botFillTimeoutSec = 4;
    public int tickRateHz = 20;
    public float interpolation = 0.25f;

    public PhysicsConfig physics = new PhysicsConfig();
    public List<String> loadingTips = new ArrayList<>();
    public List<CustomTile> customTiles = new ArrayList<>();
    public Map<Integer, CustomTile> tileMap = new HashMap<>();
    public List<HeroStats> heroes = new ArrayList<>();
    public List<ShopItem> shop = new ArrayList<>();
    public GameMap map = new GameMap();

    private final Context context;

    public ConfigManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        load();
    }

    public void load() {
        String jsonStr = readLocalFile();
        if (jsonStr == null) jsonStr = readAssetFile();
        if (jsonStr != null) parseJson(jsonStr);
    }

    public void resetLocalCache() {
        File f = new File(context.getFilesDir(), LOCAL_CONFIG_FILE);
        if (f.exists()) f.delete();
        load();
    }

    public CustomTile getTileDef(int id) {
        return tileMap.get(id);
    }

    public HeroStats getHeroById(String id) {
        for (HeroStats h : heroes) {
            if (h.id.equals(id)) return h;
        }
        return heroes.isEmpty() ? null : heroes.get(0);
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
            root.put("maintenanceMode", maintenanceMode);
            root.put("maintenanceMessage", maintenanceMessage);
            root.put("gameMode", gameMode);
            root.put("matchDurationSec", matchDurationSec);
            root.put("gemSpawnIntervalMs", gemSpawnIntervalMs);
            root.put("winGems", winGems);
            root.put("nightMode", nightMode);
            root.put("eventModifier", eventModifier);
            root.put("coinMultiplier", coinMultiplier);
            root.put("trophyMultiplier", trophyMultiplier);
            root.put("unlockAllHeroes", unlockAllHeroes);

            JSONArray tipsArr = new JSONArray();
            for (String s : loadingTips) tipsArr.put(s);
            root.put("loadingTips", tipsArr);

            JSONObject onl = new JSONObject();
            onl.put("enabled", onlineEnabled);
            onl.put("serverUrl", onlineServerUrl);
            onl.put("defaultRoom", defaultRoom);
            onl.put("region", region);
            onl.put("botFillTimeoutSec", botFillTimeoutSec);
            onl.put("tickRateHz", tickRateHz);
            onl.put("interpolation", interpolation);
            root.put("online", onl);

            root.put("physics", physics.toJson());

            JSONArray tArr = new JSONArray();
            for (CustomTile t : customTiles) tArr.put(t.toJson());
            root.put("customTiles", tArr);

            JSONArray hArr = new JSONArray();
            for (HeroStats h : heroes) hArr.put(h.toJson());
            root.put("heroes", hArr);

            JSONArray sArr = new JSONArray();
            for (ShopItem s : shop) sArr.put(s.toJson());
            root.put("shop", sArr);

            root.put("map", map.toJson());
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void parseJson(String jsonStr) {
        try {
            JSONObject root = new JSONObject(jsonStr);
            configVersion = root.optInt("configVersion", 2);
            news = root.optString("news", "Rumble Wild v2.0");
            maintenanceMode = root.optBoolean("maintenanceMode", false);
            maintenanceMessage = root.optString("maintenanceMessage", "Технические работы");
            gameMode = root.optString("gameMode", "GEM_GRAB");
            matchDurationSec = root.optInt("matchDurationSec", 150);
            gemSpawnIntervalMs = root.optInt("gemSpawnIntervalMs", 5000);
            winGems = root.optInt("winGems", 10);
            nightMode = root.optBoolean("nightMode", false);
            eventModifier = root.optString("eventModifier", "NONE");
            coinMultiplier = (float) root.optDouble("coinMultiplier", 1.0);
            trophyMultiplier = (float) root.optDouble("trophyMultiplier", 1.0);
            unlockAllHeroes = root.optBoolean("unlockAllHeroes", false);

            loadingTips.clear();
            JSONArray tipsArr = root.optJSONArray("loadingTips");
            if (tipsArr != null) {
                for (int i = 0; i < tipsArr.length(); i++) loadingTips.add(tipsArr.optString(i));
            }
            if (loadingTips.isEmpty()) loadingTips.add("Совет: Прячься в кустах, чтобы устраивать засады!");

            JSONObject onl = root.optJSONObject("online");
            if (onl != null) {
                onlineEnabled = onl.optBoolean("enabled", true);
                onlineServerUrl = onl.optString("serverUrl", "wss://echo.websocket.events");
                defaultRoom = onl.optString("defaultRoom", "WILD1");
                region = onl.optString("region", "EU-EAST");
                botFillTimeoutSec = onl.optInt("botFillTimeoutSec", 4);
                tickRateHz = onl.optInt("tickRateHz", 20);
                interpolation = (float) onl.optDouble("interpolation", 0.25);
            }

            physics = PhysicsConfig.fromJson(root.optJSONObject("physics"));

            customTiles.clear();
            tileMap.clear();
            JSONArray tArr = root.optJSONArray("customTiles");
            if (tArr != null) {
                for (int i = 0; i < tArr.length(); i++) {
                    CustomTile ct = CustomTile.fromJson(tArr.getJSONObject(i));
                    customTiles.add(ct);
                    tileMap.put(ct.id, ct);
                }
            }

            heroes.clear();
            JSONArray hArr = root.optJSONArray("heroes");
            if (hArr != null) {
                for (int i = 0; i < hArr.length(); i++) heroes.add(HeroStats.fromJson(hArr.getJSONObject(i)));
            }

            shop.clear();
            JSONArray sArr = root.optJSONArray("shop");
            if (sArr != null) {
                for (int i = 0; i < sArr.length(); i++) shop.add(ShopItem.fromJson(sArr.getJSONObject(i)));
            }

            map = GameMap.fromJson(root.optJSONObject("map"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String readLocalFile() {
        File f = new File(context.getFilesDir(), LOCAL_CONFIG_FILE);
        if (!f.exists()) return null;
        try (FileInputStream fis = new FileInputStream(f)) { return readStream(fis); }
        catch (Exception e) { return null; }
    }

    private String readAssetFile() {
        try (InputStream is = context.getAssets().open(LOCAL_CONFIG_FILE)) { return readStream(is); }
        catch (Exception e) { return null; }
    }

    private String readStream(InputStream is) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) sb.append(line).append('\n');
        return sb.toString();
    }

    public String getRepo() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_REPO, BuildConfig.DEFAULT_GITHUB_REPO);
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
