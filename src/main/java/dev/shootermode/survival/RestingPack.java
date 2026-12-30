package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.Interaction;

/** Cosmetic pointer only. Nested contents stay exclusively in the original row. */
final class RestingPack {
    private static final String KEY = "ShooterPlayerPackRowV1";

    static boolean supported(String id) {
        return "shootermode:field_pack".equals(id) || "shootermode:expedition_pack".equals(id);
    }

    static String model(ListTag rows, int index) {
        if (rows == null || index < 0 || index >= rows.size()
                || !(rows.get(index) instanceof CompoundTag row)
                || !row.m_128425_("Count", 1) || row.m_128445_("Count") != 1) return "";
        if (row.m_128423_("tag") != null && (!(row.m_128423_("tag") instanceof CompoundTag tag)
                || tag.m_128441_("CustomModelData") || tag.m_128441_("Enchantments"))) return "";
        String id = row.m_128461_("id");
        return supported(id) ? id : "";
    }

    static int index(ListTag rows, CompoundTag link) {
        if (link.m_128440_() != 2 || !link.m_128425_("Index", 3)) return -1;
        int i = link.m_128451_("Index");
        String id = model(rows, i);
        return !id.isEmpty() && id.equals(link.m_128461_("Item")) ? i : -1;
    }

    static String current(Interaction body) {
        ListTag rows = RecoveryLoot.contents(body);
        return model(rows, index(rows, body.getPersistentData().m_128469_(KEY)));
    }

    static void attach(Interaction body, ListTag rows) {
        if (!RestingRecoveryBody.isBody(body) || body.getPersistentData().m_128441_(RecoveryLoot.NPC)) return;
        int i = rows.size() - 1;
        String id = model(rows, i);
        if (id.isEmpty()) return;
        CompoundTag link = new CompoundTag();
        link.m_128405_("Index", i);
        link.m_128359_("Item", id);
        body.getPersistentData().m_128365_(KEY, link);
        RestingRecoveryBody.refreshAppearance(body);
    }

    static boolean afterTake(CompoundTag data, ListTag before, int taken, boolean partial) {
        if (!data.m_128441_(KEY)) return false;
        CompoundTag link = data.m_128469_(KEY);
        int old = index(before, link);
        if (old < 0 || old == taken) {
            data.m_128473_(KEY);
            return true;
        } else if (!partial && taken < old) {
            link.m_128405_("Index", old - 1);
        }
        return false;
    }
}
