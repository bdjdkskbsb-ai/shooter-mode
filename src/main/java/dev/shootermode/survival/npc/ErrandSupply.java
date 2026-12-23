package dev.shootermode.survival.npc;

import dev.shootermode.data.Settings;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

/** Fixed, ordinary in-game supplies; optional add-on items must resolve to their exact registered ID. */
final class ErrandSupply {
    private ErrandSupply() {}

    static Reward patrol() {
        return bundle(choice("medical_kit", "1 аптечка", goods("golden_apple", 1, "1 золотое яблоко")), goods("bread", 2, "2 хлеба"));
    }
    static Reward coal() {
        return bundle(choice("battery", "1 батарейка", goods("apple", 2, "2 яблока")), goods("baked_potato", 2, "2 печёных картофелины"));
    }
    static Reward camp() {
        return bundle(choice("small_battery_pack", "1 малый аккумулятор", goods("bread", 3, "3 хлеба")), goods("cooked_beef", 1, "1 стейк"));
    }
    static Reward leather() {
        return bundle(choice("battery", "1 батарейка", goods("apple", 2, "2 яблока")), goods("cooked_beef", 2, "2 стейка"));
    }
    static Reward night() {
        return bundle(goods("baked_potato", 3, "3 печёных картофелины"), goods("apple", 2, "2 яблока"));
    }
    static Reward wheat() {
        return bundle(goods("bread", 3, "3 хлеба"), goods("carrot", 2, "2 моркови"));
    }
    static Reward inspection() {
        return bundle(choice("battery", "1 батарейка", goods("apple", 2, "2 яблока")), goods("bread", 3, "3 хлеба"));
    }

    private static Part goods(String path, int count, String text) {
        return part(new ResourceLocation("minecraft", path), count, text);
    }

    private static Part choice(String path, String text, Part fallback) {
        Part optional = part(new ResourceLocation("superbwarfare", path), 1, text);
        return optional.stack().m_41619_() ? fallback : optional;
    }

    private static Part part(ResourceLocation id, int count, String text) {
        Item item = Settings.bannedItems.contains(id.toString()) ? null : ForgeRegistries.ITEMS.getValue(id);
        return item == null || item == Items.f_41852_ || !id.equals(ForgeRegistries.ITEMS.getKey(item))
            ? new Part(ItemStack.f_41583_, text) : new Part(new ItemStack(item, count), text);
    }

    private static Reward bundle(Part a, Part b) {
        return Settings.bannedItems.contains("shootermode:banknote") || a.stack().m_41619_() || b.stack().m_41619_()
            ? new Reward(List.of(), "награда временно недоступна")
            : new Reward(List.of(a.stack(), b.stack()), a.text() + ", " + b.text());
    }

    private record Part(ItemStack stack, String text) {}
    record Reward(List<ItemStack> items, String text) {
        boolean available() { return !items.isEmpty(); }
    }
}
