package com.rumblewild.game;

public class Fighter {
    public static final float RADIUS = 34f;
    public static final float ANIM_FPS = 12.0f;
    public static final int ANIM_IDLE = 0;
    public static final int ANIM_RUN = 1;
    public static final int ANIM_ATTACK = 2;
    public static final int ANIM_SUPER = 3;
    public static final int ANIM_HURT = 4;
    public static final int ANIM_VICTORY = 5;

    public final int team;
    public final boolean isPlayer;
    public boolean isRemoteOnline = false;
    public String remoteId = null;
    public String displayName;
    public final HeroStats stats;
    public final float spawnX, spawnY;
    public final float powerMult;

    public float x, y, vx, vy;
    public float aimAngle = 0f;
    public int hp, maxHp;
    public float ammo = 3f;
    public float superCharge = 0f;
    public int gems = 0;
    public int kills = 0;
    public boolean alive = true;
    public float respawnTimer = 0f;
    public float attackCooldown = 0f;
    public float shieldTimer = 0f;
    public float hitFlashTimer = 0f;
    public float timeSinceCombat = 0f;
    public float jumpCooldown = 0f;
    public boolean inBush = false;
    public float revealTimer = 0f;

    // 12 FPS animation state
    public int animState = ANIM_IDLE;
    public float animTimer = 0f;
    public float animLockTimer = 0f;
    public boolean facingLeft = false;
    public boolean movedThisFrame = false;

    public Fighter(int team, boolean isPlayer, String name, HeroStats stats, float spawnX, float spawnY, float powerMult) {
        this.team = team;
        this.isPlayer = isPlayer;
        this.displayName = name;
        this.stats = stats;
        this.spawnX = spawnX;
        this.spawnY = spawnY;
        this.powerMult = powerMult;
        this.maxHp = Math.round(stats.maxHp * powerMult);
        respawn();
    }

    public void respawn() {
        this.x = spawnX; this.y = spawnY;
        this.vx = 0; this.vy = 0;
        this.hp = maxHp;
        this.ammo = 3f;
        this.alive = true;
        this.respawnTimer = 0f;
        this.shieldTimer = 2.0f;
        this.timeSinceCombat = 0f;
        this.animState = ANIM_IDLE;
        this.animTimer = 0f;
        this.animLockTimer = 0f;
    }

    public void triggerAnim(int state, float lockDurationSec) {
        if (this.animState != state || state == ANIM_ATTACK || state == ANIM_HURT || state == ANIM_SUPER) {
            this.animState = state;
            this.animTimer = 0f;
        }
        this.animLockTimer = Math.max(this.animLockTimer, lockDurationSec);
    }

    public static int getRowForState(int state) {
        if (state == ANIM_IDLE) return 0;
        if (state == ANIM_RUN) return 1;
        if (state == ANIM_ATTACK) return 2;
        return 3; // SUPER (cols 0,1), HURT (col 2), VICTORY (col 3)
    }

    public static int getColForState(int state, float timer) {
        if (state == ANIM_IDLE) {
            return ((int) (timer * 6.5f)) % 4;
        } else if (state == ANIM_RUN) {
            return ((int) (timer * 11.0f)) % 4;
        } else if (state == ANIM_ATTACK) {
            return Math.min(3, (int) (timer * 11.0f));
        } else if (state == ANIM_SUPER) {
            return ((int) (timer * 7.5f)) % 2;
        } else if (state == ANIM_HURT) {
            return 2;
        } else {
            return 3; // VICTORY
        }
    }

    public int getAnimRow() {
        return getRowForState(animState);
    }

    public int getAnimCol() {
        return getColForState(animState, animTimer);
    }

    public boolean isVisibleTo(int viewerTeam, float viewerX, float viewerY) {
        if (!alive) return false;
        if (team == viewerTeam) return true;
        if (!inBush || revealTimer > 0f) return true;
        return Math.hypot(x - viewerX, y - viewerY) < 230f;
    }

