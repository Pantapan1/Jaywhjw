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

    public static class FloatingText {
        public float x, y, life;
        public String text;
        public int color;
        public FloatingText(float x, float y, String text, int color) {
            this.x = x; this.y = y; this.text = text; this.color = color; this.life = 0.85f;
        }
    }

    public final ConfigManager config;
    public final PlayerProfile profile;
    public final OnlineClient online;
    public GameMap map;

    public final List<Fighter> fighters = new ArrayList<>();
    public final List<Projectile> projectiles = new ArrayList<>();
    public final List<Gem> gems = new ArrayList<>();
    public final List<FloatingText> texts = new ArrayList<>();
    public Fighter player;

    public int blueGems = 0, redGems = 0;
    public int blueKills = 0, redKills = 0;
    public float matchTimeLeft = 150f;
    public float countdownTimer = -1f;
    public int countdownTeam = -1;
    public int winnerTeam = -1;
    public int rewardCoins = 0, rewardTrophies = 0;
    private float gemSpawnTimer = 2.0f;
    private float netSyncTimer = 0f;
    private final Random rng = new Random();

    public GameEngine(ConfigManager config, PlayerProfile profile, OnlineClient online) {
        this.config = config;
        this.profile = profile;
        this.online = online;
        this.map = config.map.copy();
    }

    public void startMatch(HeroStats playerHero, boolean isOnlineMatch) {
        this.map = config.map.copy();
        fighters.clear();
        projectiles.clear();
        gems.clear();
        texts.clear();
        winnerTeam = -1;
        countdownTimer = -1f;
        countdownTeam = -1;
        blueKills = 0; redKills = 0;
        matchTimeLeft = config.matchDurationSec;
        gemSpawnTimer = 1.8f;

        List<HeroStats> activeHeroes = new ArrayList<>();
        for (HeroStats h : config.heroes) if (h.enabled) activeHeroes.add(h);
        if (activeHeroes.isEmpty()) activeHeroes.addAll(config.heroes);
        if (activeHeroes.isEmpty()) return;
        if (playerHero == null) playerHero = activeHeroes.get(0);

        List<float[]> blueSpawns = map.getSpawns(GameMap.TILE_BLUE_SPAWN);
        List<float[]> redSpawns = map.getSpawns(GameMap.TILE_RED_SPAWN);

        float[] pSpawn = blueSpawns.get(0);
        player = new Fighter(0, true, profile.playerName, playerHero, pSpawn[0], pSpawn[1], profile.getPowerMultiplier(playerHero.id));
        fighters.add(player);

        // Fill remaining slots (bots or online players)
        String[] botNames = {"Бот-Шустрик", "Бот-Клевер", "Бот-Гриб", "Бот-Хвост", "Бот-Щит"};
        for (int i = 1; i < 3; i++) {
            float[] sp = blueSpawns.get(i % blueSpawns.size());
            HeroStats h = activeHeroes.get(i % activeHeroes.size());
            fighters.add(new Fighter(0, false, botNames[i - 1], h, sp[0], sp[1], 1.0f));
        }
        for (int i = 0; i < 3; i++) {
            float[] sp = redSpawns.get(i % redSpawns.size());
            HeroStats h = activeHeroes.get(rng.nextInt(activeHeroes.size()));
            fighters.add(new Fighter(1, false, botNames[i + 2], h, sp[0], sp[1], 1.0f));
        }
    }

    public void update(float dt, float moveX, float moveY) {
        if (winnerTeam != -1 || player == null) return;

        matchTimeLeft -= dt;
        if (matchTimeLeft <= 0f) {
            finishMatch(blueGems >= redGems ? 0 : 1);
            return;
        }

        // Sync with real online players if connected
        if (online != null && online.connected) {
            netSyncTimer += dt;
            float interval = 1f / Math.max(5, config.tickRateHz);
            if (netSyncTimer >= interval) {
                netSyncTimer = 0f;
                online.sendState(player);
            }
            syncRemotePlayers();
        }

        // Gem spawning
        gemSpawnTimer -= dt;
        if (gemSpawnTimer <= 0f && gems.size() < 12) {
            gemSpawnTimer = config.gemSpawnIntervalMs / 1000f;
            List<float[]> mines = map.getSpawns(GameMap.TILE_GEM_MINE);
            float[] m = mines.get(rng.nextInt(mines.size()));
            gems.add(new Gem(m[0] + (rng.nextFloat() - 0.5f) * 85f, m[1] + (rng.nextFloat() - 0.5f) * 85f));
        }

        // Update fighters
        for (Fighter f : fighters) {
            f.update(dt, map, config);
            if (!f.alive) continue;
            if (f.hp <= 0) { handleKill(null, f); continue; }

            if (f.isPlayer) {
                f.move(moveX, moveY, dt, map, config);
            } else if (f.isRemoteOnline && f.remoteId != null) {
                OnlineClient.RemotePlayer rp = online.remotePlayers.get(f.remoteId);
                if (rp != null) {
                    float rdx = (rp.targetX - f.x) * config.interpolation;
                    float rdy = (rp.targetY - f.y) * config.interpolation;
                    if (Math.hypot(rdx, rdy) > 1.5f) { f.movedThisFrame = true; f.facingLeft = rdx < 0; }
                    f.x += rdx; f.y += rdy;
                    f.aimAngle = rp.angle;
                    f.hp = rp.hp;
                    f.gems = rp.gems;
                }
            } else {
                BotAI.updateBot(f, this, dt);
            }

            Iterator<Gem> gi = gems.iterator();
            while (gi.hasNext()) {
                Gem g = gi.next();
                if (Math.hypot(g.x - f.x, g.y - f.y) < Fighter.RADIUS + 22f) {
                    f.gems++;
                    texts.add(new FloatingText(f.x, f.y - 40f, "+1 💎", 0xFFE879F9));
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

            if (!p.lobbed && map.isSolid(p.x, p.y, 4f, config)) {
                if (p.isSuper) {
                    map.destroyTileAtWorld(p.x, p.y, config);
                }
                if (p.bouncesLeft > 0) {
                    p.bouncesLeft--;
                    p.vx = -p.vx;
                    p.vy = -p.vy;
                } else {
                    p.alive = false;
                }
            }
            if (p.distanceTraveled() >= p.maxRange) {
                if (p.boomerang && p.bouncesLeft == 0) {
                    p.boomerang = false;
                    p.vx = -p.vx; p.vy = -p.vy;
                    p.startX = p.x; p.startY = p.y;
                } else {
                    p.alive = false;
                }
            }

            if (p.alive) {
                for (Fighter target : fighters) {
                    if (!target.alive || target == p.owner) continue;
                    boolean sameTeam = (target.team == p.team);
                    if (sameTeam && p.healAllies) {
                        if (Math.hypot(target.x - p.x, target.y - p.y) < Fighter.RADIUS + p.radius) {
                            int heal = p.damage;
                            target.hp = Math.min(target.maxHp, target.hp + heal);
                            texts.add(new FloatingText(target.x, target.y - 35f, "+" + heal, 0xFF4ADE80));
                            p.alive = false;
                            break;
                        }
                    } else if (!sameTeam || config.physics.friendlyFire) {
                        float hitR = (Fighter.RADIUS * config.physics.hitboxScale) + p.radius;
                        if (Math.hypot(target.x - p.x, target.y - p.y) < hitR) {
                            applyDamage(p.owner, target, p.damage, p.vx, p.vy);
                            if (!p.piercing) { p.alive = false; break; }
                        }
                    }
                }
            }
            if (!p.alive) pi.remove();
        }

        // Floating damage numbers
        Iterator<FloatingText> ti = texts.iterator();
        while (ti.hasNext()) {
            FloatingText t = ti.next();
            t.y -= 55f * dt;
            t.life -= dt;
            if (t.life <= 0f) ti.remove();
        }

        // Win condition check
        blueGems = 0; redGems = 0;
        for (Fighter f : fighters) {
            if (f.team == 0) blueGems += f.gems;
            else redGems += f.gems;
        }

        if ("BOUNTY".equals(config.gameMode)) {
            if (blueKills >= 12) finishMatch(0);
            else if (redKills >= 12) finishMatch(1);
        } else {
            int leading = -1;
            if (blueGems >= config.winGems && blueGems > redGems) leading = 0;
            else if (redGems >= config.winGems && redGems > blueGems) leading = 1;
            if (leading != -1) {
                if (countdownTeam != leading) { countdownTeam = leading; countdownTimer = 12f; }
                else {
                    countdownTimer -= dt;
                    if (countdownTimer <= 0f) finishMatch(leading);
                }
            } else {
                countdownTeam = -1; countdownTimer = -1f;
            }
        }
    }

    private void syncRemotePlayers() {
        for (OnlineClient.RemotePlayer rp : online.remotePlayers.values()) {
            boolean found = false;
            for (Fighter f : fighters) {
                if (rp.id.equals(f.remoteId)) { found = true; break; }
            }
            if (!found) {
                // Replace first bot on matching team with real online player!
                for (Fighter f : fighters) {
                    if (!f.isPlayer && !f.isRemoteOnline && f.team == rp.team) {
                        f.isRemoteOnline = true;
                        f.remoteId = rp.id;
                        f.displayName = rp.name + " 🌐";
                        break;
                    }
                }
            }
        }
    }

    private void finishMatch(int winTeam) {
        winnerTeam = winTeam;
        for (Fighter f : fighters) { if (f.team == winTeam) f.triggerAnim(Fighter.ANIM_VICTORY, 99f); }
        boolean won = (winTeam == 0);
        rewardCoins = Math.round((won ? 65 : 20) * config.coinMultiplier);
        rewardTrophies = Math.round((won ? 8 : -2) * config.trophyMultiplier);
        profile.coins += rewardCoins;
        profile.trophies = Math.max(0, profile.trophies + rewardTrophies);
        if (won) profile.powerPoints += 15;
        profile.save();
    }

    private void applyDamage(Fighter attacker, Fighter target, int damage, float pvx, float pvy) {
        if ("MADNESS_2X".equals(config.eventModifier)) damage = Math.round(damage * 1.5f);
        if (target.shieldTimer > 0f) damage = Math.round(damage * 0.45f);
        target.hp -= damage;
        target.hitFlashTimer = 0.12f;
        target.triggerAnim(Fighter.ANIM_HURT, 0.55f);
        target.revealTimer = 1.6f;
        target.timeSinceCombat = 0f;
        texts.add(new FloatingText(target.x, target.y - 38f, "-" + damage, 0xFFF87171));

        // Knockback
        float vlen = (float) Math.hypot(pvx, pvy);
        if (vlen > 1f && config.physics.knockbackForce > 0f) {
            target.vx += (pvx / vlen) * config.physics.knockbackForce * 3.5f;
            target.vy += (pvy / vlen) * config.physics.knockbackForce * 3.5f;
        }

        if (attacker != null) {
            attacker.superCharge = Math.min(100f, attacker.superCharge + 22f * config.physics.superChargeMultiplier);
        }
        if (target.hp <= 0) handleKill(attacker, target);
    }

    private void handleKill(Fighter attacker, Fighter target) {
        target.alive = false;
        target.respawnTimer = config.physics.respawnTimeSec;
        if (attacker != null) {
            attacker.kills++;
            if (attacker.team == 0) blueKills++;
            else redKills++;
        }
        for (int i = 0; i < target.gems; i++) {
            float a = (float) (i * Math.PI * 2 / Math.max(1, target.gems));
            gems.add(new Gem(target.x + (float) Math.cos(a) * 38f, target.y + (float) Math.sin(a) * 38f));
        }
        target.gems = 0;
    }

    public void fireAttack(Fighter f, float angle) {
        if (!f.alive || f.ammo < 1f || f.attackCooldown > 0f) return;
        f.ammo -= 1f;
        f.attackCooldown = 0.24f;
        f.revealTimer = 1.5f;
        f.timeSinceCombat = 0f;
        f.aimAngle = angle;
        f.facingLeft = (Math.cos(angle) < 0);
        f.triggerAnim(Fighter.ANIM_ATTACK, 0.52f);

        if (f.isPlayer && online != null && online.connected) online.sendFire(angle, false);

        int dmg = Math.round(f.stats.damage * f.powerMult);
        float pSpd = f.stats.projSpeed * config.physics.projectileSpeedMultiplier;
        int bounces = config.physics.wallBounce ? 2 : 0;
        String type = f.stats.attackType;

        if ("SHOTGUN".equals(type)) {
            for (int i = -2; i <= 2; i++) {
                projectiles.add(new Projectile(f, f.x, f.y, angle + i * 0.13f, pSpd, f.stats.range, dmg / 3, f.stats.projSize, false, false, bounces));
            }
        } else if ("MELEE".equals(type)) {
            for (int i = -1; i <= 1; i++) {
                projectiles.add(new Projectile(f, f.x, f.y, angle + i * 0.22f, pSpd, f.stats.range, dmg, f.stats.projSize + 4f, false, false, 0));
            }
        } else if ("THROWER".equals(type)) {
            projectiles.add(new Projectile(f, f.x, f.y, angle, pSpd, f.stats.range, dmg, f.stats.projSize + 4f, true, false, 0));
        } else if ("LASER".equals(type)) {
            Projectile p = new Projectile(f, f.x, f.y, angle, pSpd * 1.4f, f.stats.range * 1.2f, dmg, f.stats.projSize, false, false, bounces);
            p.piercing = true;
            projectiles.add(p);
        } else if ("HEAL_WAVE".equals(type)) {
            Projectile p = new Projectile(f, f.x, f.y, angle, pSpd, f.stats.range, dmg, f.stats.projSize + 6f, false, false, 0);
            p.healAllies = true;
            projectiles.add(p);
        } else if ("BOOMERANG".equals(type)) {
            Projectile p = new Projectile(f, f.x, f.y, angle, pSpd, f.stats.range, dmg, f.stats.projSize + 2f, false, false, 0);
            p.boomerang = true;
            p.piercing = true;
            projectiles.add(p);
        } else {
            projectiles.add(new Projectile(f, f.x, f.y, angle, pSpd, f.stats.range, dmg, f.stats.projSize, false, false, bounces));
        }
    }

    public void fireSuper(Fighter f, float angle) {
        if (!f.alive || f.superCharge < 100f) return;
        f.superCharge = 0f;
        f.revealTimer = 2.0f;
        f.shieldTimer = 1.6f;
        f.facingLeft = (Math.cos(angle) < 0);
        f.triggerAnim(Fighter.ANIM_SUPER, 0.90f);
        if (f.isPlayer && online != null && online.connected) online.sendFire(angle, true);

        int dmg = Math.round(f.stats.damage * f.powerMult * f.stats.ultDamageMult);
        float pSpd = f.stats.projSpeed * config.physics.projectileSpeedMultiplier * 1.1f;
        boolean lob = "THROWER".equals(f.stats.attackType);
        for (int i = -3; i <= 3; i++) {
            projectiles.add(new Projectile(f, f.x, f.y, angle + i * 0.14f, pSpd, f.stats.range * 1.3f, dmg, f.stats.projSize + 5f, lob, true, config.physics.wallBounce ? 2 : 0));
        }
    }

    public float getAutoAimAngle(Fighter f) {
        Fighter nearest = null;
        float best = Float.MAX_VALUE;
        for (Fighter other : fighters) {
            if (other.team != f.team && other.isVisibleTo(f.team, f.x, f.y)) {
                float d = (float) Math.hypot(other.x - f.x, other.y - f.y);
                if (d < best) { best = d; nearest = other; }
            }
        }
        return nearest != null ? (float) Math.atan2(nearest.y - f.y, nearest.x - f.x) : f.aimAngle;
    }
}
