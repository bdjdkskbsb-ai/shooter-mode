package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Read real SRG NBT values through the production JAR, without launching a client. */
public final class HelmetRows {
    public static void main(String[] args) throws Exception {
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
            if (!expected.equals(RestingArmor.HEAD.material(rows, i))) throw new AssertionError(i);
        }
        CompoundTag iron = (CompoundTag) rows.get(0);
        CompoundTag tag = new CompoundTag();
        iron.m_128365_("tag", tag);
        tag.m_128405_("Damage", 10);
        if (!"iron".equals(RestingArmor.HEAD.material(rows, 0))) throw new AssertionError("damage");
        for (String key : new String[]{"Trim", "Enchantments", "CustomModelData", "unknown"}) {
            tag.m_128405_(key, 1);
            if (!"".equals(RestingArmor.HEAD.material(rows, 0))) throw new AssertionError(key);
            tag.m_128473_(key);
        }
        iron.m_128405_("Count", 1);
        if (!"".equals(RestingArmor.HEAD.material(rows, 0))) throw new AssertionError("wrong count type");
        int checks = 15;
        String[] suffix = {"helmet", "chestplate", "leggings", "boots"};
        for (String code : new String[]{"iron", "gold", "diamond"}) {
            for (int i = 0; i < suffix.length; i++) {
                CompoundTag row = new CompoundTag();
                String item = code.equals("gold") ? "golden" : code;
                row.m_128359_("id", "minecraft:" + item + "_" + suffix[i]);
                row.m_128379_("Count", true);
                rows.add(row);
                for (RestingArmor slot : RestingArmor.values()) {
                    String expected = slot.ordinal() == i ? code : "";
                    if (!expected.equals(slot.material(rows, rows.size() - 1))) throw new AssertionError(slot);
                    checks++;
                }
            }
        }
        var key = RestingArmor.class.getDeclaredMethod("linkKey", CompoundTag.class);
        key.setAccessible(true);
        var npc = new CompoundTag();
        npc.m_128379_("ShooterNpcLootV1", true);
        var player = new CompoundTag();
        String[] names = {"Helmet", "Chest", "Legs", "Feet"};
        for (RestingArmor slot : RestingArmor.values()) {
            String tail = names[slot.ordinal()] + "RowV1";
            if (!("ShooterNpc" + tail).equals(key.invoke(slot, npc))) throw new AssertionError(slot);
            if (!("ShooterPlayer" + tail).equals(key.invoke(slot, player))) throw new AssertionError(slot);
            checks += 2;
        }
        System.out.println(checks + " armor row checks passed");
    }
}
