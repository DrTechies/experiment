package com.strawberry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;
import java.util.Map;

/** Inventory mass, movement penalty and tooltips ported from Strawberry 2.6. */
final class ItemWeight {
    private static final ResourceLocation SLOW =
            ResourceLocation.fromNamespaceAndPath("strawberry", "carried_weight");
    private static final Map<String, Double> ANIMALS = Map.ofEntries(
            Map.entry("allay", 0.3), Map.entry("armadillo", 5.0), Map.entry("axolotl", 0.3),
            Map.entry("bat", 0.03), Map.entry("bee", 0.001), Map.entry("blaze", 40.0),
            Map.entry("camel", 600.0), Map.entry("cat", 4.5), Map.entry("chicken", 2.5),
            Map.entry("cow", 700.0), Map.entry("creeper", 60.0), Map.entry("dolphin", 150.0),
            Map.entry("donkey", 250.0), Map.entry("ender_dragon", 6000.0), Map.entry("enderman", 90.0),
            Map.entry("fox", 6.0), Map.entry("frog", 0.1), Map.entry("ghast", 1500.0),
            Map.entry("goat", 65.0), Map.entry("horse", 500.0), Map.entry("iron_golem", 4000.0),
            Map.entry("llama", 150.0), Map.entry("mooshroom", 700.0), Map.entry("panda", 110.0),
            Map.entry("parrot", 0.4), Map.entry("pig", 150.0), Map.entry("rabbit", 2.0),
            Map.entry("ravager", 1200.0), Map.entry("sheep", 90.0), Map.entry("skeleton", 12.0),
            Map.entry("spider", 8.0), Map.entry("turtle", 130.0), Map.entry("villager", 70.0),
            Map.entry("warden", 900.0), Map.entry("wolf", 40.0), Map.entry("zombie", 70.0));

    private ItemWeight() {}

    static double of(ItemStack stack) {
        if (stack.isEmpty()) return 0.0;
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (name.equals("bedrock")) return Double.MAX_VALUE / 4.0;
        if (stack.getItem() instanceof SpawnEggItem) {
            EntityType<?> type = SpawnEggItem.getType(stack);
            if (type == null) return 0.5;
            String animal = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
            double volume = type.getWidth() * type.getWidth() * type.getHeight();
            return 0.5 + ANIMALS.getOrDefault(animal, volume * 250.0);
        }
        if (stack.getItem() instanceof BlockItem) return blockMass(name);
        if (name.equals("egg")) return 0.06;
        if (name.endsWith("_ingot")) return blockMass(name.replace("_ingot", "_block")) / 9.0;
        if (name.endsWith("_nugget")) return 0.1;
        if (name.endsWith("_bucket")) return name.startsWith("lava") ? 3100.0 : 1000.0;
        if (name.endsWith("_chestplate")) return 14.0;
        if (name.endsWith("_leggings") || name.endsWith("_boots") || name.endsWith("_helmet")) return 5.0;
        if (name.endsWith("_pickaxe") || name.endsWith("_axe") || name.endsWith("_shovel")
                || name.endsWith("_sword") || name.endsWith("_hoe")) return 3.0;
        return 0.3;
    }

    private static double blockMass(String name) {
        double mass;
        if (name.contains("netherite")) mass = 12000;
        else if (name.equals("gold_block") || name.equals("raw_gold_block")) mass = 19300;
        else if (name.contains("copper")) mass = 8900;
        else if (name.equals("iron_block")) mass = 7874;
        else if (name.equals("anvil")) mass = 500;
        else if (name.equals("diamond_block")) mass = 3510;
        else if (name.equals("emerald_block")) mass = 2760;
        else if (name.contains("obsidian")) mass = 2400;
        else if (name.contains("wool") || name.contains("carpet")) mass = 100;
        else if (name.contains("leaves") || name.contains("sapling") || name.contains("flower")) mass = 40;
        else if (name.contains("torch") || name.contains("button") || name.contains("rail")) mass = 1;
        else if (name.contains("glass")) mass = 2500;
        else if (name.contains("sand") && !name.contains("sandstone")) mass = 1600;
        else if (name.contains("dirt") || name.contains("grass_block") || name.contains("gravel")
                || name.contains("mud")) mass = 1500;
        else if (name.contains("snow") || name.contains("hay")) mass = 300;
        else if (name.contains("ice")) mass = 917;
        else if (name.contains("planks") || name.contains("log") || name.contains("wood")
                || name.contains("oak") || name.contains("spruce") || name.contains("birch")
                || name.contains("jungle") || name.contains("acacia") || name.contains("cherry")
                || name.contains("bamboo") || name.contains("chest") || name.contains("table")) mass = 700;
        else mass = 2600;
        if (name.endsWith("_slab")) return mass * 0.5;
        if (name.endsWith("_stairs")) return mass * 0.75;
        if (name.endsWith("_wall") || name.endsWith("_fence") || name.endsWith("_door")
                || name.endsWith("_pane")) return mass * 0.25;
        return mass;
    }

    private static double slowdown(double kilograms) {
        return Math.min(0.8, 0.11 * Math.log10(1.0 + kilograms / 100.0));
    }

    static String text(ItemStack stack) {
        if (stack.isEmpty()) return "0 kg";
        if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("bedrock")) return "too heavy to carry";
        double each = of(stack);
        String one = String.format(Locale.ROOT, each < 10.0 ? "%.2f kg" : "%.0f kg", each);
        return stack.getCount() > 1
                ? one + String.format(Locale.ROOT, " (stack %.0f kg)", each * stack.getCount()) : one;
    }

    static void update(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(SLOW);
        if (player.isCreative() || player.isSpectator()) return;

        double total = 0.0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("bedrock")) {
                ItemEntity dropped = new ItemEntity(player.level(), player.getX(), player.getY() + 0.3,
                        player.getZ(), stack.copy());
                dropped.setPickUpDelay(40);
                player.level().addFreshEntity(dropped);
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                continue;
            }
            total += of(stack) * stack.getCount();
        }
        double penalty = slowdown(total);
        if (penalty > 0.001) {
            speed.addTransientModifier(new AttributeModifier(
                    SLOW, -penalty, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!stack.isEmpty()) event.getToolTip().add(Component.literal("Weight: " + text(stack)));
    }
}