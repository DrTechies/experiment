package petrock.client;

import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.renderer.GeoItemRenderer;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import petrock.Kneel;
import petrock.Lock;
import petrock.PetRock;
import petrock.Rock;

public class RockClient implements ClientModInitializer {
    /** the pupils of every rock in the world, and of the one in your hand */
    static final class Eyes {
        final Googly left = new Googly(), right = new Googly();
        private Vec3 last = Vec3.ZERO;
        private float lastYaw;

        void step(Entity body, Vec3 velocity, float yaw) {
            Vec3 jerk = velocity.subtract(last);
            float turn = net.minecraft.util.Mth.wrapDegrees(yaw - lastYaw);
            last = velocity;
            lastYaw = yaw;
            float up = (float) jerk.y * 2.6f, side = (float) jerk.horizontalDistance() * 1.6f + turn * 0.012f;
            left.step(side, up);
            right.step(side * 0.7f, up * 1.15f);
        }
    }

    static final Map<Rock, Eyes> EYES = new WeakHashMap<>();
    static final Eyes HAND = new Eyes();
    public static int kneel;
    private static boolean locked;

    /** how far the camera sinks: down over half a second, up over half a second */
    public static float kneelDepth(float partial) {
        if (kneel <= 0) return 0;
        float t = Math.max(0, 24 - kneel + partial) / 24f;
        return (float) Math.sin(Math.PI * Math.min(1, t)) * 0.65f;
    }

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(PetRock.ROCK, context -> new RockRenderer<>(context));
        petrock.RockItem.renderProvider = new GeoRenderProvider() {
            private HeldRenderer renderer;
            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (renderer == null) renderer = new HeldRenderer();
                return renderer;
            }
        };
        ClientPlayNetworking.registerGlobalReceiver(Kneel.TYPE, (payload, context) -> kneel = 24);
        ClientTickEvents.END_CLIENT_TICK.register(RockClient::tick);
        StoryClient.init();
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (kneel > 0) {
            kneel--;
            mc.options.keyShift.setDown(kneel > 4);
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Rock rock && rock.birthday() < 0)
                EYES.computeIfAbsent(rock, r -> new Eyes()).step(rock, rock.position().subtract(rock.xo, rock.yo, rock.zo), 0);
        }
        Vec3 v = mc.player.position().subtract(mc.player.xo, mc.player.yo, mc.player.zo);
        if (mc.player.onGround()) v = v.multiply(1, 0, 1);
        HAND.step(mc.player, v, mc.player.getYRot());
        boolean using = mc.player.isUsingItem() && mc.player.getUseItem().is(PetRock.ROCK_ITEM);
        if (!using) locked = false;
        else if (!locked && mc.options.keyAttack.isDown() && mc.player.getTicksUsingItem() >= 20) {
            locked = true;
            ClientPlayNetworking.send(new Lock());
        }
    }
}
