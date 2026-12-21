package dev.shootermode.survival.npc;

import dev.shootermode.survival.pack.FieldGrid;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

final class CampReward {
    private CampReward() {
    }

    private static ErrandSupply.Reward selected() {
        return ErrandSupply.leather();
    }

    static String invitation() {
        return "Осмотри старый лагерь и вернись, если будешь рядом. Награда — " + selected().text() + ".";
    }

    static String reminder() {
        return "Расскажи, что увидел. Награда — " + selected().text() + ".";
    }

    static String thanks() {
        return "Спасибо за сведения о лагере. Твоя награда — " + selected().text() + ".";
    }

    private static ItemStack prize() {
        ErrandSupply.Reward reward = selected();
        return reward.item().m_7968_().m_255036_(reward.count());
    }

    static int free(Inventory inventory) {
        return free(inventory, prize());
    }

    private static int free(Inventory inventory, ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41613_() <= itemStack.m_41741_()) {
            for (int i = 0; i < 36; i++) {
                if (inventory.m_8020_(i).m_41619_() && (i < 9 || FieldGrid.fits(inventory, itemStack, i, false, -1))) {
                    return i;
                }
            }

            return -1;
        } else {
            return -1;
        }
    }

    static boolean pay(CampRecovery campRecovery, int i, UUID uUID, long l, ServerPlayer serverPlayer) {
        if (serverPlayer != null && serverPlayer.m_20148_().equals(uUID)) {
            Inventory inventory = serverPlayer.m_150109_();
            ItemStack itemStack = prize();
            int j = free(inventory, itemStack);
            if (j < 0) {
                return false;
            } else {
                boolean bl = false;

                boolean bl1;
                try {
                    inventory.m_6836_(j, itemStack.m_41777_());
                    ItemStack itemStack1 = inventory.m_8020_(j);
                    if (itemStack1.m_41613_() != itemStack.m_41613_() || !ItemStack.m_150942_(itemStack, itemStack1)) {
                        return false;
                    }

                    bl = campRecovery.complete(i, uUID, l);
                    bl1 = bl;
                } finally {
                    if (!bl) {
                        inventory.m_6836_(j, ItemStack.f_41583_);
                    }

                    inventory.m_6596_();
                }

                return bl1;
            }
        } else {
            return false;
        }
    }
}
