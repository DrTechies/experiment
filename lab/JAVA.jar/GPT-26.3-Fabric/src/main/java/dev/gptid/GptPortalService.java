package dev.gptid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.*;

public final class GptPortalService {
    public static final ResourceKey<Level> GPT_DIMENSION =
        ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("gpt", "gpt"));
    private record ReturnPoint(String dimension, double x, double y, double z, float yaw, float pitch) {}
    private record PortalOpening(List<BlockPos> interior) {}
    private static final Map<UUID, ReturnPoint> RETURN_POINTS = new HashMap<>();
    private static final Map<UUID, ResourceKey<Level>> LAST_DIMENSIONS = new HashMap<>();
    private static Path returnFile;
    private static final Set<ServerLevel> MEADOW_LANDSCAPES = new HashSet<>();
    private GptPortalService() {}

    public static void register(Path root) {
        GptBlocks.register();
        returnFile = root.resolve("portal-return.json");
        loadReturnPoints();
        // Intercept both block-use and air-use so right-clicking the empty portal
        // opening with a water bucket activates it instead of spilling water inside.
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
            tryActivateFromLook(player, world, hand));
        UseItemCallback.EVENT.register(GptPortalService::tryActivateFromLook);
        ServerTickEvents.END_SERVER_TICK.register(GptPortalService::tickPlayers);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.player;
            ResourceKey<Level> last = LAST_DIMENSIONS.getOrDefault(player.getUUID(), player.level().dimension());
            if (last.equals(GPT_DIMENSION) || player.level().dimension().equals(GPT_DIMENSION)) {
                GptDimension.archiveSessionFor(player.getUUID());
            }
            GptDimension.cancelRestartFor(player.getUUID());
            LAST_DIMENSIONS.remove(player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level().dimension().equals(GPT_DIMENSION)) GptDimension.archiveSessionFor(player.getUUID());
            }
            MEADOW_LANDSCAPES.clear();
        });
    }

    private static InteractionResult tryActivateFromLook(Player player, Level world,
                                                               net.minecraft.world.InteractionHand hand) {
        if (!player.getItemInHand(hand).is(Items.WATER_BUCKET) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(8.0));
        BlockHitResult trace = world.clip(new ClipContext(eye, end,
            ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 target = trace.getType() == HitResult.Type.MISS ? end : trace.getLocation();
        PortalOpening opening = findOpening(world, BlockPos.containing(target), eye, target);
        if (opening == null) return InteractionResult.PASS;
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        if (!(world instanceof ServerLevel serverLevel)) return InteractionResult.PASS;

        for (BlockPos pos : opening.interior()) {
            serverLevel.setBlock(pos, GptBlocks.GPT_STONE.defaultBlockState(), 3);
        }
        if (!player.isCreative()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "GPT portal activated. The checkerboard is ready; walk through it."));
        }
        return InteractionResult.SUCCESS;
    }

    /** Places an already-active checkerboard portal a few blocks in front of the player. */
    public static boolean spawnPortal(ServerPlayer player) {
        if (player == null) return false;
        ServerLevel level = (ServerLevel) player.level();
        Direction facing = player.getDirection();
        Direction widthAxis = facing.getCounterClockWise();
        BlockPos origin = player.blockPosition().relative(facing, 4)
            .relative(widthAxis, -2).below();
        placePortalStructure(level, origin, widthAxis);
        return true;
    }

    private static void placePortalStructure(ServerLevel level, BlockPos origin, Direction widthAxis) {
        for (int y = 0; y <= 4; y++) {
            for (int x = 0; x <= 3; x++) {
                BlockPos pos = origin.offset(widthAxis.getStepX() * x, y, widthAxis.getStepZ() * x);
                if (x == 0 || x == 3 || y == 0 || y == 4) {
                    level.setBlock(pos, checkerFrameBlock(x, y).defaultBlockState(), 3);
                } else {
                    level.setBlock(pos, GptBlocks.GPT_STONE.defaultBlockState(), 3);
                }
            }
        }
    }

    private static PortalOpening findOpening(Level level, BlockPos clicked, Vec3 eye, Vec3 hit) {
        // The clicked block is behind the portal, not part of the frame. Search nearby
        // parallel planes so activation works from either side and at ordinary reach.
        for (Direction axis : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            for (int ox = -6; ox <= 6; ox++) for (int oz = -6; oz <= 6; oz++) {
                for (int dy = -5; dy <= 1; dy++) {
                    BlockPos lowerLeft = clicked.offset(ox, dy, oz);
                    if (!matchesCheckerFrame(level, lowerLeft, axis)) continue;
                    double plane = axis == Direction.EAST ? lowerLeft.getZ() + 0.5 : lowerLeft.getX() + 0.5;
                    double from = axis == Direction.EAST ? eye.z : eye.x;
                    double to = axis == Direction.EAST ? hit.z : hit.x;
                    double delta = to - from;
                    if (Math.abs(delta) < 1.0e-7) continue;
                    double t = (plane - from) / delta;
                    if (t < 0.0 || t > 1.0) continue;
                    double along = axis == Direction.EAST
                        ? eye.x + (hit.x - eye.x) * t - lowerLeft.getX()
                        : eye.z + (hit.z - eye.z) * t - lowerLeft.getZ();
                    double height = eye.y + (hit.y - eye.y) * t - lowerLeft.getY();
                    if (along < 1.0 || along >= 3.0 || height < 1.0 || height >= 4.0) continue;
                    List<BlockPos> interior = new ArrayList<>(6);
                    boolean clear = true;
                    for (int y = 1; y <= 3 && clear; y++) for (int x = 1; x <= 2; x++) {
                        BlockPos pos = lowerLeft.offset(axis.getStepX() * x, y, axis.getStepZ() * x);
                        net.minecraft.world.level.block.state.BlockState inside = level.getBlockState(pos);
                        if (!inside.isAir() && !inside.is(Blocks.WATER)) { clear = false; break; }
                        interior.add(pos);
                    }
                    if (clear && interior.size() == 6) return new PortalOpening(List.copyOf(interior));
                }
            }
        }
        return null;
    }

    private static boolean matchesCheckerFrame(Level level, BlockPos lowerLeft, Direction axis) {
        for (int y = 0; y <= 4; y++) for (int x = 0; x <= 3; x++) {
            if (x != 0 && x != 3 && y != 0 && y != 4) continue;
            BlockPos pos = lowerLeft.offset(axis.getStepX() * x, y, axis.getStepZ() * x);
            if (!level.getBlockState(pos).is(checkerFrameBlock(x, y))) return false;
        }
        return true;
    }

    private static net.minecraft.world.level.block.Block checkerFrameBlock(int x, int y) {
        String blockId;
        if (y == 0 || y == 4) blockId = (x % 2 == 0) ? "black_concrete" : "white_concrete";
        else if (x == 0) blockId = (y % 2 == 0) ? "black_concrete" : "white_concrete";
        else blockId = (y % 2 == 1) ? "black_concrete" : "white_concrete";
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", blockId));
    }

    static boolean matchesCheckerFramePattern(boolean[][] blackBlocks) {
        if (blackBlocks == null || blackBlocks.length != 5) return false;
        for (int y = 0; y < 5; y++) {
            if (blackBlocks[y] == null || blackBlocks[y].length != 4) return false;
            for (int x = 0; x < 4; x++) {
                if (x != 0 && x != 3 && y != 0 && y != 4) continue;
                boolean expectedBlack = (y == 0 || y == 4) ? x % 2 == 0
                    : (x == 0 ? y % 2 == 0 : y % 2 == 1);
                if (blackBlocks[y][x] != expectedBlack) return false;
            }
        }
        return true;
    }

    static boolean isValidFrameSize(int width, int height) { return width == 2 && height == 3; }

    private static void tickPlayers(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ResourceKey<Level> current = player.level().dimension();
            ResourceKey<Level> previous = LAST_DIMENSIONS.put(player.getUUID(), current);
            if (GPT_DIMENSION.equals(current) && !GPT_DIMENSION.equals(previous)) {
                setOutlineEffect(server, player, true);
            }
            if (GPT_DIMENSION.equals(previous) && !GPT_DIMENSION.equals(current)) {
                setOutlineEffect(server, player, false);
                GptDimension.archiveSessionFor(player.getUUID());
            }
            if (player.isOnPortalCooldown()) continue;
            BlockPos pos = player.blockPosition();
            boolean portal = isPortalInterior(player.level(), pos)
                || isPortalInterior(player.level(), pos.below())
                || isPortalInterior(player.level(), pos.above());
            if (portal) toggleDimension(server, player);
        }
    }

    private static boolean isPortalInterior(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(GptBlocks.GPT_STONE)
            || level.getBlockState(pos).is(GptBlocks.GPT_PORTAL);
    }

    private static void setOutlineEffect(MinecraftServer server, ServerPlayer player, boolean enabled) {
        String action = enabled ? "add" : "remove";
        String command = "posteffect " + action + " " + player.getName().getString() + " gptid:outline";
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    public static boolean toggleDimension(MinecraftServer server, ServerPlayer player) {
        if (player == null) return false;
        boolean leaving = GPT_DIMENSION.equals(player.level().dimension());
        ServerLevel destination;
        double x, y, z;
        float yaw = player.getYRot(), pitch = player.getXRot();
        ReturnPoint returnPoint = RETURN_POINTS.get(player.getUUID());
        if (leaving) {
            if (returnPoint == null) {
                destination = server.overworld();
                BlockPos spawn = destination.getRespawnData().pos();
                x = spawn.getX() + 0.5; y = spawn.getY() + 1.0; z = spawn.getZ() + 0.5;
            } else {
                ResourceKey<Level> key;
                try { key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(returnPoint.dimension())); }
                catch (RuntimeException invalid) { key = Level.OVERWORLD; }
                destination = server.getLevel(key);
                if (destination == null) {
                    destination = server.overworld();
                    BlockPos spawn = destination.getRespawnData().pos();
                    x = spawn.getX() + 0.5; y = spawn.getY() + 1.0; z = spawn.getZ() + 0.5;
                } else {
                    x = returnPoint.x(); y = returnPoint.y(); z = returnPoint.z();
                    yaw = returnPoint.yaw(); pitch = returnPoint.pitch();
                }
            }
        } else {
            destination = server.getLevel(GPT_DIMENSION);
            if (destination == null) {
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("GPT Dimension is not loaded. Reopen this world after installing the mod."));
                return false;
            }
            prepareArrivalPlatform(destination);
            x = 0.5; y = arrivalPlatformY(destination) + 1.0; z = 0.5;
        }
        if (!leaving) {
            ServerLevel source = (ServerLevel) player.level();
            RETURN_POINTS.put(player.getUUID(), new ReturnPoint(source.dimension().identifier().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        }
        boolean moved = player.teleportTo(destination, x, y, z, Set.of(), yaw, pitch, true);
        if (moved) {
            if (leaving) RETURN_POINTS.remove(player.getUUID());
            saveReturnPoints();
            player.setPortalCooldown();
        } else if (!leaving) {
            RETURN_POINTS.remove(player.getUUID());
            saveReturnPoints();
        }
        return moved;
    }

    /**
     * Use natural Overworld noise for genuine hills and valleys, then coat the
     * spawn region in snow and pale stone so the entire playable landscape is white.
     */
    /**
     * Preserve the natural rolling hills. Add small groves and flower patches rather
     * than repainting every block white; the fixed biome supplies the colorful meadow palette.
     */
    private static void buildMeadowLandscape(ServerLevel level) {
        if (!MEADOW_LANDSCAPES.add(level)) return;
        int radius = 64;
        for (int x = -radius; x <= radius; x += 4) {
            for (int z = -radius; z <= radius; z += 4) {
                if (Math.abs(x) <= 12 && Math.abs(z) <= 12) continue;
                int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (surfaceY <= level.getMinY() + 3 || surfaceY >= level.getMaxY() - 8) continue;
                BlockPos ground = new BlockPos(x, surfaceY - 1, z);
                if (!level.hasChunkAt(ground)) continue;
                var surface = level.getBlockState(ground);
                if (!surface.is(Blocks.GRASS_BLOCK) && !surface.is(Blocks.DIRT)) continue;

                int pattern = Math.floorMod(x * 31 + z * 17, 23);
                if (pattern == 0) {
                    placeMeadowTree(level, ground, Math.floorMod(x - z, 2) == 0);
                } else if (pattern <= 7) {
                    BlockPos flower = ground.above();
                    if (level.getBlockState(flower).isAir()) {
                        net.minecraft.world.level.block.Block bloom = switch (Math.floorMod(x * 7 + z * 13, 5)) {
                            case 0 -> Blocks.POPPY;
                            case 1 -> Blocks.DANDELION;
                            case 2 -> Blocks.ALLIUM;
                            case 3 -> Blocks.CORNFLOWER;
                            default -> Blocks.AZURE_BLUET;
                        };
                        level.setBlock(flower, bloom.defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    private static void placeMeadowTree(ServerLevel level, BlockPos ground, boolean birch) {
        int height = 4 + Math.floorMod(ground.getX() * 3 + ground.getZ(), 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 1; dy <= height + 2; dy++) {
                    if (!level.getBlockState(ground.offset(dx, dy, dz)).isAir()) return;
                }
            }
        }
        var log = (birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).defaultBlockState();
        var leaves = (birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES).defaultBlockState()
            .setValue(LeavesBlock.PERSISTENT, true);
        for (int dy = 1; dy <= height; dy++) level.setBlock(ground.above(dy), log, 3);
        for (int dy = height - 1; dy <= height + 2; dy++) {
            int radius = dy == height + 2 ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > 3) continue;
                    BlockPos leaf = ground.offset(dx, dy, dz);
                    if (level.getBlockState(leaf).isAir()) level.setBlock(leaf, leaves, 3);
                }
            }
        }
    }

    private static int arrivalPlatformY(ServerLevel level) {
        return Math.max(level.getMinY() + 4,
            level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0) - 1);
    }

    private static net.minecraft.world.level.block.state.BlockState vanillaBlock(String path) {
        net.minecraft.world.level.block.Block block = BuiltInRegistries.BLOCK.getValue(
            Identifier.fromNamespaceAndPath("minecraft", path));
        if (block == null) throw new IllegalStateException("Missing vanilla block minecraft:" + path);
        return block.defaultBlockState();
    }

    private static void prepareArrivalPlatform(ServerLevel level) {
        buildMeadowLandscape(level);
        int platformY = arrivalPlatformY(level);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            boolean border = Math.abs(x) == 4 || Math.abs(z) == 4;
            level.setBlock(new BlockPos(x, platformY, z),
                border ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState(), 3);
        }
        placePortalStructure(level, new BlockPos(-1, platformY, 2), Direction.EAST);
        ensureChatGptEntity(level, platformY + 1);
    }

    /** Spawn one Steve-model ChatGPT companion beside the entrance at the generated ground height. */
    private static void ensureChatGptEntity(ServerLevel level, int spawnY) {
        net.minecraft.world.phys.AABB search = new net.minecraft.world.phys.AABB(-8, 60, -8, 8, 80, 8);
        if (!level.getEntitiesOfClass(ChatGptEntity.class, search, entity -> !entity.isRemoved()).isEmpty()) {
            return;
        }
        ChatGptEntity companion = ChatGptEntityTypes.CHATGPT.create(
            level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (companion == null) return;
        companion.setPos(0.5, spawnY, -1.5);
        companion.setYRot(0.0F);
        companion.setYHeadRot(0.0F);
        companion.setYBodyRot(0.0F);
        level.addFreshEntity(companion);
    }

    private static void loadReturnPoints() {
        RETURN_POINTS.clear();
        try {
            if (returnFile == null || !Files.isRegularFile(returnFile)) return;
            JsonObject root = JsonParser.parseString(Files.readString(returnFile, StandardCharsets.UTF_8)).getAsJsonObject();
            for (String id : root.keySet()) {
                JsonObject p = root.getAsJsonObject(id);
                RETURN_POINTS.put(UUID.fromString(id), new ReturnPoint(p.get("dimension").getAsString(),
                    p.get("x").getAsDouble(), p.get("y").getAsDouble(), p.get("z").getAsDouble(),
                    p.get("yaw").getAsFloat(), p.get("pitch").getAsFloat()));
            }
        } catch (Exception error) {
            try { Files.copy(returnFile, returnFile.resolveSibling("portal-return-corrupt-" + Instant.now().toEpochMilli() + ".json.bak"), StandardCopyOption.REPLACE_EXISTING); }
            catch (Exception ignored) {}
            RETURN_POINTS.clear();
        }
    }

    private static void saveReturnPoints() {
        if (returnFile == null) return;
        JsonObject root = new JsonObject();
        RETURN_POINTS.forEach((id,p) -> {
            JsonObject item = new JsonObject();
            item.addProperty("dimension", p.dimension()); item.addProperty("x", p.x());
            item.addProperty("y", p.y()); item.addProperty("z", p.z());
            item.addProperty("yaw", p.yaw()); item.addProperty("pitch", p.pitch());
            root.add(id.toString(), item);
        });
        try {
            Files.createDirectories(returnFile.getParent());
            Path temp = returnFile.resolveSibling(returnFile.getFileName() + ".tmp");
            Files.writeString(temp, root.toString(), StandardCharsets.UTF_8);
            try { Files.move(temp, returnFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException e) { Files.move(temp, returnFile, StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception error) {
            throw new IllegalStateException("Could not save portal return locations.", error);
        }
    }
}
