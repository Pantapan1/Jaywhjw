package com.rumblewild.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

public class GameView extends SurfaceView implements Runnable {

    public enum Screen { SPLASH, MENU, PLAYING }

    public interface HostListener {
        void onRequestDevPanel();
        void onRequestManualUpdateCheck();
    }

    private Thread renderThread;
    private volatile boolean running = false;
    private final ConfigManager config;
    private final GameEngine engine;
    private final HostListener host;

    public Screen screen = Screen.SPLASH;
    public String splashStatus = "Загрузка Rumble Wild...";
    public int splashProgress = 15;
    private int selectedHeroIdx = 0;

    private Bitmap bannerBitmap;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Virtual joysticks
    private int leftPointerId = -1;
    private float leftCenterX, leftCenterY, leftKnobX, leftKnobY;
    private int rightPointerId = -1;
    private float rightCenterX, rightCenterY, rightKnobX, rightKnobY;
    private boolean rightDragged = false;

    // Secret Dev Panel 5-tap counter
    private int versionTapCount = 0;
    private long lastVersionTapMs = 0;

    // UI hitboxes
    private final RectF btnPlay = new RectF();
    private final RectF btnUpdate = new RectF();
    private final RectF btnPrevHero = new RectF();
    private final RectF btnNextHero = new RectF();
    private final RectF btnVersion = new RectF();
    private final RectF btnUlt = new RectF();
    private final RectF btnExitMatch = new RectF();

    public GameView(Context ctx, ConfigManager config, HostListener host) {
        super(ctx);
        this.config = config;
        this.engine = new GameEngine(config);
        this.host = host;
        try {
            bannerBitmap = BitmapFactory.decodeResource(getResources(), R.drawable.loading_banner);
        } catch (Exception ignored) {}
    }

    public void setSplashStatus(String status, int progress) {
        this.splashStatus = status;
        this.splashProgress = progress;
    }

    public void enterMenu() {
        this.screen = Screen.MENU;
    }

    public void resume() {
        running = true;
        renderThread = new Thread(this);
        renderThread.start();
    }

    public void pause() {
        running = false;
        try {
            if (renderThread != null) renderThread.join(500);
        } catch (InterruptedException ignored) {}
    }

