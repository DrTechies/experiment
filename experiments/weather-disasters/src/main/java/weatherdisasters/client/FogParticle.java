package weatherdisasters.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A big soft puff that circles the middle of the tornado. */
public class FogParticle extends SingleQuadParticle {
    private final double cx, cz;
    private double angle, radius;

    FogParticle(ClientLevel level, double x, double y, double z, double cx, double cz, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.cx = cx;
        this.cz = cz;
        this.angle = Math.atan2(z - cz, x - cx);
        this.radius = Math.hypot(x - cx, z - cz);
        this.hasPhysics = false;
        this.lifetime = 16 + random.nextInt(10);
        this.quadSize = (float) (1.1 + Math.min(3.0, radius * 0.28) + random.nextFloat() * 0.6);
        float shade = 0.34f + random.nextFloat() * 0.3f;
        setColor(shade, shade, shade * 1.04f);
        setAlpha(0f);
    }

    @Override
    public void tick() {
        xo = x; yo = y; zo = z;
        if (age++ >= lifetime) { remove(); return; }
        angle += 0.5 / Math.sqrt(Math.max(1.0, radius));
        x = cx + Math.cos(angle) * radius;
        z = cz + Math.sin(angle) * radius;
        y += 0.09;
        setAlpha((float) Math.sin(Math.PI * age / lifetime) * 0.75f);
    }

    @Override
    protected Layer getLayer() { return Layer.TRANSLUCENT; }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double cx, double unused, double cz, RandomSource random) {
            return new FogParticle(level, x, y, z, cx, cz, sprites, random);
        }
    }
}
