package weatherdisasters.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A hailstone: falls fast and bounces once or twice. */
public class HailParticle extends SingleQuadParticle {
    HailParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, RandomSource random) {
        super(level, x, y, z, sprites.get(random));
        this.xd = vx; this.yd = vy; this.zd = vz;
        this.lifetime = 30;
        this.quadSize = 0.07f + random.nextFloat() * 0.07f;
    }

    @Override
    public void tick() {
        xo = x; yo = y; zo = z;
        if (age++ >= lifetime) { remove(); return; }
        yd -= 0.04;
        move(xd, yd, zd);
        if (onGround) { yd = -yd * 0.3; onGround = false; }
    }

    @Override
    protected Layer getLayer() { return Layer.OPAQUE; }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double vx, double vy, double vz, RandomSource random) {
            return new HailParticle(level, x, y, z, vx, vy, vz, sprites, random);
        }
    }
}