    @Override
    public void run() {
        long lastTime = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - lastTime) / 1_000_000_000f);
            lastTime = now;

            if (screen == Screen.PLAYING) {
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
                    try {
                        drawFrame(canvas);
                    } finally {
                        holder.unlockCanvasAndPost(canvas);
                    }
                }
            }

            try { Thread.sleep(16); } catch (InterruptedException ignored) {}
        }
    }

    private void drawFrame(Canvas c) {
        int w = c.getWidth();
        int h = c.getHeight();
        if (screen == Screen.SPLASH) {
            drawSplash(c, w, h);
        } else if (screen == Screen.MENU) {
            drawMenu(c, w, h);
        } else {
            drawArena(c, w, h);
        }
    }

    private void drawSplash(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#1E3A2F"));
        if (bannerBitmap != null) {
            c.drawBitmap(bannerBitmap, null, new Rect(0, 0, w, h), null);
        }
        // Bottom progress bar overlay
        float barW = w * 0.56f;
        float barH = 44f;
        float bx = (w - barW) * 0.5f;
        float by = h - 110f;

        paint.setColor(Color.argb(210, 45, 28, 16));
        c.drawRoundRect(new RectF(bx - 6, by - 6, bx + barW + 6, by + barH + 6), 22, 22, paint);

        paint.setColor(Color.parseColor("#4ADE80"));
        float fill = Math.max(0.05f, Math.min(1f, splashProgress / 100f));
        c.drawRoundRect(new RectF(bx, by, bx + barW * fill, by + barH), 18, 18, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(28f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        c.drawText(splashStatus + " (" + splashProgress + "%)", w * 0.5f, by + 31f, paint);
    }

    private void drawMenu(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#14532D"));
        if (bannerBitmap != null) {
            paint.setAlpha(75);
            c.drawBitmap(bannerBitmap, null, new Rect(0, 0, w, h), paint);
            paint.setAlpha(255);
        }

        // Title & News
        paint.setColor(Color.parseColor("#FEF08A"));
        paint.setTextSize(68f);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(true);
        c.drawText("RUMBLE WILD", 60f, 100f, paint);

        paint.setColor(Color.argb(180, 15, 23, 42));
        c.drawRoundRect(new RectF(60f, 125f, w - 60f, 185f), 16, 16, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(28f);
        paint.setFakeBoldText(false);
        c.drawText("Новости: " + config.news, 85f, 165f, paint);

        // Hero Selector Card
        HeroStats hero = config.heroes.isEmpty() ? null : config.heroes.get(selectedHeroIdx % config.heroes.size());
        float cx = w * 0.34f;
        float cy = h * 0.56f;

        if (hero != null) {
            paint.setColor(Color.argb(190, 20, 40, 30));
            c.drawRoundRect(new RectF(60f, 215f, w * 0.62f, h - 85f), 28, 28, paint);

            // Hero avatar circle
            paint.setColor(hero.color);
            c.drawCircle(cx, cy - 35f, 75f, paint);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(7f);
            c.drawCircle(cx, cy - 35f, 75f, paint);
            paint.setStyle(Paint.Style.FILL);

            // Cute eyes
            paint.setColor(Color.WHITE);
            c.drawCircle(cx - 22f, cy - 45f, 14f, paint);
            c.drawCircle(cx + 22f, cy - 45f, 14f, paint);
            paint.setColor(Color.BLACK);
            c.drawCircle(cx - 20f, cy - 45f, 7f, paint);
            c.drawCircle(cx + 24f, cy - 45f, 7f, paint);

            paint.setColor(Color.WHITE);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(38f);
            paint.setFakeBoldText(true);
            c.drawText(hero.name, cx, cy + 85f, paint);

            paint.setTextSize(25f);
            paint.setFakeBoldText(false);
            paint.setColor(Color.parseColor("#CBD5E1"));
            c.drawText(hero.role + " | HP: " + hero.maxHp + " | Урон: " + hero.damage, cx, cy + 125f, paint);
            c.drawText("Ульта: " + hero.ultName, cx, cy + 160f, paint);
        }

        // Prev / Next Hero buttons
        btnPrevHero.set(85f, cy - 45f, 165f, cy + 35f);
        btnNextHero.set(w * 0.62f - 105f, cy - 45f, w * 0.62f - 25f, cy + 35f);
        drawButton(c, btnPrevHero, "<", Color.parseColor("#334155"));
        drawButton(c, btnNextHero, ">", Color.parseColor("#334155"));

        // Play Button
        btnPlay.set(w * 0.67f, h * 0.42f, w - 60f, h * 0.64f);
        drawButton(c, btnPlay, "В БОЙ 3v3!", Color.parseColor("#F59E0B"));

        // Check Updates Button
        btnUpdate.set(w * 0.67f, h * 0.69f, w - 60f, h * 0.83f);
        drawButton(c, btnUpdate, "ОБНОВЛЕНИЯ", Color.parseColor("#0284C7"));

        // Version label (5 taps opens Dev Panel)
        btnVersion.set(w - 380f, 35f, w - 40f, 105f);
        paint.setColor(Color.argb(140, 0, 0, 0));
        c.drawRoundRect(btnVersion, 14, 14, paint);
        paint.setColor(Color.parseColor("#A7F3D0"));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(24f);
        c.drawText("v" + BuildConfig.VERSION_NAME + " | OTA #" + config.configVersion, btnVersion.centerX(), btnVersion.centerY() + 9f, paint);
    }

    private void drawArena(Canvas c, int w, int h) {
        c.drawColor(Color.parseColor("#1E293B"));
        if (engine.player == null) return;

        float camX = engine.player.x - w * 0.5f;
        float camY = engine.player.y - h * 0.5f;
        camX = Math.max(0f, Math.min(Math.max(0f, engine.map.getWorldWidth() - w), camX));
        camY = Math.max(0f, Math.min(Math.max(0f, engine.map.getWorldHeight() - h), camY));

        c.save();
        c.translate(-camX, -camY);

        // Draw map tiles
        float ts = GameMap.TILE_SIZE;
        for (int r = 0; r < engine.map.rows; r++) {
            for (int col = 0; col < engine.map.cols; col++) {
                int t = engine.map.tiles[r][col];
                float x = col * ts;
                float y = r * ts;
                paint.setColor(((r + col) % 2 == 0) ? Color.parseColor("#86EFAC") : Color.parseColor("#6EE7B7"));
                c.drawRect(x, y, x + ts, y + ts, paint);

                if (t == GameMap.TILE_WALL) {
                    paint.setColor(Color.parseColor("#78350F"));
                    c.drawRoundRect(new RectF(x + 4, y + 4, x + ts - 4, y + ts - 4), 16, 16, paint);
                    paint.setColor(Color.parseColor("#92400E"));
                    c.drawRoundRect(new RectF(x + 12, y + 10, x + ts - 12, y + ts - 22), 12, 12, paint);
                } else if (t == GameMap.TILE_BUSH) {
                    paint.setColor(Color.parseColor("#15803D"));
                    c.drawCircle(x + ts * 0.35f, y + ts * 0.55f, ts * 0.32f, paint);
                    c.drawCircle(x + ts * 0.65f, y + ts * 0.55f, ts * 0.32f, paint);
                    paint.setColor(Color.parseColor("#16A34A"));
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.42f, ts * 0.34f, paint);
                } else if (t == GameMap.TILE_GEM_MINE) {
                    paint.setColor(Color.parseColor("#4C1D95"));
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.5f, ts * 0.38f, paint);
                    paint.setColor(Color.parseColor("#A855F7"));
                    c.drawCircle(x + ts * 0.5f, y + ts * 0.5f, ts * 0.22f, paint);
                }
            }
        }

        // Draw gems
        for (GameEngine.Gem g : engine.gems) {
            paint.setColor(Color.parseColor("#D946EF"));
            c.drawCircle(g.x, g.y, 16f, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(g.x - 4f, g.y - 4f, 5f, paint);
        }

        // Draw fighters
        for (Fighter f : engine.fighters) {
            if (!f.isVisibleTo(0, engine.player.x, engine.player.y)) continue;

            // Team ring
            paint.setColor(f.team == 0 ? Color.parseColor("#38BDF8") : Color.parseColor("#EF4444"));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(6f);
            c.drawCircle(f.x, f.y, Fighter.RADIUS + 6f, paint);
            paint.setStyle(Paint.Style.FILL);

            // Body
            paint.setColor(f.hitFlashTimer > 0f ? Color.WHITE : f.stats.color);
            if (f.inBush) paint.setAlpha(155);
            c.drawCircle(f.x, f.y, Fighter.RADIUS, paint);
            paint.setAlpha(255);

            // HP bar
            float bw = 74f;
            float bx = f.x - bw * 0.5f;
            float by = f.y - Fighter.RADIUS - 24f;
            paint.setColor(Color.BLACK);
            c.drawRect(bx - 2, by - 2, bx + bw + 2, by + 12, paint);
            paint.setColor(f.team == 0 ? Color.parseColor("#22C55E") : Color.parseColor("#EF4444"));
            c.drawRect(bx, by, bx + bw * Math.max(0f, (float) f.hp / f.stats.maxHp), by + 10, paint);

            // Ammo bar for player
            if (f.isPlayer) {
                paint.setColor(Color.parseColor("#FACC15"));
                c.drawRect(bx, by + 13, bx + bw * (f.ammo / 3f), by + 18, paint);
            }

            // Gems badge
            if (f.gems > 0) {
                paint.setColor(Color.parseColor("#E879F9"));
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(24f);
                paint.setFakeBoldText(true);
                c.drawText("💎" + f.gems, f.x, by - 8f, paint);
            }
        }

        // Draw projectiles
        for (Projectile p : engine.projectiles) {
            paint.setColor(p.color);
            c.drawCircle(p.x, p.y, p.radius, paint);
            paint.setColor(Color.WHITE);
            c.drawCircle(p.x, p.y, p.radius * 0.45f, paint);
        }

        c.restore();

        // HUD: Top score bar
        paint.setColor(Color.argb(190, 15, 23, 42));
        c.drawRoundRect(new RectF(w * 0.5f - 180f, 16f, w * 0.5f + 180f, 82f), 20, 20, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(34f);
        paint.setFakeBoldText(true);
        paint.setColor(Color.parseColor("#38BDF8"));
        c.drawText("СИНИЕ: " + engine.blueGems, w * 0.5f - 90f, 60f, paint);
        paint.setColor(Color.parseColor("#F87171"));
        c.drawText("КРАСНЫЕ: " + engine.redGems, w * 0.5f + 90f, 60f, paint);

        if (engine.countdownTimer > 0f) {
            paint.setColor(Color.parseColor("#FACC15"));
            paint.setTextSize(38f);
            String who = engine.countdownTeam == 0 ? "СИНИЕ" : "КРАСНЫЕ";
            c.drawText("ОТСЧЁТ (" + who + "): " + (int) Math.ceil(engine.countdownTimer) + "с", w * 0.5f, 128f, paint);
        }

        // Exit match button
        btnExitMatch.set(24f, 18f, 150f, 76f);
        drawButton(c, btnExitMatch, "МЕНЮ", Color.argb(180, 51, 65, 85));

        // Virtual Joysticks
        float lBaseX = leftPointerId != -1 ? leftCenterX : 180f;
        float lBaseY = leftPointerId != -1 ? leftCenterY : h - 180f;
        drawJoystick(c, lBaseX, lBaseY, leftPointerId != -1 ? leftKnobX : lBaseX, leftPointerId != -1 ? leftKnobY : lBaseY, Color.parseColor("#38BDF8"));

        float rBaseX = rightPointerId != -1 ? rightCenterX : w - 180f;
        float rBaseY = rightPointerId != -1 ? rightCenterY : h - 180f;
        drawJoystick(c, rBaseX, rBaseY, rightPointerId != -1 ? rightKnobX : rBaseX, rightPointerId != -1 ? rightKnobY : rBaseY, Color.parseColor("#EF4444"));

        // Ult button
        btnUlt.set(w - 380f, h - 220f, w - 260f, h - 100f);
        boolean ultReady = engine.player.superCharge >= 100f;
        drawButton(c, btnUlt, ultReady ? "УЛЬТА!" : ((int) engine.player.superCharge + "%"),
                ultReady ? Color.parseColor("#FACC15") : Color.argb(160, 100, 116, 139));

        // Match Result Overlay
        if (engine.winnerTeam != -1) {
            paint.setColor(Color.argb(190, 0, 0, 0));
            c.drawRect(0, 0, w, h, paint);
            paint.setColor(engine.winnerTeam == 0 ? Color.parseColor("#4ADE80") : Color.parseColor("#F87171"));
            paint.setTextSize(84f);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            c.drawText(engine.winnerTeam == 0 ? "ПОБЕДА!" : "ПОРАЖЕНИЕ!", w * 0.5f, h * 0.45f, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(34f);
            c.drawText("Нажми на экран, чтобы вернуться в меню", w * 0.5f, h * 0.58f, paint);
        }
    }

    private void drawJoystick(Canvas c, float cx, float cy, float kx, float ky, int color) {
        paint.setColor(Color.argb(90, 255, 255, 255));
        c.drawCircle(cx, cy, 110f, paint);
        paint.setColor(color);
        paint.setAlpha(200);
        c.drawCircle(kx, ky, 48f, paint);
        paint.setAlpha(255);
    }

    private void drawButton(Canvas c, RectF r, String text, int color) {
        paint.setColor(color);
        c.drawRoundRect(r, 22, 22, paint);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(30f);
        paint.setFakeBoldText(true);
        c.drawText(text, r.centerX(), r.centerY() + 10f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int idx = e.getActionIndex();
        int pid = e.getPointerId(idx);
        float x = e.getX(idx);
        float y = e.getY(idx);

        if (screen == Screen.MENU) {
            if (action == MotionEvent.ACTION_DOWN) {
                if (btnPlay.contains(x, y)) {
                    engine.startMatch(selectedHeroIdx);
                    screen = Screen.PLAYING;
                } else if (btnPrevHero.contains(x, y) && !config.heroes.isEmpty()) {
                    selectedHeroIdx = (selectedHeroIdx - 1 + config.heroes.size()) % config.heroes.size();
                } else if (btnNextHero.contains(x, y) && !config.heroes.isEmpty()) {
                    selectedHeroIdx = (selectedHeroIdx + 1) % config.heroes.size();
                } else if (btnUpdate.contains(x, y)) {
                    host.onRequestManualUpdateCheck();
                } else if (btnVersion.contains(x, y)) {
                    long now = System.currentTimeMillis();
                    if (now - lastVersionTapMs > 1500) versionTapCount = 0;
                    lastVersionTapMs = now;
                    versionTapCount++;
                    if (versionTapCount >= 5) {
                        versionTapCount = 0;
                        host.onRequestDevPanel();
                    }
                }
            }
            return true;
        }

        if (screen == Screen.PLAYING) {
            if (engine.winnerTeam != -1) {
                if (action == MotionEvent.ACTION_DOWN) screen = Screen.MENU;
                return true;
            }

            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                if (btnExitMatch.contains(x, y)) {
                    screen = Screen.MENU;
                    return true;
                }
                if (btnUlt.contains(x, y) && engine.player != null) {
                    engine.fireSuper(engine.player, engine.getAutoAimAngle(engine.player));
                    return true;
                }
                if (x < getWidth() * 0.5f && leftPointerId == -1) {
                    leftPointerId = pid;
                    leftCenterX = x; leftCenterY = y;
                    leftKnobX = x; leftKnobY = y;
                } else if (x >= getWidth() * 0.5f && rightPointerId == -1) {
                    rightPointerId = pid;
                    rightCenterX = x; rightCenterY = y;
                    rightKnobX = x; rightKnobY = y;
                    rightDragged = false;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    float px = e.getX(i), py = e.getY(i);
                    if (id == leftPointerId) {
                        float dx = px - leftCenterX, dy = py - leftCenterY;
                        float d = (float) Math.hypot(dx, dy);
                        if (d > 110f) { dx = dx / d * 110f; dy = dy / d * 110f; }
                        leftKnobX = leftCenterX + dx; leftKnobY = leftCenterY + dy;
                    } else if (id == rightPointerId) {
                        float dx = px - rightCenterX, dy = py - rightCenterY;
                        float d = (float) Math.hypot(dx, dy);
                        if (d > 24f) rightDragged = true;
                        if (d > 110f) { dx = dx / d * 110f; dy = dy / d * 110f; }
                        rightKnobX = rightCenterX + dx; rightKnobY = rightCenterY + dy;
                    }
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
                if (pid == leftPointerId) {
                    leftPointerId = -1;
                } else if (pid == rightPointerId) {
                    if (engine.player != null) {
                        float angle = rightDragged
                                ? (float) Math.atan2(rightKnobY - rightCenterY, rightKnobX - rightCenterX)
                                : engine.getAutoAimAngle(engine.player);
                        engine.fireAttack(engine.player, angle);
                    }
                    rightPointerId = -1;
                }
            }
        }
        return true;
    }
}