    public void update(float dt, GameMap map, ConfigManager cfg) {
        animTimer += dt;
        if (animLockTimer > 0f) {
            animLockTimer -= dt;
        }

        if (!alive) {
            respawnTimer -= dt;
            if (respawnTimer <= 0f) respawn();
            return;
        }

        if (attackCooldown > 0f) attackCooldown -= dt;
        if (shieldTimer > 0f) shieldTimer -= dt;
        if (hitFlashTimer > 0f) hitFlashTimer -= dt;
        if (revealTimer > 0f) revealTimer -= dt;
        if (jumpCooldown > 0f) jumpCooldown -= dt;
        timeSinceCombat += dt;

        // Auto-heal out of combat
        if (timeSinceCombat >= cfg.physics.autoHealDelaySec && hp < maxHp) {
            hp = Math.min(maxHp, hp + Math.round(maxHp * (cfg.physics.autoHealPercentPerSec / 100f) * dt));
        }

        // Reload ammo
        float reloadMult = "MADNESS_2X".equals(cfg.eventModifier) ? 1.8f : 1.0f;
        float reloadRate = (1000f / Math.max(250, stats.reloadMs)) * reloadMult;
        if (ammo < 3f) ammo = Math.min(3f, ammo + reloadRate * dt);

        // Apply custom tile effects
        int tileId = map.getTileAtWorld(x, y);
        CustomTile ct = cfg.getTileDef(tileId);
        inBush = map.isInBush(x, y, cfg);
        if (ct != null) {
            if (ct.damagePerSec > 0) {
                hp -= Math.round(ct.damagePerSec * dt);
                hitFlashTimer = 0.08f;
                timeSinceCombat = 0f;
                if (animLockTimer <= 0f) triggerAnim(ANIM_HURT, 0.35f);
            }
            if (ct.healPerSec > 0 && hp < maxHp) {
                hp = Math.min(maxHp, hp + Math.round(ct.healPerSec * dt));
            }
            if (ct.jumpBoost > 0f && jumpCooldown <= 0f) {
                vx += (float) Math.cos(aimAngle) * ct.jumpBoost;
                vy += (float) Math.sin(aimAngle) * ct.jumpBoost;
                jumpCooldown = 1.2f;
                triggerAnim(ANIM_VICTORY, 0.6f);
            }
        }

        // Knockback/jump velocity with friction
        if (Math.hypot(vx, vy) > 5f) {
            float nx = x + vx * dt;
            float ny = y + vy * dt;
            float r = RADIUS * 0.8f * cfg.physics.hitboxScale;
            if (!map.isSolid(nx, y, r, cfg)) x = nx;
            if (!map.isSolid(x, ny, r, cfg)) y = ny;
            vx *= cfg.physics.friction;
            vy *= cfg.physics.friction;
        }

        // Update idle/run animation state when no one-shot animation is locked
        if (animLockTimer <= 0f && animState != ANIM_VICTORY) {
            int nextState = movedThisFrame ? ANIM_RUN : ANIM_IDLE;
            if (animState != nextState) {
                animState = nextState;
                animTimer = 0f;
            }
        }
        movedThisFrame = false;
    }

    public void move(float dx, float dy, float dt, GameMap map, ConfigManager cfg) {
        if (!alive) return;
        float len = (float) Math.hypot(dx, dy);
        if (len > 0.05f) {
            movedThisFrame = true;
            float nx = dx / len;
            float ny = dy / len;
            aimAngle = (float) Math.atan2(ny, nx);
            if (Math.abs(nx) > 0.12f) facingLeft = (nx < 0f);
            CustomTile ct = cfg.getTileDef(map.getTileAtWorld(x, y));
            float tileSpeed = ct != null ? ct.speedMult : 1.0f;
            float modSpeed = "SPEED_BOOST".equals(cfg.eventModifier) ? 1.4f : 1.0f;
            float step = stats.speed * cfg.physics.speedMultiplier * tileSpeed * modSpeed * Math.min(1f, len) * dt;
            float r = RADIUS * 0.8f * cfg.physics.hitboxScale;
            if (!map.isSolid(x + nx * step, y, r, cfg)) x += nx * step;
            if (!map.isSolid(x, y + ny * step, r, cfg)) y += ny * step;
        }
    }
}
