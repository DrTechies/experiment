package potato;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Stops hold-to-mine, charges punches and shows item weights. */
public class PunchClient implements ClientModInitializer {
    private static int held;

    @Override
    public void onInitializeClient() {
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (player.isCreative() || player.isSpectator()) return false; // creative is unchanged
            HitResult hit = client.hitResult;
            if (hit == null || hit.getType() == HitResult.Type.MISS) return false;
            held = Math.max(held, 1);
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(PunchClient::tick);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) ->
                lines.add(Component.literal("Weight: " + Weight.text(stack)).withStyle(ChatFormatting.GRAY)));
    }

    private static void tick(Minecraft client) {
        if (held == 0 || client.player == null) return;
        if (client.options.keyAttack.isDown()) {
            held++;
            if (held > 5) client.player.sendOverlayMessage(Component.literal("Punch " + percent() + "%"));
            return;
        }
        float power = percent() / 100.0f;
        held = 0;
        if (client.hitResult instanceof EntityHitResult entity) {
            ClientPlayNetworking.send(new Punch.Hit(0, entity.getEntity().getId(), power));
        } else if (client.hitResult instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            ClientPlayNetworking.send(new Punch.Hit(block.getBlockPos().asLong(), -1, power));
        }
        client.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
    }

    /** How far the fist is drawn back, 0 to 1. */
    public static float charge() {
        return Math.min(Math.max(held - 1, 0), 20) / 20.0f;
    }

    private static int percent() {
        return 90 + 30 * Math.min(Math.max(held - 1, 0), 20) / 20;
    }
}
