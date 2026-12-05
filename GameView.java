package com.rumblewild.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements Runnable {

    public enum Screen { SPLASH, LOBBY, BRAWLERS, SHOP, MATCHMAKING, PLAYING }

    public interface HostListener {
        void onRequestDevPanel();
        void onRequestManualUpdateCheck();
        void onRequestOnlineRoomDialog();
        void onShowToast(String msg);
    }

    private Thread renderThread;
    private volatile boolean running = false;
    private final ConfigManager config;
    private final PlayerProfile profile;
    private final OnlineClient online;
    private final SpriteManager sprites;
    private final GameEngine engine;
    private final HostListener host;

    public Screen screen = Screen.SPLASH;
    public String splashStatus = "Подключение к лесной арене...";
    public int splashProgress = 12;
    private String currentTip = "Совет: Прячься в кустах, чтобы устраивать засады!";
    private float animTime = 0f;
    private int lobbyAnimState = Fighter.ANIM_IDLE;
    private float lobbyAnimTimer = 0f;
    private final RectF lobbyHeroTapRect = new RectF();
    private float matchmakingTimer = 0f;
    private String shopPopupText = null;
    private float shopPopupTimer = 0f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();

    // Joysticks
    private int leftPointerId = -1;
    private float leftCenterX, leftCenterY, leftKnobX, leftKnobY;
    private int rightPointerId = -1;
    private float rightCenterX, rightCenterY, rightKnobX, rightKnobY;
    private boolean rightDragged = false;

    // 5-tap Dev Panel trigger
    private int versionTapCount = 0;
    private long lastVersionTapMs = 0;

    // UI Hitboxes
    private final RectF btnPlay = new RectF();
    private final RectF btnShop = new RectF();
    private final RectF btnBrawlers = new RectF();
    private final RectF btnOnlineRoom = new RectF();
    private final RectF btnUpdate = new RectF();
    private final RectF btnVersion = new RectF();
    private final RectF btnBack = new RectF();
    private final RectF btnUlt = new RectF();
    private final RectF btnExitMatch = new RectF();
    private final List<RectF> cardRects = new ArrayList<>();
    private final List<RectF> actionRects = new ArrayList<>();

    public GameView(Context ctx, ConfigManager config, PlayerProfile profile, OnlineClient online, HostListener host) {
        super(ctx);
        this.config = config;
        this.profile = profile;
        this.online = online;
        this.sprites = new SpriteManager(ctx);
        this.engine = new GameEngine(config, profile, online);
        this.host = host;
        if (!config.loadingTips.isEmpty()) {
            currentTip = config.loadingTips.get(rng.nextInt(config.loadingTips.size()));
        }
    }

    public void reloadAssets() {
        sprites.clearCache();
    }

    public void setSplashStatus(String status, int progress) {
        this.splashStatus = status;
        this.splashProgress = progress;
    }

    public void enterLobby() {
        this.screen = Screen.LOBBY;
    }

    public void resume() {
        running = true;
        renderThread = new Thread(this);
        renderThread.start();
    }

    public void pause() {
        running = false;
        try { if (renderThread != null) renderThread.join(500); } catch (InterruptedException ignored) {}
    }

    @Override
    public void run() {
        long lastTime = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - lastTime) / 1_000_000_000f);
            lastTime = now;
            animTime += dt;
            lobbyAnimTimer += dt;
            if (lobbyAnimState != Fighter.ANIM_IDLE && lobbyAnimTimer >= 1.0f) { lobbyAnimState = Fighter.ANIM_IDLE; lobbyAnimTimer = 0f; }

            if (shopPopupTimer > 0f) {
                shopPopupTimer -= dt;
                if (shopPopupTimer <= 0f) shopPopupText = null;
            }

            if (screen == Screen.MATCHMAKING) {
                matchmakingTimer += dt;
                if (matchmakingTimer >= Math.max(1.5f, config.botFillTimeoutSec)) {
                    HeroStats h = config.getHeroById(profile.selectedHeroId);
                    engine.startMatch(h, online.connected);
                    screen = Screen.PLAYING;
                }
            } else if (screen == Screen.PLAYING) {
                float mx = 0f, my = 0f;
                if (leftPointerId != -1) {
                    mx = (leftKnobX - leftCenterX) / 110f;
                    my = (leftKnobY - leftCenterY) / 110f;
                }
                engine.update(dt, mx, my);
            }

            SurfaceHolder holder = getHolder();
            if (holder.getSurface().isValid()) {
                Canvas canvas = holder.lockCanvas();
                if (canvas != null) {
                    try { drawFrame(canvas); }
                    finally { holder.unlockCanvasAndPost(canvas); }
                }
            }
            try { Thread.sleep(16); } catch (InterruptedException ignored) {}
        }
    }

    private void drawFrame(Canvas c) {
        int w = c.getWidth(), h = c.getHeight();
        if (config.maintenanceMode && screen != Screen.SPLASH) {
            drawMaintenance(c, w, h);
            return;
        }
        switch (screen) {
            case SPLASH: drawSplash(c, w, h); break;
            case LOBBY: drawLobby(c, w, h); break;
            case BRAWLERS: drawBrawlers(c, w, h); break;
            case SHOP: drawShop(c, w, h); break;
            case MATCHMAKING: drawMatchmaking(c, w, h); break;
            case PLAYING: drawArena(c, w, h); break;
        }
    }

    private void drawMaintenance(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#0F172A"));
        paint.setColor(Color.parseColor("#FACC15"));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(54f);
        paint.setFakeBoldText(true);
        c.drawText("🛠 ТЕХНИЧЕСКИЕ РАБОТЫ", w * 0.5f, h * 0.42f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(30f);
        c.drawText(config.maintenanceMessage, w * 0.5f, h * 0.54f, paint);
        btnVersion.set(w - 340f, 30f, w - 30f, 90f);
        drawPill(c, btnVersion, "v" + BuildConfig.VERSION_NAME + " (Dev)", Color.parseColor("#334155"));
    }

    private void drawSplash(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#14532D"));
        Bitmap banner = sprites.getDrawable("loading_banner");
        if (banner != null) c.drawBitmap(banner, null, new Rect(0, 0, w, h), null);

        float barW = w * 0.54f, barH = 44f;
        float bx = (w - barW) * 0.5f, by = h - 125f;

        paint.setColor(Color.argb(230, 58, 32, 16));
        c.drawRoundRect(new RectF(bx - 8, by - 8, bx + barW + 8, by + barH + 8), 24, 24, paint);
        paint.setColor(Color.parseColor("#22C55E"));
        float fill = Math.max(0.06f, Math.min(1f, splashProgress / 100f));
        c.drawRoundRect(new RectF(bx, by, bx + barW * fill, by + barH), 18, 18, paint);

        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(26f);
        paint.setFakeBoldText(true);
        c.drawText(splashStatus + " " + splashProgress + "%", w * 0.5f, by + 31f, paint);

        paint.setColor(Color.parseColor("#FEF08A"));
        paint.setTextSize(23f);
        c.drawText(currentTip, w * 0.5f, h - 38f, paint);
    }

    private void drawTopCurrencyBar(Canvas c, int w) {
        // Profile badge left
        paint.setColor(Color.argb(210, 15, 23, 42));
        c.drawRoundRect(new RectF(26f, 20f, 430f, 92f), 20, 20, paint);
        paint.setColor(Color.parseColor("#FACC15"));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(28f);
        paint.setFakeBoldText(true);
        c.drawText("🏆 " + profile.trophies + "  |  " + profile.playerName, 46f, 65f, paint);

        // Currencies right-center
        drawPill(c, new RectF(w - 860f, 22f, w - 670f, 84f), "🪙 " + profile.coins, Color.parseColor("#B45309"));
        drawPill(c, new RectF(w - 655f, 22f, w - 475f, 84f), "⚡ " + profile.powerPoints, Color.parseColor("#7E22CE"));
        drawPill(c, new RectF(w - 460f, 22f, w - 290f, 84f), "💎 " + profile.gems, Color.parseColor("#047857"));

        // Secret 5-tap Dev Version button
        btnVersion.set(w - 275f, 22f, w - 24f, 84f);
        drawPill(c, btnVersion, "v" + BuildConfig.VERSION_NAME + " #" + config.configVersion, Color.argb(210, 30, 41, 59));
    }

    private void drawLobby(Canvas c, int w, int h) {
        Bitmap bg = sprites.getDrawable("lobby_bg");
        if (bg != null) c.drawBitmap(bg, null, new Rect(0, 0, w, h), null);
        else c.drawColor(Color.parseColor("#166534"));

        drawTopCurrencyBar(c, w);

        // News ticker
        paint.setColor(Color.argb(175, 15, 23, 42));
        c.drawRoundRect(new RectF(26f, 102f, w - 26f, 150f), 14, 14, paint);
        paint.setColor(Color.parseColor("#FEF08A"));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(24f);
        c.drawText("📢 " + config.news, 46f, 135f, paint);

        // Center Podium Hero Sprite with Brawl Stars breathing animation
        HeroStats hero = config.getHeroById(profile.selectedHeroId);
        if (hero != null) {
            float cx = w * 0.5f;
            float cy = h * 0.56f;
            float sz = Math.min(w, h) * 0.52f;
            lobbyHeroTapRect.set(cx - sz * 0.5f, cy - sz * 0.55f, cx + sz * 0.5f, cy + sz * 0.45f);
            Bitmap sheet = sprites.getHeroSheet(hero);
            if (sheet != null) {
                int fw = sheet.getWidth() / SpriteManager.SHEET_COLS;
                int fh = sheet.getHeight() / SpriteManager.SHEET_ROWS;
                int col = Fighter.getColForState(lobbyAnimState, lobbyAnimTimer);
                int row = Fighter.getRowForState(lobbyAnimState);
                Rect src = new Rect(col * fw, row * fh, (col + 1) * fw, (row + 1) * fh);
                c.drawBitmap(sheet, src, lobbyHeroTapRect, paint);
            } else {
                Bitmap sp = sprites.getHeroSprite(hero);
                if (sp != null) c.drawBitmap(sp, null, lobbyHeroTapRect, null);
                else { paint.setColor(hero.color); c.drawCircle(cx, cy, 95f, paint); }
            }
            // Hero Nameplate
            paint.setColor(Color.argb(210, 15, 23, 42));
            c.drawRoundRect(new RectF(cx - 210f, h - 155f, cx + 210f, h - 38f), 22, 22, paint);
            paint.setColor(hero.getRarityColor());
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(22f);
            paint.setFakeBoldText(true);
            c.drawText(hero.rarity + " • СИЛА " + profile.getPowerLevel(hero.id), cx, h - 118f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(34f);
            c.drawText(hero.name, cx, h - 76f, paint);
        }

        // Left Brawl Stars Navigation Buttons
        btnShop.set(28f, h * 0.28f, 255f, h * 0.44f);
        drawBrawlButton(c, btnShop, "🛒 МАГАЗИН", Color.parseColor("#EA580C"));

        btnBrawlers.set(28f, h * 0.48f, 255f, h * 0.64f);
        drawBrawlButton(c, btnBrawlers, "🐾 БОЙЦЫ", Color.parseColor("#2563EB"));

        btnOnlineRoom.set(28f, h * 0.68f, 255f, h * 0.84f);
        String onlTxt = online.connected ? ("🌐 " + online.currentRoom + " (" + online.pingMs + "ms)") : "🌐 ОНЛАЙН";
        drawBrawlButton(c, btnOnlineRoom, onlTxt, online.connected ? Color.parseColor("#16A34A") : Color.parseColor("#7C3AED"));

        // Right side: Mode card + Update + Giant PLAY button
        paint.setColor(Color.argb(215, 30, 41, 59));
        RectF modeCard = new RectF(w - 360f, h * 0.30f, w - 28f, h * 0.54f);
        c.drawRoundRect(modeCard, 24, 24, paint);
        paint.setColor(Color.parseColor("#C084FC"));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(24f);
        paint.setFakeBoldText(true);
        String modeLabel = "BOUNTY".equals(config.gameMode) ? "⭐ НАГРАДА ЗА ПОИМКУ" : "💎 ЗАХВАТ КРИСТАЛЛОВ";
        c.drawText(modeLabel, modeCard.centerX(), modeCard.top + 48f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(28f);
        c.drawText(config.map.name, modeCard.centerX(), modeCard.top + 96f, paint);
        paint.setColor(Color.parseColor("#94A3B8"));
        paint.setTextSize(21f);
        c.drawText(config.onlineEnabled ? "Онлайн 3v3 + авто-боты" : "Режим с ботами 3v3", modeCard.centerX(), modeCard.bottom - 26f, paint);

        btnUpdate.set(w - 360f, h * 0.57f, w - 28f, h * 0.68f);
        drawBrawlButton(c, btnUpdate, "🔄 ПРОВЕРИТЬ ПАТЧ", Color.parseColor("#0284C7"));

        btnPlay.set(w - 360f, h * 0.72f, w - 28f, h - 32f);
        drawBrawlButton(c, btnPlay, "⚔ ИГРАТЬ!", Color.parseColor("#EAB308"));
    }

    private void drawBrawlers(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#0F172A"));
        drawTopCurrencyBar(c, w);
        btnBack.set(28f, 108f, 210f, 174f);
        drawBrawlButton(c, btnBack, "← НАЗАД", Color.parseColor("#475569"));

        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(42f);
        paint.setFakeBoldText(true);
        c.drawText("БОЙЦЫ (" + config.heroes.size() + ")", 240f, 155f, paint);

        cardRects.clear();
        actionRects.clear();
        int cols = Math.min(4, Math.max(1, config.heroes.size()));
        float pad = 26f;
        float cardW = (w - pad * (cols + 1)) / cols;
        float cardH = h - 240f;

        for (int i = 0; i < Math.min(config.heroes.size(), 8); i++) {
            HeroStats hs = config.heroes.get(i);
            int col = i % cols;
            float x = pad + col * (cardW + pad);
            float y = 200f;
            RectF r = new RectF(x, y, x + cardW, y + cardH);
            cardRects.add(r);

            boolean selected = hs.id.equals(profile.selectedHeroId);
            boolean unlocked = profile.isUnlocked(hs.id, config);

            paint.setColor(selected ? Color.parseColor("#1E3A8A") : Color.parseColor("#1E293B"));
            c.drawRoundRect(r, 26, 26, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(selected ? 8f : 4f);
            paint.setColor(selected ? Color.parseColor("#FACC15") : hs.getRarityColor());
            c.drawRoundRect(r, 26, 26, paint);
            paint.setStyle(Paint.Style.FILL);

            Bitmap sp = sprites.getHeroSprite(hs);
            if (sp != null) {
                float sz = Math.min(cardW * 0.65f, 170f);
                c.drawBitmap(sp, null, new RectF(r.centerX() - sz * 0.5f, r.top + 24f, r.centerX() + sz * 0.5f, r.top + 24f + sz), null);
            }

            paint.setColor(hs.getRarityColor());
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(20f);
            paint.setFakeBoldText(true);
            c.drawText(hs.rarity, r.centerX(), r.top + 215f, paint);

            paint.setColor(Color.WHITE);
            paint.setTextSize(28f);
            c.drawText(hs.name, r.centerX(), r.top + 252f, paint);

            int lvl = profile.getPowerLevel(hs.id);
            paint.setColor(Color.parseColor("#CBD5E1"));
            paint.setTextSize(21f);
            c.drawText("Сила " + lvl + " | HP " + Math.round(hs.maxHp * profile.getPowerMultiplier(hs.id)), r.centerX(), r.top + 286f, paint);
            c.drawText("Урон " + Math.round(hs.damage * profile.getPowerMultiplier(hs.id)) + " • " + hs.attackType, r.centerX(), r.top + 316f, paint);

            RectF act = new RectF(r.left + 18f, r.bottom - 88f, r.right - 18f, r.bottom - 18f);
            actionRects.add(act);
            if (!unlocked) {
                String price = hs.priceGems > 0 ? ("КУПИТЬ 💎" + hs.priceGems) : ("КУПИТЬ 🪙" + hs.priceCoins);
                drawBrawlButton(c, act, price, Color.parseColor("#16A34A"));
            } else if (lvl < 11) {
                drawBrawlButton(c, act, "УЛУЧШИТЬ 🪙" + profile.getUpgradeCostCoins(lvl), Color.parseColor("#F59E0B"));
            } else {
                drawBrawlButton(c, act, "MAX СИЛА", Color.parseColor("#64748B"));
            }
        }
    }

    private void drawShop(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#1E1B4B"));
        drawTopCurrencyBar(c, w);
        btnBack.set(28f, 108f, 210f, 174f);
        drawBrawlButton(c, btnBack, "← НАЗАД", Color.parseColor("#475569"));

        paint.setColor(Color.parseColor("#FEF08A"));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(42f);
        paint.setFakeBoldText(true);
        c.drawText("🛒 МАГАЗИН RUMBLE WILD", 240f, 155f, paint);

        cardRects.clear();
        int count = Math.min(5, config.shop.size());
        float pad = 22f;
        float cardW = (w - pad * (count + 1)) / Math.max(1, count);
        for (int i = 0; i < count; i++) {
            ShopItem item = config.shop.get(i);
            RectF r = new RectF(pad + i * (cardW + pad), 210f, pad + i * (cardW + pad) + cardW, h - 90f);
            cardRects.add(r);

            paint.setColor(item.color);
            c.drawRoundRect(r, 26, 26, paint);
            paint.setColor(Color.argb(180, 15, 23, 42));
            c.drawRoundRect(new RectF(r.left + 8, r.top + 8, r.right - 8, r.bottom - 8), 20, 20, paint);

            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(28f);
            paint.setFakeBoldText(true);
            c.drawText(item.title, r.centerX(), r.top + 78f, paint);

            paint.setColor(Color.parseColor("#CBD5E1"));
            paint.setTextSize(21f);
            paint.setFakeBoldText(false);
            c.drawText(item.subtitle, r.centerX(), r.centerY(), paint);

            String btnTxt = "FREE".equals(item.currency) ? "ЗАБРАТЬ!"
                    : ("GEMS".equals(item.currency) ? ("💎 " + item.price) : ("🪙 " + item.price));
            drawBrawlButton(c, new RectF(r.left + 20, r.bottom - 95, r.right - 20, r.bottom - 24), btnTxt, item.color);
        }

        if (shopPopupText != null) {
            paint.setColor(Color.argb(235, 15, 23, 42));
            c.drawRoundRect(new RectF(w * 0.2f, h * 0.35f, w * 0.8f, h * 0.65f), 30, 30, paint);
            paint.setColor(Color.parseColor("#FACC15"));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(36f);
            paint.setFakeBoldText(true);
            c.drawText(shopPopupText, w * 0.5f, h * 0.52f, paint);
        }
    }

    private void drawMatchmaking(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#0F172A"));
        paint.setColor(Color.parseColor("#38BDF8"));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(54f);
        paint.setFakeBoldText(true);
        c.drawText("ПОИСК ИГРОКОВ ОНЛАЙН...", w * 0.5f, h * 0.40f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(32f);
        int found = 1 + online.remotePlayers.size();
        c.drawText("Комната: " + online.currentRoom + " | Игроков: " + found + "/6 | Пинг: " + online.pingMs + "ms", w * 0.5f, h * 0.52f, paint);
        paint.setColor(Color.parseColor("#94A3B8"));
        paint.setTextSize(24f);
        c.drawText("Автозаполнение ботами через " + Math.max(0, (int) Math.ceil(config.botFillTimeoutSec - matchmakingTimer)) + "с...", w * 0.5f, h * 0.62f, paint);
    }

    private void drawArena(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#0F172A"));
        if (engine.player == null) return;

        float zoom = Math.max(0.6f, Math.min(1.6f, config.physics.cameraZoom));
        float camX = engine.player.x - (w * 0.5f) / zoom;
        float camY = engine.player.y - (h * 0.5f) / zoom;

        c.save();
        c.scale(zoom, zoom);
        c.translate(-camX, -camY);

        // Tiles (including custom blocks!)
        float ts = GameMap.TILE_SIZE;
        for (int r = 0; r < engine.map.rows; r++) {
            for (int col = 0; col < engine.map.cols; col++) {
                int t = engine.map.tiles[r][col];
                float x = col * ts, y = r * ts;
                paint.setColor(((r + col) % 2 == 0) ? Color.parseColor("#86EFAC") : Color.parseColor("#6EE7B7"));
                c.drawRect(x, y, x + ts, y + ts, paint);

                CustomTile ct = config.getTileDef(t);
                if (t == GameMap.TILE_WALL) {
                    paint.setColor(Color.parseColor("#78350F"));
                    c.drawRoundRect(new RectF(x + 4, y + 4, x + ts - 4, y + ts - 4), 16, 16, paint);
                    paint.setColor(Color.parseColor("#92400E"));
                    c.drawRoundRect(new RectF(x + 12, y + 10, x + ts - 12, y + ts - 22), 12, 12, paint);
                } else if (ct != null && ct.bush) {
                    paint.setColor(ct.color);
                    c.drawCircle(x + ts * 0.35f, y + ts * 0.55f, ts * 0.32f, paint);
                    c.drawCircle(x + ts * 0.65f, y + ts * 0.55f, ts * 0.32f, paint);
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.40f, ts * 0.34f, paint);
                } else if (t == GameMap.TILE_GEM_MINE) {
                    paint.setColor(Color.parseColor("#4C1D95"));
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.5f, ts * 0.38f, paint);
                    paint.setColor(Color.parseColor("#C084FC"));
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.5f, ts * 0.20f, paint);
                } else if (t >= 6 && ct != null) {
                    paint.setColor(ct.color);
                    c.drawRoundRect(new RectF(x + 8, y + 8, x + ts - 8, y + ts - 8), 18, 18, paint);
                    if (ct.jumpBoost > 0) {
                        paint.setColor(Color.WHITE);
                        paint.setTextAlign(Paint.Align.CENTER);
                        paint.setTextSize(34f);
                        c.drawText("▲", x + ts * 0.5f, y + ts * 0.62f, paint);
                    }
                }
            }
        }

        // Gems
        for (GameEngine.Gem g : engine.gems) {
            paint.setColor(Color.parseColor("#D946EF"));
            c.drawCircle(g.x, g.y, 17f, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(g.x - 4f, g.y - 4f, 5f, paint);
        }

        // Aiming reticle when dragging right joystick
        if (rightPointerId != -1 && rightDragged && engine.player.alive) {
            float ang = (float) Math.atan2(rightKnobY - rightCenterY, rightKnobX - rightCenterX);
            paint.setColor(Color.argb(120, 255, 255, 255));
            paint.setStrokeWidth(18f);
            c.drawLine(engine.player.x, engine.player.y,
                    engine.player.x + (float) Math.cos(ang) * engine.player.stats.range,
                    engine.player.y + (float) Math.sin(ang) * engine.player.stats.range, paint);
        }

        // Fighters with REAL sprites!
        for (Fighter f : engine.fighters) {
            if (!f.isVisibleTo(0, engine.player.x, engine.player.y)) continue;

            // Team ring & shadow
            paint.setColor(Color.argb(90, 0, 0, 0));
            c.drawOval(new RectF(f.x - 30, f.y + 16, f.x + 30, f.y + 38), paint);
            paint.setColor(f.team == 0 ? Color.parseColor("#38BDF8") : Color.parseColor("#EF4444"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6f);
            c.drawCircle(f.x, f.y + 8f, Fighter.RADIUS + 5f, paint);
            paint.setStyle(Paint.Style.FILL);

            Bitmap sheet = sprites.getHeroSheet(f.stats);
            paint.setAlpha(f.inBush ? 150 : 255);
            RectF dst = new RectF(f.x - 56f, f.y - 68f, f.x + 56f, f.y + 44f);
            if (sheet != null) {
                int fw = sheet.getWidth() / SpriteManager.SHEET_COLS;
                int fh = sheet.getHeight() / SpriteManager.SHEET_ROWS;
                int col = f.getAnimCol();
                int row = f.getAnimRow();
                Rect src = new Rect(col * fw, row * fh, (col + 1) * fw, (row + 1) * fh);
                c.save();
                if (f.facingLeft) c.scale(-1f, 1f, f.x, f.y);
                c.drawBitmap(sheet, src, dst, paint);
                c.restore();
            } else {
                Bitmap sp = sprites.getHeroSprite(f.stats);
                if (sp != null) {
                    c.save();
                    if (f.facingLeft) c.scale(-1f, 1f, f.x, f.y);
                    c.drawBitmap(sp, null, new RectF(f.x - 44f, f.y - 52f, f.x + 44f, f.y + 36f), paint);
                    c.restore();
                } else {
                    paint.setColor(f.hitFlashTimer > 0f ? Color.WHITE : f.stats.color);
                    c.drawCircle(f.x, f.y, Fighter.RADIUS, paint);
                }
            }
            paint.setAlpha(255);

            // Name + HP + Ammo
            float bw = 82f, bx = f.x - bw * 0.5f, by = f.y - 68f;
            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(19f);
            paint.setFakeBoldText(true);
            c.drawText(f.displayName, f.x, by - 6f, paint);

            paint.setColor(Color.BLACK);
            c.drawRect(bx - 2, by - 2, bx + bw + 2, by + 12, paint);
            paint.setColor(f.team == 0 ? Color.parseColor("#22C55E") : Color.parseColor("#EF4444"));
            c.drawRect(bx, by, bx + bw * Math.max(0f, (float) f.hp / f.maxHp), by + 10, paint);

            if (f.isPlayer) {
                paint.setColor(Color.parseColor("#FACC15"));
                c.drawRect(bx, by + 13, bx + bw * (f.ammo / 3f), by + 19, paint);
            }
            if (f.gems > 0) {
                paint.setColor(Color.parseColor("#E879F9"));
                paint.setTextSize(24f);
                c.drawText("💎" + f.gems, f.x, by - 26f, paint);
            }
        }

        // Projectiles
        for (Projectile p : engine.projectiles) {
            paint.setColor(p.color);
            c.drawCircle(p.x, p.y, p.radius, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(p.x, p.y, p.radius * 0.45f, paint);
        }

        // Floating damage numbers
        for (GameEngine.FloatingText ft : engine.texts) {
            paint.setColor(ft.color);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(28f);
            paint.setFakeBoldText(true);
            c.drawText(ft.text, ft.x, ft.y, paint);
        }

        c.restore();

        // Night mode overlay
        if (config.nightMode) {
            c.drawColor(Color.argb(110, 10, 15, 40));
        }

        // Top Match HUD
        paint.setColor(Color.argb(200, 15, 23, 42));
        c.drawRoundRect(new RectF(w * 0.5f - 230f, 14f, w * 0.5f + 230f, 82f), 20, 20, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(30f);
        paint.setFakeBoldText(true);
        paint.setColor(Color.parseColor("#38BDF8"));
        c.drawText("СИНИЕ: " + ("BOUNTY".equals(config.gameMode) ? engine.blueKills : engine.blueGems), w * 0.5f - 115f, 58f, paint);
        paint.setColor(Color.parseColor("#F87171"));
        c.drawText("КРАСНЫЕ: " + ("BOUNTY".equals(config.gameMode) ? engine.redKills : engine.redGems), w * 0.5f + 115f, 58f, paint);

        // Ping badge
        if (online.connected) {
            paint.setColor(Color.parseColor("#4ADE80"));
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setTextSize(22f);
            c.drawText("🌐 " + online.pingMs + "ms", w - 24f, 44f, paint);
        }

        if (engine.countdownTimer > 0f) {
            paint.setColor(Color.parseColor("#FACC15"));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(38f);
            c.drawText("ОТСЧЁТ: " + (int) Math.ceil(engine.countdownTimer) + "с!", w * 0.5f, 128f, paint);
        }

        btnExitMatch.set(22f, 16f, 148f, 76f);
        drawBrawlButton(c, btnExitMatch, "МЕНЮ", Color.argb(190, 51, 65, 85));

        float lBaseX = leftPointerId != -1 ? leftCenterX : 180f;
        float lBaseY = leftPointerId != -1 ? leftCenterY : h - 180f;
        drawJoystick(c, lBaseX, lBaseY, leftPointerId != -1 ? leftKnobX : lBaseX, leftPointerId != -1 ? leftKnobY : lBaseY, Color.parseColor("#38BDF8"));

        float rBaseX = rightPointerId != -1 ? rightCenterX : w - 180f;
        float rBaseY = rightPointerId != -1 ? rightCenterY : h - 180f;
        drawJoystick(c, rBaseX, rBaseY, rightPointerId != -1 ? rightKnobX : rBaseX, rightPointerId != -1 ? rightKnobY : rBaseY, Color.parseColor("#EF4444"));

        btnUlt.set(w - 385f, h - 220f, w - 260f, h - 95f);
        boolean ultReady = engine.player.superCharge >= 100f;
        drawBrawlButton(c, btnUlt, ultReady ? "УЛЬТА!" : ((int) engine.player.superCharge + "%"),
                ultReady ? Color.parseColor("#EAB308") : Color.argb(170, 100, 116, 139));

        if (engine.winnerTeam != -1) {
            paint.setColor(Color.argb(200, 0, 0, 0));
            c.drawRect(0, 0, w, h, paint);
            paint.setColor(engine.winnerTeam == 0 ? Color.parseColor("#4ADE80") : Color.parseColor("#F87171"));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(82f);
            paint.setFakeBoldText(true);
            c.drawText(engine.winnerTeam == 0 ? "ПОБЕДА!" : "ПОРАЖЕНИЕ!", w * 0.5f, h * 0.40f, paint);
            paint.setColor(Color.parseColor("#FACC15"));
            paint.setTextSize(34f);
            c.drawText("Награда: +" + engine.rewardCoins + " 🪙   |   " + (engine.rewardTrophies >= 0 ? "+" : "") + engine.rewardTrophies + " 🏆", w * 0.5f, h * 0.52f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(28f);
            c.drawText("Нажми на экран, чтобы вернуться в лобби", w * 0.5f, h * 0.64f, paint);
        }
    }

    private void drawJoystick(Canvas c, float cx, float cy, float kx, float ky, int color) {
        paint.setColor(Color.argb(85, 255, 255, 255));
        c.drawCircle(cx, cy, 110f, paint);
        paint.setColor(color);
        paint.setAlpha(210);
        c.drawCircle(kx, ky, 48f, paint);
        paint.setAlpha(255);
    }

    private void drawPill(Canvas c, RectF r, String text, int color) {
        paint.setColor(color);
        c.drawRoundRect(r, 18, 18, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(24f);
        paint.setFakeBoldText(true);
        c.drawText(text, r.centerX(), r.centerY() + 8f, paint);
    }

    private void drawBrawlButton(Canvas c, RectF r, String text, int color) {
        paint.setColor(Color.argb(140, 0, 0, 0));
        c.drawRoundRect(new RectF(r.left, r.top + 6, r.right, r.bottom + 6), 22, 22, paint);
        paint.setColor(color);
        c.drawRoundRect(r, 22, 22, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(28f);
        paint.setFakeBoldText(true);
        c.drawText(text, r.centerX(), r.centerY() + 10f, paint);
    }

    private void handleShopPurchase(ShopItem item) {
        if ("COINS".equals(item.currency) && profile.coins < item.price) {
            host.onShowToast("Недостаточно монет!"); return;
        }
        if ("GEMS".equals(item.currency) && profile.gems < item.price) {
            host.onShowToast("Недостаточно самоцветов!"); return;
        }
        if ("COINS".equals(item.currency)) profile.coins -= item.price;
        if ("GEMS".equals(item.currency)) profile.gems -= item.price;

        if ("COINS_PACK".equals(item.type)) {
            profile.coins += item.amount;
            profile.powerPoints += 30;
            shopPopupText = "Получено: +" + item.amount + " 🪙 и +30 ⚡!";
        } else if ("POWER_POINTS".equals(item.type)) {
            profile.powerPoints += item.amount;
            shopPopupText = "Получено: +" + item.amount + " Очков Силы ⚡!";
        } else if ("GEMS_PACK".equals(item.type)) {
            profile.gems += item.amount;
            shopPopupText = "Получено: +" + item.amount + " Самоцветов 💎!";
        } else {
            // WILD_BOX or MEGA_BOX
            int cWon = (60 + rng.nextInt(90)) * item.amount;
            int ppWon = (20 + rng.nextInt(35)) * item.amount;
            profile.coins += cWon;
            profile.powerPoints += ppWon;
            String extra = "";
            for (HeroStats h : config.heroes) {
                if (!profile.unlockedHeroes.contains(h.id) && rng.nextInt(100) < (25 * item.amount)) {
                    profile.unlockHero(h.id);
                    extra = " + НОВЫЙ БОЕЦ: " + h.name + "!";
                    break;
                }
            }
            shopPopupText = "🎁 +" + cWon + " 🪙, +" + ppWon + " ⚡" + extra;
        }
        profile.save();
        shopPopupTimer = 2.6f;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        int pid = e.getPointerId(idx);
        float x = e.getX(idx), y = e.getY(idx);

        if (action == MotionEvent.ACTION_DOWN && btnVersion.contains(x, y) && screen != Screen.PLAYING) {
            long now = System.currentTimeMillis();
            if (now - lastVersionTapMs > 1500) versionTapCount = 0;
            lastVersionTapMs = now;
            if (++versionTapCount >= 5) { versionTapCount = 0; host.onRequestDevPanel(); }
            return true;
        }

        if (screen == Screen.LOBBY && action == MotionEvent.ACTION_DOWN) {
            if (btnPlay.contains(x, y)) {
                if (config.onlineEnabled) {
                    matchmakingTimer = 0f;
                    screen = Screen.MATCHMAKING;
                    if (!online.connected) {
                        online.connect(config.onlineServerUrl, config.defaultRoom, profile.playerName, profile.selectedHeroId, null);
                    }
                } else {
                    engine.startMatch(config.getHeroById(profile.selectedHeroId), false);
                    screen = Screen.PLAYING;
                }
            } else if (btnShop.contains(x, y)) {
                screen = Screen.SHOP;
            } else if (btnBrawlers.contains(x, y)) {
                screen = Screen.BRAWLERS;
            } else if (btnOnlineRoom.contains(x, y)) {
                host.onRequestOnlineRoomDialog();
            } else if (btnUpdate.contains(x, y)) {
                host.onRequestManualUpdateCheck();
            } else if (lobbyHeroTapRect.contains(x, y)) {
                int[] showcase = {Fighter.ANIM_ATTACK, Fighter.ANIM_SUPER, Fighter.ANIM_VICTORY, Fighter.ANIM_RUN};
                lobbyAnimState = showcase[rng.nextInt(showcase.length)];
                lobbyAnimTimer = 0f;
            }
            return true;
        }

        if (screen == Screen.BRAWLERS && action == MotionEvent.ACTION_DOWN) {
            if (btnBack.contains(x, y)) { screen = Screen.LOBBY; return true; }
            for (int i = 0; i < cardRects.size() && i < config.heroes.size(); i++) {
                HeroStats hs = config.heroes.get(i);
                if (i < actionRects.size() && actionRects.get(i).contains(x, y)) {
                    if (!profile.isUnlocked(hs.id, config)) {
                        if (hs.priceGems > 0 && profile.gems >= hs.priceGems) {
                            profile.gems -= hs.priceGems; profile.unlockHero(hs.id);
                            host.onShowToast("Открыт боец " + hs.name + "!");
                        } else if (hs.priceGems == 0 && profile.coins >= hs.priceCoins) {
                            profile.coins -= hs.priceCoins; profile.unlockHero(hs.id);
                            host.onShowToast("Открыт боец " + hs.name + "!");
                        } else {
                            host.onShowToast("Недостаточно валюты!");
                        }
                    } else if (profile.upgradeHero(hs.id)) {
                        host.onShowToast(hs.name + " улучшен до Силы " + profile.getPowerLevel(hs.id) + "!");
                    } else {
                        host.onShowToast("Нужно больше монет или очков силы!");
                    }
                    return true;
                } else if (cardRects.get(i).contains(x, y) && profile.isUnlocked(hs.id, config)) {
                    profile.selectedHeroId = hs.id;
                    profile.save();
                    host.onShowToast("Выбран боец: " + hs.name);
                    return true;
                }
            }
            return true;
        }

        if (screen == Screen.SHOP && action == MotionEvent.ACTION_DOWN) {
            if (btnBack.contains(x, y)) { screen = Screen.LOBBY; return true; }
            for (int i = 0; i < cardRects.size() && i < config.shop.size(); i++) {
                if (cardRects.get(i).contains(x, y)) {
                    handleShopPurchase(config.shop.get(i));
                    return true;
                }
            }
            return true;
        }

        if (screen == Screen.PLAYING) {
            if (engine.winnerTeam != -1) {
                if (action == MotionEvent.ACTION_DOWN) screen = Screen.LOBBY;
                return true;
            }
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                if (btnExitMatch.contains(x, y)) { screen = Screen.LOBBY; return true; }
                if (btnUlt.contains(x, y) && engine.player != null) {
                    engine.fireSuper(engine.player, engine.getAutoAimAngle(engine.player));
                    return true;
                }
                if (x < getWidth() * 0.5f && leftPointerId == -1) {
                    leftPointerId = pid; leftCenterX = x; leftCenterY = y; leftKnobX = x; leftKnobY = y;
                } else if (x >= getWidth() * 0.5f && rightPointerId == -1) {
                    rightPointerId = pid; rightCenterX = x; rightCenterY = y; rightKnobX = x; rightKnobY = y; rightDragged = false;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    float px = e.getX(i), py = e.getY(i);
                    if (id == leftPointerId) {
                        float dx = px - leftCenterX, dy = py - leftCenterY, d = (float) Math.hypot(dx, dy);
                        if (d > 110f) { dx = dx / d * 110f; dy = dy / d * 110f; }
                        leftKnobX = leftCenterX + dx; leftKnobY = leftCenterY + dy;
                    } else if (id == rightPointerId) {
                        float dx = px - rightCenterX, dy = py - rightCenterY, d = (float) Math.hypot(dx, dy);
                        if (d > 24f) rightDragged = true;
                        if (d > 110f) { dx = dx / d * 110f; dy = dy / d * 110f; }
                        rightKnobX = rightCenterX + dx; rightKnobY = rightCenterY + dy;
                    }
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
                if (pid == leftPointerId) leftPointerId = -1;
                else if (pid == rightPointerId) {
                    if (engine.player != null) {
                        float angle = rightDragged ? (float) Math.atan2(rightKnobY - rightCenterY, rightKnobX - rightCenterX) : engine.getAutoAimAngle(engine.player);
                        engine.fireAttack(engine.player, angle);
                    }
                    rightPointerId = -1;
                }
            }
        }
        return true;
    }
}
