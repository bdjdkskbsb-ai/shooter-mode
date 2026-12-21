package dev.shootermode.survival;

import dev.shootermode.data.Settings;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.registries.ForgeRegistries;

final class ResidentialLootGear {
    private static final String SBW = "superbwarfare";

    private ResidentialLootGear() {
    }

    static ItemStack automaticAmmo(int i) {
        return stack("rifle_ammo", i);
    }

    static ItemStack boltAmmo(int i) {
        return stack("sniper_ammo", i);
    }

    static List<ItemStack> pistolPair(int i) {
        ItemStack itemStack = stack("glock_17", 1);
        if (itemStack.m_41619_()) {
            return List.of();
        } else {
            ItemStack itemStack1 = LootGear.ammunitionForWeapon(itemStack, j -> 0);
            if (!itemStack1.m_41619_() && new ResourceLocation("superbwarfare", "handgun_ammo").equals(ForgeRegistries.ITEMS.getKey(itemStack1.m_41720_()))) {
                itemStack1.m_41764_(Math.min(i, itemStack1.m_41741_()));
                return i >= 1 ? List.of(itemStack, itemStack1) : List.of();
            } else {
                return List.of();
            }
        }
    }

    static ItemStack battery(boolean bl) {
        ItemStack itemStack = stack(bl ? "small_battery_pack" : "battery", 1);
        if (itemStack.m_41619_()) {
            return itemStack;
        } else {
            Optional optional = itemStack.getCapability(ForgeCapabilities.ENERGY).resolve();
            if (!optional.isEmpty() && ((IEnergyStorage)optional.get()).getMaxEnergyStored() > 0) {
                IEnergyStorage iEnergyStorage = (IEnergyStorage)optional.get();
                int i = 0;

                while (
                    i < 16
                        && iEnergyStorage.canReceive()
                        && iEnergyStorage.getEnergyStored() < iEnergyStorage.getMaxEnergyStored()
                        && iEnergyStorage.receiveEnergy(iEnergyStorage.getMaxEnergyStored() - Math.max(0, iEnergyStorage.getEnergyStored()), false) > 0
                ) {
                    i++;
                }

                return iEnergyStorage.getEnergyStored() > 0 ? itemStack : ItemStack.f_41583_;
            } else {
                return ItemStack.f_41583_;
            }
        }
    }

    private static ItemStack stack(String string, int i) {
        ResourceLocation resourceLocation = new ResourceLocation("superbwarfare", string);
        if (i >= 1 && !Settings.bannedItems.contains(resourceLocation.toString())) {
            Item item = ForgeRegistries.ITEMS.getValue(resourceLocation);
            if (item != null && item != Items.f_41852_) {
                ItemStack itemStack = new ItemStack(item);
                itemStack.m_41764_(Math.min(i, itemStack.m_41741_()));
                return itemStack;
            } else {
                return ItemStack.f_41583_;
            }
        } else {
            return ItemStack.f_41583_;
        }
    }
}
