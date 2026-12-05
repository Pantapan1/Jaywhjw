package com.rumblewild.game;

import android.graphics.Color;
import org.json.JSONObject;

public class HeroStats {
    public String id;
    public String name;
    public String role;
    public String colorHex;
    public int color;
    public int maxHp;
    public int damage;
    public float speed;
    public float range;
    public int reloadMs;
    public String attackType; // MELEE, SNIPER, SHOTGUN, THROWER
    public String ultName;

    public static HeroStats fromJson(JSONObject obj) {
        HeroStats h = new HeroStats();
        h.id = obj.optString("id", "hero");
        h.name = obj.optString("name", "Боец");
        h.role = obj.optString("role", "Боец");
        h.colorHex = obj.optString("color", "#38BDF8");
        try {
            h.color = Color.parseColor(h.colorHex);
        } catch (Exception e) {
            h.color = Color.CYAN;
        }
        h.maxHp = obj.optInt("maxHp", 4000);
        h.damage = obj.optInt("damage", 900);
        h.speed = (float) obj.optDouble("speed", 300.0);
        h.range = (float) obj.optDouble("range", 350.0);
        h.reloadMs = obj.optInt("reloadMs", 1000);
        h.attackType = obj.optString("attackType", "SNIPER");
        h.ultName = obj.optString("ultName", "Ульта");
        return h;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        try {
            obj.put("id", id);
            obj.put("name", name);
            obj.put("role", role);
            obj.put("color", colorHex);
            obj.put("maxHp", maxHp);
            obj.put("damage", damage);
            obj.put("speed", speed);
            obj.put("range", range);
            obj.put("reloadMs", reloadMs);
            obj.put("attackType", attackType);
            obj.put("ultName", ultName);
        } catch (Exception ignored) {}
        return obj;
    }
}
