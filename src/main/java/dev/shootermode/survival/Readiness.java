package dev.shootermode.survival;

import com.atsuishio.superbwarfare.data.gun.AmmoConsumer;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.item.gun.GunItem;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class Readiness {
    private Readiness() {
    }

    static boolean match(ItemStack itemStack, ItemStack itemStack1) {
        if (!itemStack.m_41619_() && !itemStack1.m_41619_()) {
            try {
                return Readiness.Sbw.match(itemStack, itemStack1);
            } catch (LinkageError | RuntimeException runtimeException) {
                return false;
            }
        } else {
            return false;
        }
    }

    static void describe(ServerPlayer serverPlayer, JsonObject jsonObject, StartupWarehouse.Plan plan) {
        ArrayList<ItemStack> arrayList = new ArrayList<>();
        ArrayList arrayList1 = new ArrayList();

        for (int i = 0; i < 36; i++) {
            arrayList.add(serverPlayer.m_150109_().m_8020_(i));
        }

        if (plan != null) {
            for (StartupWarehouse.Slot slot : plan.slots()) {
                if (slot.index() < 36) {
                    arrayList.set(slot.index(), slot.stack());
                    arrayList1.add(slot.stack());
                }
            }
        }

        boolean bl = false;
        int l = 0;
        int j = 0;

        for (ItemStack itemStack : arrayList) {
            if (!itemStack.m_41619_()) {
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                if (resourceLocation != null
                    && Set.of("superbwarfare:medical_kit", "caps_awim_tactical_gear_rework:bandage").contains(resourceLocation.toString())) {
                    bl = true;
                }

                try {
                    int k = Readiness.Sbw.availability(serverPlayer, itemStack, arrayList1);
                    if (k != 0) {
                        j++;
                    }

                    if (k < 0) {
                        l++;
                    }
                } catch (LinkageError | RuntimeException runtimeException) {
                }
            }
        }

        jsonObject.addProperty("medical", bl);
        jsonObject.remove("ammoWarning");
        if (j > 0) {
            jsonObject.addProperty("ammoWarning", l);
        }
    }

    private static final class Sbw {
        static boolean gun(ItemStack itemStack) {
            return !itemStack.m_41619_() && itemStack.m_41720_() instanceof GunItem;
        }

        static GunData data(ItemStack itemStack) {
            return GunData.from(itemStack.m_41777_());
        }

        static boolean match(ItemStack itemStack, ItemStack itemStack1) {
            if (!gun(itemStack)) {
                return false;
            } else {
                AmmoConsumer ammoConsumer = data(itemStack).selectedAmmoConsumer();
                if (ammoConsumer == null) {
                    return false;
                } else {
                    if (!ammoConsumer.initialized()) {
                        ammoConsumer.init();
                    }

                    return ammoConsumer.initialized() && ammoConsumer.isAmmoItem(itemStack1);
                }
            }
        }

        static int availability(ServerPlayer serverPlayer, ItemStack itemStack, List<ItemStack> list) {
            if (!gun(itemStack)) {
                return 0;
            } else {
                GunData gunData = data(itemStack);
                if (gunData.meleeOnly()) {
                    return 0;
                } else if (!gunData.hasEnoughAmmoToShoot(serverPlayer) && !gunData.hasBackupAmmo(serverPlayer)) {
                    for (ItemStack itemStack1 : list) {
                        if (!itemStack1.m_41619_() && match(itemStack, itemStack1)) {
                            return 1;
                        }
                    }

                    return -1;
                } else {
                    return 1;
                }
            }
        }
    }
}
