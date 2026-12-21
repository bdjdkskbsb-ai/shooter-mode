package dev.shootermode.game;

import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import java.util.TreeMap;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;

final class KitCheck {
    private static String report = "";

    static String report() {
        return report;
    }

    static boolean droneOperatorOk() {
        ClassDef classDef = ClassStore.get("fpv");
        if (classDef == null) {
            report = "нет класса fpv";
            return false;
        } else {
            TreeMap<String, Integer> treeMap = new TreeMap<>();

            for (ClassDef.KitEntry kitEntry : classDef.kit) {
                ItemStack itemStack = KitUtil.decode(kitEntry.nbt);
                if (!itemStack.m_41619_()) {
                    treeMap.merge(ForgeRegistries.ITEMS.getKey(itemStack.m_41720_()).toString(), itemStack.m_41613_(), Integer::sum);
                }
            }

            boolean bl = false;

            for (ClassDef.KitEntry kitEntry1 : classDef.kit) {
                ItemStack itemStack1 = KitUtil.decode(kitEntry1.nbt);
                if (itemStack1.m_41720_().toString().contains("battery_pack")) {
                    int i = itemStack1.getCapability(ForgeCapabilities.ENERGY).map(iEnergyStorage -> iEnergyStorage.getEnergyStored()).orElse(0);
                    bl = i > 0;
                    treeMap.put("энергия_батареи", i);
                }
            }

            report = classDef.name + " " + treeMap;
            return !bl
                ? false
                : classDef.name.equals("Оператор дронов")
                    && treeMap.getOrDefault("skyfront:fpv_drone", 0) == 3
                    && treeMap.getOrDefault("superbwarfare:rpg_rocket_standard", 0) == 3
                    && treeMap.getOrDefault("superbwarfare:monitor", 0) >= 4
                    && treeMap.getOrDefault("skyfront:shahed_136", 0) == 1
                    && treeMap.getOrDefault("skyfront:launcher", 0) == 1
                    && treeMap.getOrDefault("skyfront:shahed_terminal", 0) == 1
                    && treeMap.getOrDefault("skyfront:drone", 0) == 1;
        }
    }
}
