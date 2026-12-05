package com.rumblewild.game;

import org.json.JSONObject;

public class PhysicsConfig {
    public float speedMultiplier = 1.0f;
    public float projectileSpeedMultiplier = 1.0f;
    public float knockbackForce = 45.0f;
    public boolean wallBounce = false;
    public boolean friendlyFire = false;
    public float autoHealDelaySec = 3.5f;
    public float autoHealPercentPerSec = 12.0f;
    public float respawnTimeSec = 4.0f;
    public float superChargeMultiplier = 1.0f;
    public float hitboxScale = 1.0f;
    public float cameraZoom = 1.0f;
    public float friction = 0.88f;

    public static PhysicsConfig fromJson(JSONObject o) {
        PhysicsConfig p = new PhysicsConfig();
        if (o == null) return p;
        p.speedMultiplier = (float) o.optDouble("speedMultiplier", 1.0);
        p.projectileSpeedMultiplier = (float) o.optDouble("projectileSpeedMultiplier", 1.0);
        p.knockbackForce = (float) o.optDouble("knockbackForce", 45.0);
        p.wallBounce = o.optBoolean("wallBounce", false);
        p.friendlyFire = o.optBoolean("friendlyFire", false);
        p.autoHealDelaySec = (float) o.optDouble("autoHealDelaySec", 3.5);
        p.autoHealPercentPerSec = (float) o.optDouble("autoHealPercentPerSec", 12.0);
        p.respawnTimeSec = (float) o.optDouble("respawnTimeSec", 4.0);
        p.superChargeMultiplier = (float) o.optDouble("superChargeMultiplier", 1.0);
        p.hitboxScale = (float) o.optDouble("hitboxScale", 1.0);
        p.cameraZoom = (float) o.optDouble("cameraZoom", 1.0);
        p.friction = (float) o.optDouble("friction", 0.88);
        return p;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("speedMultiplier", speedMultiplier);
            o.put("projectileSpeedMultiplier", projectileSpeedMultiplier);
            o.put("knockbackForce", knockbackForce);
            o.put("wallBounce", wallBounce);
            o.put("friendlyFire", friendlyFire);
            o.put("autoHealDelaySec", autoHealDelaySec);
            o.put("autoHealPercentPerSec", autoHealPercentPerSec);
            o.put("respawnTimeSec", respawnTimeSec);
            o.put("superChargeMultiplier", superChargeMultiplier);
            o.put("hitboxScale", hitboxScale);
            o.put("cameraZoom", cameraZoom);
            o.put("friction", friction);
        } catch (Exception ignored) {}
        return o;
    }
}
