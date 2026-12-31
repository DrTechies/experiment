package weatherdisasters.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import weatherdisasters.Disaster;
import weatherdisasters.Shelter;
import weatherdisasters.Storms;
import weatherdisasters.WeatherDisasters;
import weatherdisasters.WeatherState;

public class WeatherClient implements ClientModInitializer {
    private static final Identifier WATER = Identifier.fromNamespaceAndPath("weatherdisasters", "textures/effect/water.png");
    private static final int R = 56;
    public static WeatherState state = WeatherState.CALM;
    /** which columns around the player have room for water at the current level */
    private static final boolean[][] WET = new boolean[R * 2][R * 2];
    private static int originX, originZ;
    private static float shownY = Float.NaN;
    private static int age;
    public static boolean sheltered;

    @Override
    public void onInitializeClient() {
        ParticleProviderRegistry.getInstance().register(WeatherDisasters.FOG, sprites -> new FogParticle.Provider(sprites));
        ParticleProviderRegistry.getInstance().register(WeatherDisasters.HAIL, sprites -> new HailParticle.Provider(sprites));
        ClientPlayNetworking.registerGlobalReceiver(WeatherState.TYPE, (payload, context) -> state = payload);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> state = WeatherState.CALM);
        ClientTickEvents.END_CLIENT_TICK.register(WeatherClient::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(WeatherClient::drawFlood);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.isPaused()) return;
        age++;
        RandomSource random = level.getRandom();
        if (age % 5 == 0) sheltered = Shelter.sealed(level, BlockPos.containing(player.getEyePosition()));
        boolean movable = !player.isSpectator() && !player.getAbilities().flying && !sheltered;

