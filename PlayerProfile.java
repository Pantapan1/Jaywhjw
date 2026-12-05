package com.rumblewild.game;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashSet;
import java.util.Set;

public class PlayerProfile {
    private static final String PREFS = "rumble_wild_profile_v2";
    private final SharedPreferences sp;

    public String playerName;
    public int trophies;
    public int coins;
    public int gems;
    public int powerPoints;
    public String selectedHeroId;
    public Set<String> unlockedHeroes;

    public PlayerProfile(Context ctx) {
        sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        playerName = sp.getString("name", "ЛеснойГерой");
        trophies = sp.getInt("trophies", 120);
        coins = sp.getInt("coins", 400);
        gems = sp.getInt("gems", 35);
        powerPoints = sp.getInt("pp", 80);
        selectedHeroId = sp.getString("selected_hero", "bunny");
        unlockedHeroes = new HashSet<>(sp.getStringSet("unlocked", new HashSet<>()));
        unlockedHeroes.add("bunny");
        unlockedHeroes.add("squirrel");
    }

    public void save() {
        sp.edit()
            .putString("name", playerName)
            .putInt("trophies", trophies)
            .putInt("coins", coins)
            .putInt("gems", gems)
            .putInt("pp", powerPoints)
            .putString("selected_hero", selectedHeroId)
            .putStringSet("unlocked", new HashSet<>(unlockedHeroes))
            .apply();
    }

    public boolean isUnlocked(String heroId, ConfigManager cfg) {
        return cfg.unlockAllHeroes || unlockedHeroes.contains(heroId);
    }

    public void unlockHero(String heroId) {
        unlockedHeroes.add(heroId);
        save();
    }

    public int getPowerLevel(String heroId) {
        return sp.getInt("lvl_" + heroId, 1);
    }

    public int getUpgradeCostCoins(int lvl) { return 60 + lvl * 50; }
    public int getUpgradeCostPP(int lvl) { return 20 + lvl * 15; }

    public boolean upgradeHero(String heroId) {
        int lvl = getPowerLevel(heroId);
        if (lvl >= 11) return false;
        int cCost = getUpgradeCostCoins(lvl);
        int pCost = getUpgradeCostPP(lvl);
        if (coins >= cCost && powerPoints >= pCost) {
            coins -= cCost;
            powerPoints -= pCost;
            sp.edit().putInt("lvl_" + heroId, lvl + 1).apply();
            save();
            return true;
        }
        return false;
    }

    public float getPowerMultiplier(String heroId) {
        return 1.0f + (getPowerLevel(heroId) - 1) * 0.08f;
    }
}
