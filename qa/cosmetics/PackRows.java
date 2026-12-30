package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public final class PackRows {
    private static final String KEY = "ShooterPlayerPackRowV1";
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        for (String id : new String[]{"shootermode:field_pack", "shootermode:expedition_pack"}) {
            ListTag rows = new ListTag();
            CompoundTag row = new CompoundTag();
            row.m_128359_("id", id);
            row.m_128379_("Count", true);
            CompoundTag tag = new CompoundTag();
            tag.m_128365_("ShooterFieldPackItems", new CompoundTag());
            row.m_128365_("tag", tag);
            rows.add(row.m_6426_());
            rows.add(row.m_6426_());
            CompoundTag data = new CompoundTag();
            check(!RestingPack.afterTake(data, rows, 0, false));
            CompoundTag link = new CompoundTag();
            link.m_128405_("Index", 1);
            link.m_128359_("Item", id);
            data.m_128365_(KEY, link);
            check(RestingPack.index(rows, link) == 1);
            check(!RestingPack.afterTake(data, rows, 0, true));
            check(RestingPack.index(rows, link) == 1);
            check(!RestingPack.afterTake(data, rows, 0, false));
            check(RestingPack.index(rows, link) == 0);
            check(RestingPack.afterTake(data, rows, 0, false));
            check(!data.m_128441_(KEY));
            check(row.equals(rows.get(0)) && row.equals(rows.get(1)));
            link.m_128405_("Index", 2);
            check(RestingPack.index(rows, link) == -1);
            link.m_128405_("Index", 1);
            link.m_128359_("Item", "other:pack");
            check(RestingPack.index(rows, link) == -1);
            tag.m_128405_("CustomModelData", 1);
            rows.add(row);
            check(RestingPack.model(rows, 2).isEmpty());
        }
        System.out.println("24 worn pack row checks passed");
    }
}