        if (state.flooded()) {
            shownY = Float.isNaN(shownY) ? state.floodY() : shownY + (state.floodY() - shownY) * 0.25f;
            scanWater(level, player);
            if (movable && player.getY() < shownY - 0.5) {   // float, swim, and drag like real water
                Vec3 v = player.getDeltaMovement();
                double up = mc.options.keyJump.isDown() ? 0.13 : mc.options.keyShift.isDown() ? -0.02 : 0.085;
                player.setDeltaMovement(v.x * 0.86 + 0.004, v.y * 0.75 + up * 0.55, v.z * 0.86 + 0.002);
            }
            if (player.getEyeY() < shownY && !sheltered) {
                for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.BUBBLE,
                        player.getX() + random.nextDouble() * 4 - 2, player.getEyeY() + random.nextDouble() * 2 - 1,
                        player.getZ() + random.nextDouble() * 4 - 2, 0, 0.05, 0);
            }
        } else {
            shownY = Float.NaN;
        }

        if (state.on(Disaster.TORNADO) && !sheltered) {
            Vec3 c = new Vec3(state.tx(), state.ty(), state.tz());
            for (int i = 0; i < 34; i++) {   // the funnel: narrow at the ground, wide in the clouds
                double h = random.nextDouble() * random.nextDouble() * 20 + (i % 2) * random.nextDouble() * 24;
                double r = 1.8 + h * 0.3 + random.nextDouble() * 1.5;
                double a = random.nextDouble() * Math.PI * 2;
                level.addAlwaysVisibleParticle(WeatherDisasters.FOG, true,
                        c.x + Math.cos(a) * r, c.y + h, c.z + Math.sin(a) * r, c.x, 0, c.z);
            }
            for (int i = 0; i < 9; i++) {    // dust skirt and storm cloud
                double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 14;
                level.addAlwaysVisibleParticle(WeatherDisasters.FOG, true,
                        c.x + Math.cos(a) * r, c.y + (i < 3 ? random.nextDouble() * 2 : 40 + random.nextDouble() * 5),
                        c.z + Math.sin(a) * r, c.x, 0, c.z);
            }
            Vec3 pull = Storms.pull(c, player.position());
            if (movable && pull != null && !player.getAbilities().instabuild) {
                player.setDeltaMovement(player.getDeltaMovement().add(pull.scale(0.75)));
            }
        }

        if (state.on(Disaster.HAIL)) {
            for (int i = 0; i < 40; i++) {
                double x = player.getX() + random.nextDouble() * 32 - 16, z = player.getZ() + random.nextDouble() * 32 - 16;
                double y = player.getY() + 8 + random.nextDouble() * 8;
                if (level.canSeeSky(BlockPos.containing(x, y, z))) level.addParticle(WeatherDisasters.HAIL, x, y, z, 0.05, -1.1, 0.02);
            }
        }

        if (state.on(Disaster.EARTHQUAKE) && mc.gui.screen() == null) {
            double strength = 5 + 4 * Math.sin(age * 0.07);
            player.turn(Math.sin(age * 2.3) * strength, Math.cos(age * 3.1) * strength * 0.7);
            for (int i = 0; i < 8 && !sheltered; i++) {
                double x = player.getX() + random.nextDouble() * 20 - 10, z = player.getZ() + random.nextDouble() * 20 - 10;
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, player.getY(), z, 0, 0.02, 0);
            }
        }
    }

    private static void scanWater(ClientLevel level, LocalPlayer player) {
        if (age % 4 != 0) return;
        originX = player.getBlockX() - R;
        originZ = player.getBlockZ() - R;
        int y = (int) Math.floor(shownY);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // water comes in from the edges and from anywhere open to the sky, and walls stop it
        ArrayDeque<int[]> open = new ArrayDeque<>();
        for (int i = 0; i < R * 2; i++)
            for (int j = 0; j < R * 2; j++) {
                pos.set(originX + i, y, originZ + j);
                WET[i][j] = !Shelter.blocks(level, pos) && (i == 0 || j == 0 || i == R * 2 - 1 || j == R * 2 - 1 || level.canSeeSky(pos));
                if (WET[i][j]) open.add(new int[] {i, j});
            }
        while (!open.isEmpty()) {
            int[] at = open.poll();
            for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int i = at[0] + step[0], j = at[1] + step[1];
                if (i < 0 || j < 0 || i >= R * 2 || j >= R * 2 || WET[i][j] || Shelter.blocks(level, pos.set(originX + i, y, originZ + j))) continue;
                WET[i][j] = true;
                open.add(new int[] {i, j});
            }
        }
    }

    private static float wave(float x, float z, float t) {
        return (float) (0.17 * Math.sin(x * 0.33 + t * 1.6) + 0.11 * Math.sin(z * 0.51 - t * 1.25 + x * 0.12)
                + 0.06 * Math.sin((x + z) * 0.93 + t * 2.9) + 0.03 * Math.sin((x - z * 1.7) * 1.7 - t * 3.7));
    }

    private static void drawFlood(LevelRenderContext context) {
        if (Float.isNaN(shownY)) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        float level = shownY;
        context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(WATER), (pose, buffer) -> {
            for (int i = 0; i < R * 2; i++)
                for (int j = 0; j < R * 2; j++) {
                    if (!WET[i][j]) continue;
                    int x = originX + i, z = originZ + j;
                    float u = Math.floorMod(x, 12) / 12f, v = Math.floorMod(z, 12) / 12f;
                    corner(pose, buffer, camera, x, z, level, t, u, v);
                    corner(pose, buffer, camera, x, z + 1, level, t, u, v + 1 / 12f);
                    corner(pose, buffer, camera, x + 1, z + 1, level, t, u + 1 / 12f, v + 1 / 12f);
                    corner(pose, buffer, camera, x + 1, z, level, t, u + 1 / 12f, v);
                }
        });
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, int x, int z, float level, float t, float u, float v) {
        float h = wave(x, z, t);
        float sx = wave(x + 0.5f, z, t) - wave(x - 0.5f, z, t), sz = wave(x, z + 0.5f, t) - wave(x, z - 0.5f, t);
        // muddy flood water with pale foam on the crests
        float foam = Math.max(0, Math.min(1, (h - 0.19f) * 6));
        int r = (int) (62 + foam * 175 + sx * 90), g = (int) (98 + foam * 140 + sx * 110), b = (int) (112 + foam * 125 + sz * 110);
        buffer.addVertex(pose, (float) (x - camera.x), (float) (level + h - camera.y), (float) (z - camera.z))
                .setColor(clamp(r), clamp(g), clamp(b), clamp((int) (198 + foam * 50)))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0x00F00060)
                .setNormal(pose, -sx * 2, 1, -sz * 2);
    }

    private static int clamp(int c) { return Math.max(0, Math.min(255, c)); }
}
