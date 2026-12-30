package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Read real SRG NBT values through the production JAR, without launching a client. */
public final class HelmetRows {
    public static void main(String[] args) throws Exception {
        var method = RestingHelmet.class.getDeclaredMethod("material", ListTag.class, int.class);
        method.setAccessible(true);
        ListTag rows = new ListTag();
        String[] items = {"minecraft:iron_helmet", "minecraft:golden_helmet", "minecraft:diamond_helmet",
            "other:iron_helmet", "minecraft:leather_helmet", "minecraft:iron_chestplate", "minecraft:iron_helmet"};
        String[] materials = {"iron", "gold", "diamond", "", "", "", "iron"};
        for (String item : items) {
            CompoundTag row = new CompoundTag();
            row.m_128359_("id", item);
            row.m_128379_("Count", true); // byte 1
            rows.add(row);
        }
        for (int i = -1; i <= rows.size(); i++) {
            String expected = i < 0 || i == rows.size() ? "" : materials[i];
            if (!expected.equals(method.invoke(null, rows, i))) throw new AssertionError(i);
        }
        CompoundTag iron = (CompoundTag) rows.get(0);
        CompoundTag tag = new CompoundTag();
        iron.m_128365_("tag", tag);
        tag.m_128405_("Damage", 10);
        if (!"iron".equals(method.invoke(null, rows, 0))) throw new AssertionError("damage");
        for (String key : new String[]{"Trim", "Enchantments", "CustomModelData", "unknown"}) {
            tag.m_128405_(key, 1);
            if (!"".equals(method.invoke(null, rows, 0))) throw new AssertionError(key);
            tag.m_128473_(key);
        }
        iron.m_128405_("Count", 1);
        if (!"".equals(method.invoke(null, rows, 0))) throw new AssertionError("wrong count type");
        System.out.println("15 helmet row checks passed");
    }
}
