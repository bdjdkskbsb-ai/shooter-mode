package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;

/** Index into the one canonical list. No lookup by item equality, including on reload. */
final class RestingHelmet {
    private static final String KEY = "ShooterNpcHelmetRowV1";

    private RestingHelmet() {}

    private static String material(ListTag rows, int index) {
        if (rows == null || index < 0 || index >= rows.size()
                || !(rows.get(index) instanceof CompoundTag row)
                || !row.m_128425_("Count", 1) || row.m_128445_("Count") != 1) return "";
        // Do not imitate trims, enchanted items or custom item models.
        if (row.m_128423_("tag") != null) {
            if (!(row.m_128423_("tag") instanceof CompoundTag tag)) return "";
            if (tag.m_128440_() != 0 && (tag.m_128440_() != 1 || !tag.m_128425_("Damage", 3))) return "";
        }
        return switch (row.m_128461_("id")) {
            case "minecraft:iron_helmet" -> "iron";
            case "minecraft:golden_helmet" -> "gold";
            case "minecraft:diamond_helmet" -> "diamond";
            default -> "";
        };
    }

    private static int index(Interaction body, ListTag rows) {
        CompoundTag data = body.getPersistentData();
        if (!data.m_128425_(RecoveryLoot.NPC, 1) || !data.m_128471_(RecoveryLoot.NPC)
                || !(data.m_128423_(KEY) instanceof CompoundTag link)
                || link.m_128440_() != 2 || !link.m_128425_("Index", 3)) return -1;
        int i = link.m_128451_("Index");
        String code = material(rows, i);
        return !code.isEmpty() && code.equals(link.m_128461_("Material")) ? i : -1;
    }

    static String current(Interaction body) {
        ListTag rows = RecoveryLoot.contents(body);
        return material(rows, index(body, rows));
    }

    static void attach(Interaction body, ListTag rows) {
        if (!RestingRecoveryBody.isBody(body)) return;
        int i = rows.size() - 1;
        String code = material(rows, i);
        if (code.isEmpty()) return;
        CompoundTag link = new CompoundTag();
        link.m_128405_("Index", i);
        link.m_128359_("Material", code);
        body.getPersistentData().m_128365_(KEY, link);
        RestingRecoveryBody.refreshAppearance(body);
    }

    // Called only after the existing inventory transaction commits.
    static void afterTake(Entity target, ListTag before, int taken, boolean partial) {
        if (!(target instanceof Interaction body) || body.getPersistentData().m_128423_(KEY) == null) return;
        int old = index(body, before);
        if (old < 0 || old == taken) body.getPersistentData().m_128473_(KEY);
        else if (!partial && taken < old)
            body.getPersistentData().m_128469_(KEY).m_128405_("Index", old - 1);
        RestingRecoveryBody.refreshAppearance(body);
    }
}
