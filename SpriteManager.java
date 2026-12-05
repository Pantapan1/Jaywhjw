package com.rumblewild.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class SpriteManager {
    public static final int SHEET_COLS = 4;
    public static final int SHEET_ROWS = 4;

    private final Context ctx;
    private final Map<String, Bitmap> cache = new HashMap<>();

    public SpriteManager(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    public void clearCache() {
        cache.clear();
    }

    public Bitmap getDrawable(String name) {
        return getDrawable(name, true);
    }

    public Bitmap getDrawable(String name, boolean scaled) {
        String key = name + (scaled ? "" : "_raw");
        if (cache.containsKey(key)) return cache.get(key);

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = scaled;

        File otaPng = new File(ctx.getFilesDir(), name + ".png");
        File otaJpg = new File(ctx.getFilesDir(), name + ".jpg");
        Bitmap bmp = null;
        if (otaPng.exists()) bmp = BitmapFactory.decodeFile(otaPng.getAbsolutePath(), opts);
        else if (otaJpg.exists()) bmp = BitmapFactory.decodeFile(otaJpg.getAbsolutePath(), opts);

        if (bmp == null) {
            int resId = ctx.getResources().getIdentifier(name, "drawable", ctx.getPackageName());
            if (resId != 0) {
                bmp = BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
            }
        }
        if (bmp != null) cache.put(key, bmp);
        return bmp;
    }

    public Bitmap getHeroSheet(HeroStats hero) {
        if (hero == null) return null;
        if (hero.customSpriteBase64 != null && !hero.customSpriteBase64.isEmpty()) return null;
        String baseName = (hero.spriteName != null && !hero.spriteName.isEmpty())
                ? hero.spriteName : ("hero_" + hero.id);
        return getDrawable(baseName + "_sheet", false);
    }

    public Bitmap getHeroSprite(HeroStats hero) {
        if (hero == null) return null;
        if (hero.customSpriteBase64 != null && !hero.customSpriteBase64.isEmpty()) {
            String key = "custom_" + hero.id + "_" + hero.customSpriteBase64.hashCode();
            if (cache.containsKey(key)) return cache.get(key);
            try {
                byte[] bytes = Base64.decode(hero.customSpriteBase64, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    cache.put(key, bmp);
                    return bmp;
                }
            } catch (Exception ignored) {}
        }
        String baseName = (hero.spriteName != null && !hero.spriteName.isEmpty())
                ? hero.spriteName : ("hero_" + hero.id);
        return getDrawable(baseName, true);
    }
}
