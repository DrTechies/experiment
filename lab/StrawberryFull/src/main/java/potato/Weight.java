package potato;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

import java.util.Locale;
import java.util.Map;

/** Every item weighs something. In survival a heavy load slows you; bedrock cannot be carried at all. */
public class Weight implements ModInitializer {
    public static final String BEDROCK = "77,371,252,455,336,267,181,195,263";
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath("strawberry_mod", "carried_weight");
    private static final double BALL = 0.5; // the ball the animal comes in

    private static final Map<String, Double> ANIMALS = Map.ofEntries(
            Map.entry("allay", 0.3), Map.entry("armadillo", 5.0), Map.entry("axolotl", 0.3), Map.entry("bat", 0.03),
            Map.entry("bee", 0.001), Map.entry("blaze", 40.0), Map.entry("camel", 600.0), Map.entry("cat", 4.5),
            Map.entry("cave_spider", 2.0), Map.entry("chicken", 2.5), Map.entry("cod", 3.0), Map.entry("cow", 700.0),
            Map.entry("creeper", 60.0), Map.entry("dolphin", 150.0), Map.entry("donkey", 250.0), Map.entry("drowned", 75.0),
            Map.entry("elder_guardian", 900.0), Map.entry("ender_dragon", 6000.0), Map.entry("enderman", 90.0),
            Map.entry("fox", 6.0), Map.entry("frog", 0.1), Map.entry("ghast", 1500.0), Map.entry("goat", 65.0),
            Map.entry("hoglin", 450.0), Map.entry("horse", 500.0), Map.entry("iron_golem", 4000.0), Map.entry("llama", 150.0),
            Map.entry("mooshroom", 700.0), Map.entry("mule", 370.0), Map.entry("ocelot", 12.0), Map.entry("panda", 110.0),
            Map.entry("parrot", 0.4), Map.entry("phantom", 15.0), Map.entry("pig", 150.0), Map.entry("polar_bear", 450.0),
            Map.entry("pufferfish", 1.0), Map.entry("rabbit", 2.0), Map.entry("ravager", 1200.0), Map.entry("salmon", 5.0),
            Map.entry("sheep", 90.0), Map.entry("silverfish", 0.05), Map.entry("skeleton", 12.0), Map.entry("sniffer", 900.0),
            Map.entry("spider", 8.0), Map.entry("squid", 10.0), Map.entry("strider", 200.0), Map.entry("tadpole", 0.01),
            Map.entry("turtle", 130.0), Map.entry("villager", 70.0), Map.entry("warden", 900.0), Map.entry("witch", 65.0),
            Map.entry("wither", 2000.0), Map.entry("wolf", 40.0), Map.entry("zombie", 70.0), Map.entry("zombie_horse", 450.0));

    /** Kilograms for one of this item. Blocks are roughly their real density for one cubic metre. */
    public static double of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (name.equals("bedrock")) return 7.7371252455336267181195263e25;
        if (stack.getItem() instanceof SpawnEggItem) {
            EntityType<?> type = SpawnEggItem.getType(stack);
            if (type == null) return BALL;
            String animal = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
            double width = type.getWidth();
            return BALL + ANIMALS.getOrDefault(animal, width * width * type.getHeight() * 250);
        }
        if (stack.getItem() instanceof BlockItem) return block(name);
        if (name.equals("egg")) return 0.06;
        if (name.endsWith("_ingot")) return block(name.replace("_ingot", "_block")) / 9;
        if (name.endsWith("_nugget")) return 0.1;
        if (name.endsWith("_bucket")) return name.startsWith("lava") ? 3100 : 1000;
        if (name.endsWith("_chestplate")) return 14;
        if (name.endsWith("_leggings") || name.endsWith("_boots") || name.endsWith("_helmet")) return 5;
        if (name.endsWith("_pickaxe") || name.endsWith("_axe") || name.endsWith("_shovel")
                || name.endsWith("_sword") || name.endsWith("_hoe")) return 3;
        return 0.3;
    }

    private static double block(String n) {
        double kg;
        if (n.contains("netherite")) kg = 12000;
        else if (n.equals("gold_block") || n.equals("raw_gold_block")) kg = 19300;
        else if (n.contains("copper")) kg = 8900;
        else if (n.equals("iron_block")) kg = 7874;
        else if (n.equals("anvil")) kg = 500;
        else if (n.equals("diamond_block")) kg = 3510;
        else if (n.equals("emerald_block")) kg = 2760;
        else if (n.contains("obsidian")) kg = 2400;
        else if (n.contains("wool") || n.contains("carpet")) kg = 100;
        else if (n.contains("leaves") || n.contains("sapling") || n.contains("flower")) kg = 40;
        else if (n.contains("torch") || n.contains("button") || n.contains("rail")) kg = 1;
        else if (n.contains("glass")) kg = 2500;
        else if (n.contains("sand") && !n.contains("sandstone")) kg = 1600;
        else if (n.contains("dirt") || n.contains("grass_block") || n.contains("gravel") || n.contains("mud")) kg = 1500;
        else if (n.contains("snow") || n.contains("hay")) kg = 300;
        else if (n.contains("ice")) kg = 917;
        else if (n.contains("planks") || n.contains("log") || n.contains("wood") || n.contains("oak") || n.contains("spruce")
                || n.contains("birch") || n.contains("jungle") || n.contains("acacia") || n.contains("cherry")
                || n.contains("bamboo") || n.contains("chest") || n.contains("table")) kg = 700;
        else kg = 2600; // rock
        if (n.endsWith("_slab")) return kg * 0.5;
        if (n.endsWith("_stairs")) return kg * 0.75;
        if (n.endsWith("_wall") || n.endsWith("_fence") || n.endsWith("_door") || n.endsWith("_pane")) return kg * 0.25;
        return kg;
    }

    /** How much slower a load makes you, 0 to 0.8. It grows gently, or one block would pin you down. */
    public static double slowdown(double kg) {
        return Math.min(0.8, 0.11 * Math.log10(1 + kg / 100));
    }

    public static String text(ItemStack stack) {
        if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("bedrock")) return BEDROCK + " kg";
        double one = of(stack);
        String each = String.format(Locale.US, one < 10 ? "%,.2f kg" : "%,.0f kg", one);
        return stack.getCount() > 1
                ? each + String.format(Locale.US, " (stack %,.0f kg)", one * stack.getCount()) : each;
    }

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 10 != 0) return;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) update(p);
        });
    }

    private static void update(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW);
        if (p.isCreative() || p.isSpectator()) return; // no limits in creative
        double total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("bedrock")) {
                var dropped = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX(), p.getY() + 0.3, p.getZ(), stack.copy());
                dropped.setPickUpDelay(40);
                p.level().addFreshEntity(dropped);
                p.getInventory().setItem(i, ItemStack.EMPTY);
                continue;
            }
            total += of(stack) * stack.getCount();
        }
        double slow = slowdown(total);
        if (slow > 0.001)
            speed.addTransientModifier(new AttributeModifier(SLOW, -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
