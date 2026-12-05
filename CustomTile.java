package com.rumblewild.game;

import android.graphics.Color;
import org.json.JSONObject;

public class CustomTile {
    public int id;
    public String name;
    public String colorHex;
    public int color;
    public boolean solid;
    public boolean destructible;
    public boolean bush;
    public int damagePerSec;
    public int healPerSec;
    public float speedMult;
    public float jumpBoost;

    public static CustomTile fromJson(JSONObject o) {
        CustomTile t = new CustomTile();
        t.id = o.optInt("id", 0);
        t.name = o.optString("name", "Блок #" + t.id);
        t.colorHex = o.optString("color", "#86EFAC");
        try { t.color = Color.parseColor(t.colorHex); } catch (Exception e) { t.color = Color.GRAY; }
        t.solid = o.optBoolean("solid", false);
        t.destructible = o.optBoolean("destructible", false);
        t.bush = o.optBoolean("bush", false);
        t.damagePerSec = o.optInt("damagePerSec", 0);
        t.healPerSec = o.optInt("healPerSec", 0);
        t.speedMult = (float) o.optDouble("speedMult", 1.0);
        t.jumpBoost = (float) o.optDouble("jumpBoost", 0.0);
        return t;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("color", colorHex);
            o.put("solid", solid);
            o.put("destructible", destructible);
            o.put("bush", bush);
            o.put("damagePerSec", damagePerSec);
            o.put("healPerSec", healPerSec);
            o.put("speedMult", speedMult);
            o.put("jumpBoost", jumpBoost);
        } catch (Exception ignored) {}
        return o;
    }
}
