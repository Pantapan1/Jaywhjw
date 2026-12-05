package com.rumblewild.game;

import java.util.List;

public class BotAI {
    public static void updateBot(Fighter bot, GameEngine engine, float dt) {
        if (!bot.alive) return;

        Fighter nearestEnemy = null;
        float minEnemyDist = Float.MAX_VALUE;
        for (Fighter f : engine.fighters) {
            if (f.team != bot.team && f.isVisibleTo(bot.team, bot.x, bot.y)) {
                float d = (float) Math.hypot(f.x - bot.x, f.y - bot.y);
                if (d < minEnemyDist) {
                    minEnemyDist = d;
                    nearestEnemy = f;
                }
            }
        }

        // Choose movement target: retreat if low HP or holding 4+ gems, else grab gem, else center
        float targetX = engine.map.getWorldWidth() * 0.5f;
        float targetY = engine.map.getWorldHeight() * 0.5f;

        if (bot.hp < bot.stats.maxHp * 0.3f || bot.gems >= 4) {
            targetX = bot.spawnX;
            targetY = bot.spawnY;
        } else {
            GameEngine.Gem nearestGem = null;
            float minGemDist = Float.MAX_VALUE;
            for (GameEngine.Gem g : engine.gems) {
                float d = (float) Math.hypot(g.x - bot.x, g.y - bot.y);
                if (d < minGemDist) {
                    minGemDist = d;
                    nearestGem = g;
                }
            }
            if (nearestGem != null) {
                targetX = nearestGem.x;
                targetY = nearestGem.y;
            } else if (nearestEnemy != null && minEnemyDist > bot.stats.range * 0.75f) {
                targetX = nearestEnemy.x;
                targetY = nearestEnemy.y;
            }
        }

        float dx = targetX - bot.x;
        float dy = targetY - bot.y;
        float dist = (float) Math.hypot(dx, dy);
        if (dist > 30f) {
            bot.move(dx / dist, dy / dist, dt, engine.map);
        }

        if (nearestEnemy != null && minEnemyDist <= bot.stats.range * 1.05f) {
            float angle = (float) Math.atan2(nearestEnemy.y - bot.y, nearestEnemy.x - bot.x);
            bot.aimAngle = angle;
            if (bot.superCharge >= 100f) {
                engine.fireSuper(bot, angle);
            } else if (bot.ammo >= 1f && bot.attackCooldown <= 0f) {
                engine.fireAttack(bot, angle);
            }
        }
    }
}
