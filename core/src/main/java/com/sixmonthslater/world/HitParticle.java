package com.sixmonthslater.world;

public class HitParticle {
    public float x, y, z;
    public float vx, vy, vz;
    public float life;
    public float maxLife;
    public float size;
    public boolean isBlood;

    public HitParticle(float x, float y, float z, float vx, float vy, float vz, float maxLife, float size, boolean isBlood) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
        this.life = maxLife;
        this.maxLife = maxLife;
        this.size = size;
        this.isBlood = isBlood;
    }

    public boolean update(float dt) {
        life -= dt;
        if (life <= 0f) return false;
        x += vx * dt;
        y += vy * dt;
        z += vz * dt;
        vz -= 9.5f * dt;
        if (z < 0.02f) {
            z = 0.02f;
            vx *= 0.45f;
            vy *= 0.45f;
            vz = 0f;
        }
        return true;
    }
}
