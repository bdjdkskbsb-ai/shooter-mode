package dev.shootermode.survival.npc;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Physical death inventory only: no generated loot, no cached kit copies, no item-use changes. */
public final class NpcDeathLoot {
    public static final String SOURCE = "ShooterNpcDropSourceV1";
    private static final String STACK = "ShooterNpcDropStackV1";

    private NpcDeathLoot() {}

    static void equipment(SurvivorNpc npc) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack item = npc.m_6844_(slot);
            if (item.m_41619_() || EnchantmentHelper.m_44924_(item)) continue; // existing vanishing rule
            if (emit(npc, item, slot)) npc.m_8061_(slot, ItemStack.f_41583_);
        }
    }

    /** Vanilla spawnAtLocation enters Forge's current captured drop collection. */
    // Transient provenance of the physical drop, never an ItemStack tag or a second loot row.
    private static final java.util.Map<ItemEntity, EquipmentSlot> worn = new java.util.WeakHashMap<>();

    public static EquipmentSlot takeSlot(ItemEntity drop) { return worn.remove(drop); }

    static boolean emit(SurvivorNpc npc, ItemStack original) {
        return emit(npc, original, null);
    }

    private static boolean emit(SurvivorNpc npc, ItemStack original, EquipmentSlot slot) {
        if (original.m_41619_()) return false;
        // Preserve the original physical drop if an add-on stack cannot make
        // an exact serialization. It remains outside the public bag, rather
        // than being silently lost or replaced with a stripped approximation.
        CompoundTag exact = null;
        ItemStack transfer = original;
        try {
            CompoundTag encoded = original.m_41739_(new CompoundTag());
            ItemStack copy = original.m_41777_();
            if (encoded.equals(copy.m_41739_(new CompoundTag()))) {
                exact = encoded;
                transfer = copy;
            }
        } catch (RuntimeException unreadable) {
            // Fall back to the original stack, with ordinary drop delivery.
        }
        ItemEntity drop = npc.m_19983_(transfer);
        if (drop == null) return false;
        if (exact != null) {
            if (slot != null && slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND)
                worn.put(drop, slot);
            drop.getPersistentData().m_128362_(SOURCE, npc.m_20148_());
            drop.getPersistentData().m_128365_(STACK, exact);
        }
        return true;
    }

    /** A later event or merge may replace a drop. Never move a changed entity's
     * unrelated content into this bag; let the existing physical drop stand. */
    public static boolean matches(ItemEntity drop, UUID source) {
        CompoundTag data = drop.getPersistentData();
        try {
            return data.m_128403_(SOURCE) && source.equals(data.m_128342_(SOURCE)) && data.m_128425_(STACK,10)
                && !drop.m_32055_().m_41619_()
                && data.m_128469_(STACK).equals(drop.m_32055_().m_41739_(new CompoundTag()));
        } catch (RuntimeException unreadable) {
            return false;
        }
    }
}
