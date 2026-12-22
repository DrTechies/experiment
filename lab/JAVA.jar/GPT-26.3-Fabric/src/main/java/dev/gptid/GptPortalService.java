package dev.gptid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
    private GptPortalService() {}

    public static void register(Path root) {
        GptBlocks.register();
        returnFile = root.resolve("portal-return.json");
        loadReturnPoints();
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!player.getItemInHand(hand).is(Items.LAVA_BUCKET)) return InteractionResult.PASS;
            BlockPos clicked = hit.getBlockPos();
            if (!world.getBlockState(clicked).is(Blocks.OBSIDIAN)) return InteractionResult.PASS;
            PortalOpening opening = findOpening(world, clicked);
            if (opening == null) return InteractionResult.PASS;
            if (world.isClientSide()) return InteractionResult.SUCCESS;
            if (!(world instanceof ServerLevel serverLevel)) return InteractionResult.PASS;
            for (BlockPos pos : opening.interior()) serverLevel.setBlock(pos, GptBlocks.GPT_PORTAL.defaultBlockState(), 3);
            if (!player.isCreative()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            ((ServerPlayer) player).sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "GPT portal activated. Walk into the checkerboard to travel."));
            return InteractionResult.SUCCESS;
        });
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
        });
    }

    private static PortalOpening findOpening(Level level, BlockPos clicked) {
        for (Direction axis : new Direction[]{Direction.EAST, Direction.SOUTH}) {
            for (int dx = -2; dx <= 1; dx++) for (int dy = -3; dy <= 1; dy++) {
                BlockPos lowerLeft = clicked.offset(axis.getStepX() * dx, dy, axis.getStepZ() * dx);
                List<BlockPos> interior = new ArrayList<>(6);
                Set<BlockPos> frame = new HashSet<>();
                boolean valid = true;
                for (int y = -1; y <= 3 && valid; y++) for (int x = -1; x <= 2; x++) {
                    BlockPos pos = lowerLeft.offset(axis.getStepX() * x, y, axis.getStepZ() * x);
                    boolean border = x == -1 || x == 2 || y == -1 || y == 3;
                    if (border) {
                        frame.add(pos);
                        if (!level.getBlockState(pos).is(Blocks.OBSIDIAN)) { valid = false; break; }
                    } else {
                        if (!level.getBlockState(pos).isAir()) { valid = false; break; }
                        interior.add(pos);
                    }
                }
                if (valid && interior.size() == 6 && frame.contains(clicked)) return new PortalOpening(List.copyOf(interior));
            }
        }
        return null;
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
            boolean portal = player.level().getBlockState(pos).is(GptBlocks.GPT_PORTAL)
                || player.level().getBlockState(pos.below()).is(GptBlocks.GPT_PORTAL)
                || player.level().getBlockState(pos.above()).is(GptBlocks.GPT_PORTAL);
            if (portal) toggleDimension(server, player);
        }
    }

    private static void setOutlineEffect(MinecraftServer server, ServerPlayer player, boolean enabled) {
        String action = enabled ? "add" : "remove";
        String command = "posteffect " + action + " " + player.getGameProfile().getName() + " gptid:outline";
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
            x = 0.5; y = 64.0; z = 0.5;
            prepareArrivalPlatform(destination);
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

    private static net.minecraft.world.level.block.state.BlockState vanillaBlock(String path) {
        net.minecraft.world.level.block.Block block = BuiltInRegistries.BLOCK.getValue(
            Identifier.fromNamespaceAndPath("minecraft", path));
        if (block == null) throw new IllegalStateException("Missing vanilla block minecraft:" + path);
        return block.defaultBlockState();
    }

    private static void prepareArrivalPlatform(ServerLevel level) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setBlock(new BlockPos(x, 63, z),
                (Math.abs(x) == 4 || Math.abs(z) == 4)
                    ? vanillaBlock("black_concrete") : vanillaBlock("white_concrete"), 3);
        }
        for (int y = 63; y <= 67; y++) for (int x = -1; x <= 2; x++) {
            if (x == -1 || x == 2 || y == 63 || y == 67) {
                level.setBlock(new BlockPos(x, y, 2), Blocks.OBSIDIAN.defaultBlockState(), 3);
            } else {
                level.setBlock(new BlockPos(x, y, 2), GptBlocks.GPT_PORTAL.defaultBlockState(), 3);
            }
        }
        ensureChatGptEntity(level);
    }

    /** Spawn one Steve-model ChatGPT companion at the entrance to the arrival island. */
    private static void ensureChatGptEntity(ServerLevel level) {
        net.minecraft.world.phys.AABB search = new net.minecraft.world.phys.AABB(-8, 60, -8, 8, 80, 8);
        if (!level.getEntitiesOfClass(ChatGptEntity.class, search, entity -> !entity.isRemoved()).isEmpty()) {
            return;
        }
        ChatGptEntity companion = ChatGptEntityTypes.CHATGPT.create(
            level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (companion == null) return;
        companion.setPos(0.5, 64.0, -1.5);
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
