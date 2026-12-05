package com.rumblewild.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameEngine {
    public static class Gem {
        public float x, y;
        public Gem(float x, float y) { this.x = x; this.y = y; }
    }

    public final ConfigManager config;
    public GameMap map;
    public final List<Fighter> fighters = new ArrayList<>();
    public final List<Projectile> projectiles = new ArrayList<>();
    public final List<Gem> gems = new ArrayList<>();
    public Fighter player;

    public int blueGems = 0;
    public int redGems = 0;
    public float countdownTimer = -1f;
    public int countdownTeam = -1;
    public int winnerTeam = -1; // -1 playing, 0 blue won, 1 red won
    private float gemSpawnTimer = 2.0f;
    private final Random rng = new Random();

    public GameEngine(ConfigManager config) {
        this.config = config;
        this.map = config.map;
    }

    public void startMatch(int selectedHeroIndex) {
        this.map = config.map;
        fighters.clear();
        projectiles.clear();
        gems.clear();
        winnerTeam = -1;
        countdownTimer = -1f;
        countdownTeam = -1;
        gemSpawnTimer = 2.0f;

        List<HeroStats> heroes = config.heroes;
        if (heroes.isEmpty()) return;

        List<float[]> blueSpawns = map.getSpawns(GameMap.TILE_BLUE_SPAWN);
        List<float[]> redSpawns = map.getSpawns(GameMap.TILE_RED_SPAWN);

        HeroStats playerHero = heroes.get(selectedHeroIndex % heroes.size());
        float[] pSpawn = blueSpawns.get(0);
        player = new Fighter(0, true, playerHero, pSpawn[0], pSpawn[1]);
        fighters.add(player);

        // 2 Blue allies
        for (int i = 1; i < 3; i++) {
            float[] sp = blueSpawns.get(i % blueSpawns.size());
            HeroStats h = heroes.get((selectedHeroIndex + i) % heroes.size());
            fighters.add(new Fighter(0, false, h, sp[0], sp[1]));
        }

        // 3 Red enemies
        for (int i = 0; i < 3; i++) {
            float[] sp = redSpawns.get(i % redSpawns.size());
            HeroStats h = heroes.get(rng.nextInt(heroes.size()));
            fighters.add(new Fighter(1, false, h, sp[0], sp[1]));
        }
    }

    public void update(float dt, float moveX, float moveY) {
        if (winnerTeam != -1 || player == null) return;

        // Spawn gems from gem mine
        gemSpawnTimer -= dt;
        if (gemSpawnTimer <= 0f && gems.size() < 12) {
            gemSpawnTimer = config.gemSpawnIntervalMs / 1000f;
            List<float[]> mines = map.getSpawns(GameMap.TILE_GEM_MINE);
            float[] m = mines.get(rng.nextInt(mines.size()));
            gems.add(new Gem(m[0] + (rng.nextFloat() - 0.5f) * 80f, m[1] + (rng.nextFloat() - 0.5f) * 80f));
        }

        // Update fighters
        for (Fighter f : fighters) {
            f.update(dt, map);
            if (!f.alive) continue;
            if (f.isPlayer) {
                f.move(moveX, moveY, dt, map);
            } else {
                BotAI.updateBot(f, this, dt);
            }

            // Pick up gems
            Iterator<Gem> gi = gems.iterator();
            while (gi.hasNext()) {
                Gem g = gi.next();
                if (Math.hypot(g.x - f.x, g.y - f.y) < Fighter.RADIUS + 20f) {
                    f.gems++;
                    gi.remove();
                }
            }
        }

        // Update projectiles
        Iterator<Projectile> pi = projectiles.iterator();
        while (pi.hasNext()) {
            Projectile p = pi.next();
            p.x += p.vx * dt;
            p.y += p.vy * dt;

            if (!p.lobbed && map.getTileAtWorld(p.x, p.y) == GameMap.TILE_WALL) {
                p.alive = false;
            }
            if (p.distanceTraveled() >= p.maxRange) {
                p.alive = false;
            }

            if (p.alive) {
                for (Fighter target : fighters) {
                    if (!target.alive || target.team == p.team) continue;
                    if (Math.hypot(target.x - p.x, target.y - p.y) < Fighter.RADIUS + p.radius) {
                        applyDamage(p.owner, target, p.damage);
                        p.alive = false;
                        break;
                    }
                }
            }
            if (!p.alive) pi.remove();
        }

        // Count team gems & check countdown
        blueGems = 0;
        redGems = 0;
        for (Fighter f : fighters) {
            if (f.team == 0) blueGems += f.gems;
            else redGems += f.gems;
        }

        int leadingTeam = -1;
        if (blueGems >= config.winGems && blueGems > redGems) leadingTeam = 0;
        else if (redGems >= config.winGems && redGems > blueGems) leadingTeam = 1;

        if (leadingTeam != -1) {
            if (countdownTeam != leadingTeam) {
                countdownTeam = leadingTeam;
                countdownTimer = 15.0f;
            } else {
                countdownTimer -= dt;
                if (countdownTimer <= 0f) {
                    winnerTeam = leadingTeam;
                }
            }
        } else {
            countdownTeam = -1;
            countdownTimer = -1f;
        }
    }

    private void applyDamage(Fighter attacker, Fighter target, int damage) {
        if (target.shieldTimer > 0f) damage = (int) (damage * 0.4f);
        target.hp -= damage;
        target.hitFlashTimer = 0.12f;
        target.revealTimer = 1.5f;
        attacker.superCharge = Math.min(100f, attacker.superCharge + 22f);

        if (target.hp <= 0) {
            target.alive = false;
            target.respawnTimer = 4.0f;
            for (int i = 0; i < target.gems; i++) {
                float a = (float) (i * Math.PI * 2 / Math.max(1, target.gems));
                gems.add(new Gem(target.x + (float) Math.cos(a) * 35f, target.y + (float) Math.sin(a) * 35f));
            }
            target.gems = 0;
        }
    }

    public void fireAttack(Fighter f, float angle) {
        if (!f.alive || f.ammo < 1f || f.attackCooldown > 0f) return;
        f.ammo -= 1f;
        f.attackCooldown = 0.25f;
        f.revealTimer = 1.5f;
        f.aimAngle = angle;

        String type = f.stats.attackType;
        if ("SHOTGUN".equals(type)) {
            for (int i = -2; i <= 2; i++) {
                float spread = angle + i * 0.13f;
                projectiles.add(new Projectile(f, f.x, f.y, spread, 680f, f.stats.range, f.stats.damage / 3, 10f, false, false));
            }
        } else if ("MELEE".equals(type)) {
            for (int i = -1; i <= 1; i++) {
                float spread = angle + i * 0.22f;
                projectiles.add(new Projectile(f, f.x, f.y, spread, 750f, f.stats.range, f.stats.damage, 18f, false, false));
            }
        } else if ("THROWER".equals(type)) {
            projectiles.add(new Projectile(f, f.x, f.y, angle, 560f, f.stats.range, f.stats.damage, 22f, true, false));
        } else {
            projectiles.add(new Projectile(f, f.x, f.y, angle, 880f, f.stats.range, f.stats.damage, 13f, false, false));
        }
    }

    public void fireSuper(Fighter f, float angle) {
        if (!f.alive || f.superCharge < 100f) return;
        f.superCharge = 0f;
        f.revealTimer = 2.0f;
        f.shieldTimer = 1.5f;

        for (int i = -3; i <= 3; i++) {
            float spread = angle + i * 0.15f;
            boolean lob = "THROWER".equals(f.stats.attackType);
            projectiles.add(new Projectile(f, f.x, f.y, spread, 760f, f.stats.range * 1.25f, (int) (f.stats.damage * 1.35f), 20f, lob, true));
        }
    }

    public float getAutoAimAngle(Fighter f) {
        Fighter nearest = null;
        float best = Float.MAX_VALUE;
        for (Fighter other : fighters) {
            if (other.team != f.team && other.isVisibleTo(f.team, f.x, f.y)) {
                float d = (float) Math.hypot(other.x - f.x, other.y - f.y);
                if (d < best) {
                    best = d;
                    nearest = other;
                }
            }
        }
        return nearest != null ? (float) Math.atan2(nearest.y - f.y, nearest.x - f.x) : f.aimAngle;
    }
}
