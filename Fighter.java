package com.rumblewild.game;

public class Fighter {
    public static final float RADIUS = 32f;

    public final int team; // 0 = Blue (Player team), 1 = Red (Enemies)
    public final boolean isPlayer;
    public final HeroStats stats;
    public final float spawnX, spawnY;

    public float x, y;
    public float aimAngle = 0f;
    public int hp;
    public float ammo = 3f;
    public float superCharge = 0f; // 0..100
    public int gems = 0;
    public boolean alive = true;
    public float respawnTimer = 0f;
    public float attackCooldown = 0f;
    public float shieldTimer = 0f;
    public float hitFlashTimer = 0f;
    public boolean inBush = false;
    public float revealTimer = 0f;

    public Fighter(int team, boolean isPlayer, HeroStats stats, float spawnX, float spawnY) {
        this.team = team;
        this.isPlayer = isPlayer;
        this.stats = stats;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        respawn();
    }

    public void respawn() {
        this.x = spawnX;
        this.y = spawnY;
        this.hp = stats.maxHp;
        this.ammo = 3f;
        this.alive = true;
        this.respawnTimer = 0f;
        this.shieldTimer = 2.0f;
    }

    public boolean isVisibleTo(int viewerTeam, float viewerX, float viewerY) {
        if (!alive) return false;
        if (team == viewerTeam) return true;
        if (!inBush || revealTimer > 0f) return true;
        return Math.hypot(x - viewerX, y - viewerY) < 220f;
    }

    public void update(float dt, GameMap map) {
        if (!alive) {
            respawnTimer -= dt;
            if (respawnTimer <= 0f) respawn();
            return;
        }
        if (attackCooldown > 0f) attackCooldown -= dt;
        if (shieldTimer > 0f) shieldTimer -= dt;
        if (hitFlashTimer > 0f) hitFlashTimer -= dt;
        if (revealTimer > 0f) revealTimer -= dt;

        float reloadRate = 1000f / Math.max(300, stats.reloadMs);
        if (ammo < 3f) {
            ammo = Math.min(3f, ammo + reloadRate * dt);
        }
        inBush = map.isInBush(x, y);
    }

    public void move(float dx, float dy, float dt, GameMap map) {
        if (!alive) return;
        float len = (float) Math.hypot(dx, dy);
        if (len > 0.01f) {
            float nx = dx / len;
            float ny = dy / len;
            float step = stats.speed * Math.min(1f, len) * dt;
            float nextX = x + nx * step;
            float nextY = y + ny * step;
            if (!map.isSolid(nextX, y, RADIUS * 0.8f)) x = nextX;
            if (!map.isSolid(x, nextY, RADIUS * 0.8f)) y = nextY;
        }
    }
}
