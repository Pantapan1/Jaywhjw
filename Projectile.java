package com.rumblewild.game;

public class Projectile {
    public float x, y;
    public float vx, vy;
    public float startX, startY;
    public float maxRange;
    public float radius;
    public int damage;
    public int team;
    public int color;
    public boolean lobbed;
    public boolean isSuper;
    public boolean alive = true;
    public Fighter owner;

    public Projectile(Fighter owner, float x, float y, float angle, float speed,
                      float maxRange, int damage, float radius, boolean lobbed, boolean isSuper) {
        this.owner = owner;
        this.team = owner.team;
        this.color = isSuper ? 0xFFFACC15 : owner.stats.color;
        this.x = x;
        this.y = y;
        this.startX = x;
        this.startY = y;
        this.vx = (float) Math.cos(angle) * speed;
        this.vy = (float) Math.sin(angle) * speed;
        this.maxRange = maxRange;
        this.damage = damage;
        this.radius = radius;
        this.lobbed = lobbed;
        this.isSuper = isSuper;
    }

    public float distanceTraveled() {
        float dx = x - startX;
        float dy = y - startY;
        return (float) Math.hypot(dx, dy);
    }
}
