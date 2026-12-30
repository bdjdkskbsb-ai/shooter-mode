package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Interaction;

/** Index into the one canonical list. No lookup by item equality, including on reload. */
enum RestingArmor {
    HEAD(EquipmentSlot.HEAD, "ShooterNpcHelmetRowV1", "helmet"),
    CHEST(EquipmentSlot.CHEST, "ShooterNpcChestRowV1", "chestplate"),
    LEGS(EquipmentSlot.LEGS, "ShooterNpcLegsRowV1", "leggings"),
    FEET(EquipmentSlot.FEET, "ShooterNpcFeetRowV1", "boots");

    private final EquipmentSlot slot;
    private final String key;
    private final String playerKey;
    private final String suffix;

    RestingArmor(EquipmentSlot slot, String key, String suffix) {
        this.slot = slot;
        this.key = key;
        this.playerKey = key.replace("ShooterNpc", "ShooterPlayer");
        this.suffix = suffix;
    }

    String material(ListTag rows, int index) {
        if (rows == null || index < 0 || index >= rows.size()
                || !(rows.get(index) instanceof CompoundTag row)
                || !row.m_128425_("Count", 1) || row.m_128445_("Count") != 1) return "";
        // Do not imitate trims, enchanted items or custom item models.
        if (row.m_128423_("tag") != null) {
            if (!(row.m_128423_("tag") instanceof CompoundTag tag)) return "";
            if (tag.m_128440_() != 0 && (tag.m_128440_() != 1 || !tag.m_128425_("Damage", 3))) return "";
        }
        String id = row.m_128461_("id");
        if (!id.endsWith("_" + suffix)) return "";
        return switch (id.substring(0, id.length() - suffix.length() - 1)) {
            case "minecraft:iron" -> "iron";
            case "minecraft:golden" -> "gold";
            case "minecraft:diamond" -> "diamond";
            default -> "";
        };
    }

    private String linkKey(CompoundTag data) {
        return data.m_128423_(RecoveryLoot.NPC) == null ? playerKey : key;
    }

    private int index(Interaction body, ListTag rows) {
        CompoundTag data = body.getPersistentData();
        if ((data.m_128423_(RecoveryLoot.NPC) != null
                && (!data.m_128425_(RecoveryLoot.NPC, 1) || !data.m_128471_(RecoveryLoot.NPC)))
                || !(data.m_128423_(linkKey(data)) instanceof CompoundTag link)
                || link.m_128440_() != 2 || !link.m_128425_("Index", 3)) return -1;
        int i = link.m_128451_("Index");
        String code = material(rows, i);
        return !code.isEmpty() && code.equals(link.m_128461_("Material")) ? i : -1;
    }

    String current(Interaction body) {
        ListTag rows = RecoveryLoot.contents(body);
        return material(rows, index(body, rows));
    }

    static void attach(Interaction body, ListTag rows, EquipmentSlot slot) {
        if (slot == null || !RestingRecoveryBody.isBody(body)) return;
        for (RestingArmor armor : values()) if (armor.slot == slot) armor.bind(body, rows);
    }

    private void bind(Interaction body, ListTag rows) {
        int i = rows.size() - 1;
        String code = material(rows, i);
        if (code.isEmpty()) return;
        CompoundTag link = new CompoundTag();
        link.m_128405_("Index", i);
        link.m_128359_("Material", code);
        body.getPersistentData().m_128365_(linkKey(body.getPersistentData()), link);
        RestingRecoveryBody.refreshAppearance(body);
    }

    // Called only after the existing inventory transaction commits.
    static void afterTake(Entity target, ListTag before, int taken, boolean partial) {
        if (!(target instanceof Interaction body)) return;
        // Resolve all indices against the same pre-commit list before publishing either layer.
        boolean changed = RestingPack.afterTake(body.getPersistentData(), before, taken, partial);
        for (RestingArmor armor : values()) {
            String linkKey = armor.linkKey(body.getPersistentData());
            if (body.getPersistentData().m_128423_(linkKey) == null) continue;
            int old = armor.index(body, before);
            if (old < 0 || old == taken) {
                body.getPersistentData().m_128473_(linkKey);
                changed = true;
            } else if (!partial && taken < old) {
                body.getPersistentData().m_128469_(linkKey).m_128405_("Index", old - 1);
            }
        }
        if (changed) RestingRecoveryBody.refreshAppearance(body);
    }
}
