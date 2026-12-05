package com.rumblewild.game;

import android.graphics.Color;
import org.json.JSONObject;

public class ShopItem {
    public String id;
    public String title;
    public String subtitle;
    public String type; // COINS_PACK, WILD_BOX, MEGA_BOX, POWER_POINTS, GEMS_PACK
    public String currency; // FREE, COINS, GEMS
    public int price;
    public int amount;
    public String colorHex;
    public int color;

    public static ShopItem fromJson(JSONObject o) {
        ShopItem s = new ShopItem();
        s.id = o.optString("id", "item");
        s.title = o.optString("title", "Товар");
        s.subtitle = o.optString("subtitle", "");
        s.type = o.optString("type", "WILD_BOX");
        s.currency = o.optString("currency", "COINS");
        s.price = o.optInt("price", 100);
        s.amount = o.optInt("amount", 1);
        s.colorHex = o.optString("color", "#F59E0B");
        try { s.color = Color.parseColor(s.colorHex); } catch (Exception e) { s.color = Color.YELLOW; }
        return s;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("title", title);
            o.put("subtitle", subtitle);
            o.put("type", type);
            o.put("currency", currency);
            o.put("price", price);
            o.put("amount", amount);
            o.put("color", colorHex);
        } catch (Exception ignored) {}
        return o;
    }
}
