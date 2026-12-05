package com.rumblewild.game;

import android.graphics.Color;
import org.json.JSONObject;

public class HeroStats {
    public String id;
    public String name;
    public String role;
    public String rarity;
    public String colorHex;
    public int color;
    public String spriteName;
    public String customSpriteBase64;
    public int maxHp;
    public int damage;
    public float speed;
    public float range;
    public int reloadMs;
    public float projSpeed;
    public float projSize;
    public String attackType; // MELEE, SNIPER, SHOTGUN, THROWER, LASER, HEAL_WAVE, BOOMERANG
    public String ultName;
    public float ultDamageMult;
    public int priceCoins;
    public int priceGems;
    public boolean enabled = true;

    public static HeroStats fromJson(JSONObject obj) {
        HeroStats h = new HeroStats();
        h.id = obj.optString("id", "hero_" + System.currentTimeMillis());
        h.name = obj.optString("name", "Новый Боец");
        h.role = obj.optString("role", "Боец");
        h.rarity = obj.optString("rarity", "РЕДКИЙ");
        h.colorHex = obj.optString("color", "#38BDF8");
        try { h.color = Color.parseColor(h.colorHex); } catch (Exception e) { h.color = Color.CYAN; }
        h.spriteName = obj.optString("spriteName", "hero_" + h.id);
        h.customSpriteBase64 = obj.optString("customSpriteBase64", "");
        h.maxHp = obj.optInt("maxHp", 4000);
        h.damage = obj.optInt("damage", 950);
        h.speed = (float) obj.optDouble("speed", 310.0);
        h.range = (float) obj.optDouble("range", 360.0);
        h.reloadMs = obj.optInt("reloadMs", 1000);
        h.projSpeed = (float) obj.optDouble("projSpeed", 780.0);
        h.projSize = (float) obj.optDouble("projSize", 16.0);
        h.attackType = obj.optString("attackType", "SNIPER");
        h.ultName = obj.optString("ultName", "Суперудар");
        h.ultDamageMult = (float) obj.optDouble("ultDamageMult", 1.45);
        h.priceCoins = obj.optInt("priceCoins", 0);
        h.priceGems = obj.optInt("priceGems", 0);
        h.enabled = obj.optBoolean("enabled", true);
        return h;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("id", id);
            obj.put("name", name);
            obj.put("role", role);
            obj.put("rarity", rarity);
            obj.put("color", colorHex);
            obj.put("spriteName", spriteName);
            obj.put("customSpriteBase64", customSpriteBase64 != null ? customSpriteBase64 : "");
            obj.put("maxHp", maxHp);
            obj.put("damage", damage);
            obj.put("speed", speed);
            obj.put("range", range);
            obj.put("reloadMs", reloadMs);
            obj.put("projSpeed", projSpeed);
            obj.put("projSize", projSize);
            obj.put("attackType", attackType);
            obj.put("ultName", ultName);
            obj.put("ultDamageMult", ultDamageMult);
            obj.put("priceCoins", priceCoins);
            obj.put("priceGems", priceGems);
            obj.put("enabled", enabled);
        } catch (Exception ignored) {}
        return obj;
    }

    public int getRarityColor() {
        if ("ЛЕГЕНДАРНЫЙ".equals(rarity)) return Color.parseColor("#FACC15");
        if ("МИФИЧЕСКИЙ".equals(rarity)) return Color.parseColor("#EF4444");
        if ("ЭПИЧЕСКИЙ".equals(rarity)) return Color.parseColor("#A855F7");
        if ("РЕДКИЙ".equals(rarity)) return Color.parseColor("#22C55E");
        return Color.parseColor("#38BDF8");
    }
}
