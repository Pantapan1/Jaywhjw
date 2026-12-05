package com.rumblewild.game;

public class Projectile {
    public float x, y, vx, vy, startX, startY, maxRange, radius;
    public int damage, team, color;
    public boolean lobbed, isSuper, piercing, boomerang, healAllies;
    public int bouncesLeft;
    public boolean alive = true;
    public Fighter owner;

    public Projectile(Fighter owner, float x, float y, float angle, float speed,
                      float maxRange, int damage, float radius, boolean lobbed, boolean isSuper, int bounces) {
        this.owner = owner;
        this.team = owner.team;
        this.color = isSuper ? 0xFFFACC15 : owner.stats.color;
        this.x = x; this.y = y; this.startX = x; this.startY = y;
        this.vx = (float) Math.cos(angle) * speed;
        this.vy = (float) Math.sin(angle) * speed;
        this.maxRange = maxRange;
        this.damage = damage;
        this.radius = radius;
        this.lobbed = lobbed;
        this.isSuper = isSuper;
        this.bouncesLeft = bounces;
    }

    public float distanceTraveled() {
        return (float) Math.hypot(x - startX, y - startY);
    }
}
