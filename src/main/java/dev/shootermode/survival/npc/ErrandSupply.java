package dev.shootermode.survival.npc;

import dev.shootermode.data.Settings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

final class ErrandSupply {
    static ErrandSupply.Reward patrol() {
        return pick("medical_kit", "аптечка", new ErrandSupply.Reward(Items.f_42000_, 16, "16 факелов"));
    }

    static ErrandSupply.Reward camp() {
        return pick("small_battery_pack", "малый аккумулятор", 3);
    }

    static ErrandSupply.Reward leather() {
        return pick("battery", "батарейка", 2);
    }

    private static ErrandSupply.Reward pick(String string, String string1, int i) {
        return pick(string, string1, new ErrandSupply.Reward(Items.f_42406_, i, i + " хлеба"));
    }

    private static ErrandSupply.Reward pick(String string, String string1, ErrandSupply.Reward reward) {
        ResourceLocation resourceLocation = new ResourceLocation("superbwarfare", string);
        Item item = Settings.bannedItems.contains(resourceLocation.toString()) ? null : ForgeRegistries.ITEMS.getValue(resourceLocation);
        return item != null && item != Items.f_41852_ ? new ErrandSupply.Reward(item, 1, "1 " + string1) : reward;
    }

    record Reward(Item item, int count, String text) {
    }
}
