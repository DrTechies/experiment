package weatherdisasters;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server side of every disaster. Runs in the overworld. */
public final class Storms {
    /** ticks left for each running disaster; -1 means until switched off */
    private static final EnumMap<Disaster, Integer> ACTIVE = new EnumMap<>(Disaster.class);
    private static final HashMap<UUID, Integer> UNDER_WATER = new HashMap<>();
    public static boolean natural = true;
    public static float floodY = Float.NaN;
    private static float floodBase, floodPeak;
    public static Vec3 tornado = Vec3.ZERO;
    private static int age;

    public static boolean active(Disaster d) { return ACTIVE.containsKey(d); }

    static void reset() {
        ACTIVE.clear();
        UNDER_WATER.clear();
        floodY = Float.NaN;
        natural = true;
    }

    static void start(CommandSourceStack source, Disaster d) {
        ServerLevel level = source.getServer().overworld();
        Vec3 at = source.getPosition();
        begin(level, d, at, -1);
    }

    private static void begin(ServerLevel level, Disaster d, Vec3 at, int ticks) {
        ACTIVE.put(d, ticks);
        RandomSource random = level.getRandom();
        if (d == Disaster.FLOOD) {
            // start at the lowest nearby ground and rise five blocks above where the player stands
            floodBase = (float) Math.floor(at.y) - 1.0f;
            floodPeak = (float) Math.floor(at.y) + 4.3f;
            if (Float.isNaN(floodY)) floodY = floodBase;
        } else if (d == Disaster.TORNADO) {
            double angle = random.nextDouble() * Math.PI * 2;
            tornado = ground(level, at.x + Math.cos(angle) * 30, at.z + Math.sin(angle) * 30);
        } else if (d == Disaster.LIGHTNING) {
            weather(level, "thunder");
        } else if (d == Disaster.HAIL) {
            weather(level, "rain");
        }
    }

    static void stop(MinecraftServer server, Disaster d) {
        if (ACTIVE.remove(d) == null) return;
        if ((d == Disaster.LIGHTNING || d == Disaster.HAIL) && !active(Disaster.LIGHTNING) && !active(Disaster.HAIL)) {
            weather(server.overworld(), "clear");
        }
    }

