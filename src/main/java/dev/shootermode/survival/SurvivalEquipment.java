package dev.shootermode.survival;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.registries.ForgeRegistries;

final class SurvivalEquipment {
    private static final String CAPS = "caps_awim_tactical_gear_rework";
    private static final ResourceLocation[] HEAD = new ResourceLocation[]{
        new ResourceLocation("caps_awim_tactical_gear_rework", "capblack_helmet"),
        new ResourceLocation("caps_awim_tactical_gear_rework", "capolive_helmet"),
        new ResourceLocation("caps_awim_tactical_gear_rework", "koyotset_helmet"),
        new ResourceLocation("caps_awim_tactical_gear_rework", "kzonerusssetoperator_helmet")
    };
    private static final ResourceLocation[] BODY = new ResourceLocation[]{
        new ResourceLocation("caps_awim_tactical_gear_rework", "koyotset_chestplate"),
        new ResourceLocation("caps_awim_tactical_gear_rework", "kzonerusssetoperator_chestplate"),
        new ResourceLocation("caps_awim_tactical_gear_rework", "tarkoveight_chestplate")
    };
    static final ResourceLocation VVP_URAL = new ResourceLocation("vvp", "ural");
    private static final ResourceLocation PACK = new ResourceLocation("superbwarfare", "medium_battery_pack");

    private SurvivalEquipment() {
    }

    static List<ResourceLocation> capsOutfit(IntUnaryOperator intUnaryOperator) {
        ArrayList arrayList = new ArrayList(2);
        arrayList.add(HEAD[intUnaryOperator.applyAsInt(HEAD.length)]);
        arrayList.add(BODY[intUnaryOperator.applyAsInt(BODY.length)]);
        return List.copyOf(arrayList);
    }

    private static boolean verifiedElectricVehicle(ResourceLocation resourceLocation) {
        return VehicleProfiles.profile(resourceLocation) != null;
    }

    static ItemStack optionalBattery(ResourceLocation resourceLocation) {
        if (!verifiedElectricVehicle(resourceLocation)) {
            return ItemStack.f_41583_;
        } else {
            Item item = ForgeRegistries.ITEMS.getValue(PACK);
            if (item == null) {
                return ItemStack.f_41583_;
            } else {
                ItemStack itemStack = new ItemStack(item);
                Optional optional = itemStack.getCapability(ForgeCapabilities.ENERGY).resolve();
                if (!optional.isEmpty() && ((IEnergyStorage)optional.get()).canReceive()) {
                    IEnergyStorage iEnergyStorage = (IEnergyStorage)optional.get();
                    iEnergyStorage.receiveEnergy(iEnergyStorage.getMaxEnergyStored(), false);
                    return iEnergyStorage.getEnergyStored() > 0 ? itemStack : ItemStack.f_41583_;
                } else {
                    return ItemStack.f_41583_;
                }
            }
        }
    }

    static boolean emptyNewVehicleCharge(Entity entity, ResourceLocation resourceLocation) {
        if (!verifiedElectricVehicle(resourceLocation)) {
            return true;
        } else {
            return entity.m_9236_().f_46443_
                ? false
                : entity.getCapability(ForgeCapabilities.ENERGY).map(SurvivalEquipment::drainInstalledCharge).orElse(false);
        }
    }

    static boolean drainInstalledCharge(IEnergyStorage iEnergyStorage) {
        for (int i = 0; i < 12; i++) {
            int j = iEnergyStorage.getEnergyStored();
            if (j == 0) {
                return true;
            }

            if (j < 0 || !iEnergyStorage.canExtract() || iEnergyStorage.extractEnergy(j, false) <= 0 || iEnergyStorage.getEnergyStored() >= j) {
                return false;
            }
        }

        return iEnergyStorage.getEnergyStored() == 0;
    }
}