    private static void weather(ServerLevel level, String kind) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather " + kind);
    }

    private static Vec3 ground(ServerLevel level, double x, double z) {
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, 0, z));
        return new Vec3(x, top.getY(), z);
    }

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        RandomSource random = level.getRandom();
        age++;

        // once a minute there is a 1 in 20 chance of a random disaster lasting 2 to 4 minutes
        if (natural && ACTIVE.isEmpty() && age % 1200 == 0 && random.nextInt(20) == 0) {
            Disaster d = Disaster.values()[random.nextInt(Disaster.values().length)];
            ServerPlayer p = players.get(random.nextInt(players.size()));
            begin(level, d, p.position(), 2400 + random.nextInt(2400));
            for (ServerPlayer each : players) each.sendSystemMessage(Component.literal("Disaster warning: " + d.id + "!"));
        }
        for (Disaster d : Disaster.values()) {
            Integer left = ACTIVE.get(d);
            if (left == null || left < 0) continue;
            if (left == 0) stop(server, d); else ACTIVE.put(d, left - 1);
        }

        boolean grief = level.getGameRules().get(GameRules.MOB_GRIEFING);
        flood(level);
        if (active(Disaster.TORNADO)) tornado(level, players, random, grief);
        if (active(Disaster.LIGHTNING)) lightning(level, players, random, grief);
        if (active(Disaster.HAIL)) hail(level, players);
        if (active(Disaster.EARTHQUAKE)) earthquake(level, players, random, grief);

        if (age % 2 == 0) {
            int mask = 0;
            for (Disaster d : ACTIVE.keySet()) mask |= d.bit();
            WeatherState state = new WeatherState(mask, floodY, tornado.x, tornado.y, tornado.z);
            for (ServerPlayer p : players) ServerPlayNetworking.send(p, state);
        }
    }

    private static List<Entity> near(ServerLevel level, Vec3 c, double r, double h) {
        return level.getEntities((Entity) null, new AABB(c.x - r, c.y - h, c.z - r, c.x + r, c.y + h, c.z + r), e -> !e.isSpectator());
    }

    private static void flood(ServerLevel level) {
        if (Float.isNaN(floodY)) return;
        if (active(Disaster.FLOOD)) {
            floodY = Math.min(floodPeak, floodY + 0.008f);
        } else {
            floodY -= 0.02f;
            if (floodY <= floodBase) { floodY = Float.NaN; UNDER_WATER.clear(); return; }
        }
        for (ServerPlayer player : level.players()) {
            for (Entity e : near(level, player.position(), 48, 24)) {
                if (e.getY() > floodY || Shelter.sealed(level, BlockPos.containing(e.getEyePosition()))) { UNDER_WATER.remove(e.getUUID()); continue; }
                e.resetFallDistance();
                e.clearFire();
                boolean head = e.getEyeY() < floodY;
                if (!(e instanceof ServerPlayer)) {
                    Vec3 v = e.getDeltaMovement();
                    e.setDeltaMovement(v.x * 0.9 + 0.006, Math.min(0.12, v.y * 0.8 + 0.06), v.z * 0.9 + 0.003);
                }
                if (head && e instanceof LivingEntity living && !(e instanceof ServerPlayer p && p.getAbilities().invulnerable)) {
                    int ticks = UNDER_WATER.merge(e.getUUID(), 1, Integer::sum);
                    if (ticks > 300 && ticks % 20 == 0) living.hurtServer(level, level.damageSources().drown(), 2);
                } else if (!head) {
                    UNDER_WATER.remove(e.getUUID());
                }
            }
        }
    }

    /** Loose, ordinary blocks that a storm is strong enough to tear off. */
    private static boolean loose(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0 || hardness > 2.5f) return false;
        for (Direction side : Direction.values()) {
            if (side != Direction.DOWN && level.getBlockState(pos.relative(side)).isAir()) return true;
        }
        return false;
    }

    private static void tornado(ServerLevel level, List<ServerPlayer> players, RandomSource random, boolean grief) {
        // drift slowly toward the closest player, with some wobble
        ServerPlayer target = players.get(0);
        for (ServerPlayer p : players) if (p.distanceToSqr(tornado) < target.distanceToSqr(tornado)) target = p;
        double dx = target.getX() - tornado.x, dz = target.getZ() - tornado.z;
        double len = Math.max(1, Math.hypot(dx, dz));
        double nx = tornado.x + dx / len * 0.06 + Math.sin(age * 0.031) * 0.08;
        double nz = tornado.z + dz / len * 0.06 + Math.cos(age * 0.023) * 0.08;
        tornado = new Vec3(nx, ground(level, nx, nz).y, nz);

        for (Entity e : near(level, tornado, 16, 40)) {
            // players are pulled by their own client; walls keep the wind off
            if (e instanceof ServerPlayer || Shelter.sealed(level, BlockPos.containing(e.getEyePosition()))) continue;
            Vec3 pull = pull(tornado, e.position());
            if (pull != null) { e.setDeltaMovement(e.getDeltaMovement().scale(0.9).add(pull)); e.resetFallDistance(); }
        }
        if (!grief) return;
        int torn = 0;
        for (int i = 0; i < 60 && torn < 3; i++) {
            BlockPos column = BlockPos.containing(tornado.x + random.nextInt(13) - 6, 0, tornado.z + random.nextInt(13) - 6);
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column).below(1 + (random.nextInt(4) == 0 ? random.nextInt(3) : 0));
            // leave the bare ground alone so the tornado does not dig trenches
            if (!loose(level, pos) || level.getBlockState(pos.below()).isAir() && random.nextBoolean()) continue;
            var block = level.getBlockState(pos).getBlock();
            if (block == net.minecraft.world.level.block.Blocks.GRASS_BLOCK || block == net.minecraft.world.level.block.Blocks.DIRT) continue;
            FallingBlockEntity debris = FallingBlockEntity.fall(level, pos, level.getBlockState(pos));
            Vec3 pull = pull(tornado, debris.position());
            if (pull != null) debris.setDeltaMovement(pull.x * 6, 0.7 + random.nextDouble() * 0.5, pull.z * 6);
            torn++;
        }
    }

    /** Velocity added per tick to something caught in the funnel, or null if it is out of reach. */
    public static Vec3 pull(Vec3 centre, Vec3 at) {
        double dx = centre.x - at.x, dz = centre.z - at.z, d = Math.hypot(dx, dz), h = at.y - centre.y;
        if (d > 16 || h > 36 || h < -6) return null;
        double k = 1 - d / 16, n = Math.max(0.5, d);
        double in = 0.11 * k, spin = 0.16 * k;
        return new Vec3(dx / n * in - dz / n * spin, h < 24 ? 0.13 * k : -0.02, dz / n * in + dx / n * spin);
    }

    private static void lightning(ServerLevel level, List<ServerPlayer> players, RandomSource random, boolean grief) {
        if (random.nextInt(14) != 0) return;
        ServerPlayer p = players.get(random.nextInt(players.size()));
        Vec3 at = ground(level, p.getX() + random.nextInt(81) - 40, p.getZ() + random.nextInt(81) - 40);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
        if (bolt == null) return;
        bolt.setPos(at.x, at.y, at.z);
        bolt.setVisualOnly(!grief);
        level.addFreshEntity(bolt);
    }

    private static void hail(ServerLevel level, List<ServerPlayer> players) {
        if (age % 30 != 0) return;
        for (ServerPlayer player : players) {
            for (Entity e : near(level, player.position(), 32, 24)) {
                if (e instanceof LivingEntity living && level.canSeeSky(BlockPos.containing(e.getEyePosition()))) {
                    living.hurtServer(level, level.damageSources().freeze(), 1);
                }
            }
        }
    }

    private static void earthquake(ServerLevel level, List<ServerPlayer> players, RandomSource random, boolean grief) {
        for (ServerPlayer p : players) {
            if (age % 25 == 0) {
                level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 0.7f, 0.35f);
            }
            for (Entity e : near(level, p.position(), 24, 12)) {
                if (!(e instanceof ServerPlayer) && e.onGround() && random.nextInt(8) == 0) {
                    e.setDeltaMovement(e.getDeltaMovement().add(random.nextDouble() * 0.2 - 0.1, 0.18, random.nextDouble() * 0.2 - 0.1));
                }
            }
            if (!grief) continue;
            // unsupported blocks shake loose
            for (int i = 0; i < 30; i++) {
                BlockPos pos = p.blockPosition().offset(random.nextInt(33) - 16, random.nextInt(14) - 2, random.nextInt(33) - 16);
                if (loose(level, pos) && level.getBlockState(pos.below()).isAir()) {
                    FallingBlockEntity.fall(level, pos, level.getBlockState(pos));
                    break;
                }
            }
        }
    }
}
