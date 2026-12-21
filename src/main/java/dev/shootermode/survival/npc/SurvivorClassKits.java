package dev.shootermode.survival.npc;

import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.Settings;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraftforge.registries.ForgeRegistries;

final class SurvivorClassKits {
    private static final String SBW_GUN_CLASS = "com.atsuishio.superbwarfare.item.gun.GunItem";
    private static final int MAX_ARROWS = 64;

    private SurvivorClassKits() {
    }

    static ClassDef pick(ServerLevel serverLevel, String string) {
        if (string != null) {
            return ClassStore.get(string);
        } else {
            List list = ClassStore.all()
                .values()
                .stream()
                .filter(classDef -> classDef != null && classDef.id != null && classDef.kit != null && !classDef.kit.isEmpty())
                .sorted(Comparator.comparing(classDef -> classDef.id))
                .toList();
            return list.isEmpty() ? null : (ClassDef)list.get(serverLevel.f_46441_.m_188503_(list.size()));
        }
    }

    static void apply(SurvivorNpc survivorNpc, ClassDef classDef) {
        if (classDef != null && classDef.kit != null) {
            survivorNpc.setServerClass(classDef.id, classDef.name);
            ItemStack itemStack = ItemStack.f_41583_;
            ItemStack itemStack1 = ItemStack.f_41583_;
            ItemStack itemStack2 = ItemStack.f_41583_;
            ItemStack itemStack3 = ItemStack.f_41583_;
            ResourceLocation resourceLocation = null;
            int i = 0;

            for (ClassDef.KitEntry kitEntry : classDef.kit
                .stream()
                .filter(kitEntry1 -> kitEntry1 != null && kitEntry1.nbt != null && kitEntry1.slot >= 0 && kitEntry1.slot <= 40)
                .sorted(Comparator.comparingInt(kitEntry1 -> kitEntry1.slot))
                .toList()) {
                ItemStack itemStack4 = KitUtil.decode(kitEntry.nbt);
                if (!itemStack4.m_41619_()) {
                    ResourceLocation resourceLocation1 = ForgeRegistries.ITEMS.getKey(itemStack4.m_41720_());
                    if (resourceLocation1 != null && !Settings.bannedItems.contains(resourceLocation1.toString())) {
                        if (itemStack4.m_41720_() instanceof ArmorItem armorItem) {
                            EquipmentSlot equipmentSlot = armorItem.m_40402_();
                            if (SurvivorNpcTypes.isCapsNamespace(resourceLocation1.m_135827_())
                                && equipmentSlot.m_20743_() == Type.ARMOR
                                && survivorNpc.m_6844_(equipmentSlot).m_41619_()) {
                                equip(survivorNpc, equipmentSlot, itemStack4);
                            }
                        } else if (itemStack4.m_150930_(Items.f_42412_)) {
                            i = Math.min(64, i + Math.min(64, itemStack4.m_41613_()));
                        } else if (itemStack4.m_150930_(Items.f_42411_) && itemStack.m_41619_()) {
                            itemStack = itemStack4;
                        } else if (isSbwFallbackItem(itemStack4, resourceLocation1)) {
                            if (itemStack1.m_41619_()) {
                                itemStack1 = itemStack4;
                                resourceLocation = resourceLocation1;
                            } else if (itemStack2.m_41619_() && SurvivorKitMagazineRules.distinct(resourceLocation, resourceLocation1)) {
                                itemStack2 = itemStack4;
                            }
                        } else if (itemStack3.m_41619_()
                            && (
                                itemStack4.m_41720_() instanceof SwordItem
                                    || itemStack4.m_41720_() instanceof AxeItem
                                    || isRecognizedSbwDisplay(itemStack4, resourceLocation1)
                            )) {
                            itemStack3 = itemStack4;
                        }
                    }
                }
            }

            if (!itemStack.m_41619_() && i > 0) {
                equip(survivorNpc, EquipmentSlot.MAINHAND, itemStack);
                survivorNpc.setKitArrows(i);
            } else if (!itemStack1.m_41619_()) {
                int j = magazineCapacity(itemStack1);
                int k = magazineCapacity(itemStack2);
                survivorNpc.configureWeaponMagazines(SurvivorSbwCadence.copySelectedMode(itemStack1), SurvivorSbwCadence.copySelectedMode(itemStack2), j, k);
            } else if (!itemStack3.m_41619_()) {
                equip(survivorNpc, EquipmentSlot.MAINHAND, itemStack3);
            } else if (!itemStack.m_41619_()) {
                equip(survivorNpc, EquipmentSlot.MAINHAND, itemStack);
            }
        }
    }

    static ItemStack legacyBackup(String string, ItemStack itemStack) {
        if (!isSbwFallbackItem(itemStack)) {
            return ItemStack.f_41583_;
        } else {
            ClassDef classDef = ClassStore.get(string);
            if (classDef != null && classDef.kit != null) {
                ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());

                for (ClassDef.KitEntry kitEntry : classDef.kit
                    .stream()
                    .filter(kitEntry1 -> kitEntry1 != null && kitEntry1.nbt != null && kitEntry1.slot >= 0 && kitEntry1.slot <= 40)
                    .sorted(Comparator.comparingInt(kitEntry1 -> kitEntry1.slot))
                    .limit(41L)
                    .toList()) {
                    ItemStack itemStack1 = KitUtil.decode(kitEntry.nbt);
                    if (isSbwFallbackItem(itemStack1)
                        && SurvivorKitMagazineRules.distinct(resourceLocation, ForgeRegistries.ITEMS.getKey(itemStack1.m_41720_()))) {
                        return SurvivorSbwCadence.copySelectedMode(itemStack1);
                    }
                }

                return ItemStack.f_41583_;
            } else {
                return ItemStack.f_41583_;
            }
        }
    }

    static int magazineCapacity(ItemStack itemStack) {
        return isSbwFallbackItem(itemStack) ? SurvivorKitMagazineMetadata.capacity(itemStack) : 0;
    }

    static boolean isSbwFallbackItem(ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return false;
        } else {
            ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
            return resourceLocation != null && !Settings.bannedItems.contains(resourceLocation.toString()) && isSbwFallbackItem(itemStack, resourceLocation);
        }
    }

    private static boolean isSbwFallbackItem(ItemStack itemStack, ResourceLocation resourceLocation) {
        return isRecognizedSbwDisplay(itemStack, resourceLocation) && SurvivorNpcRules.verifiedSbwFallbackClassName(itemStack.m_41720_().getClass().getName());
    }

    private static boolean isRecognizedSbwDisplay(ItemStack itemStack, ResourceLocation resourceLocation) {
        if (!resourceLocation.m_135827_().equals("superbwarfare")) {
            return false;
        } else {
            for (Class class_ = itemStack.m_41720_().getClass(); class_ != null; class_ = class_.getSuperclass()) {
                if (class_.getName().equals("com.atsuishio.superbwarfare.item.gun.GunItem")) {
                    return true;
                }
            }

            return false;
        }
    }

    private static void equip(SurvivorNpc survivorNpc, EquipmentSlot equipmentSlot, ItemStack itemStack) {
        ItemStack itemStack1 = itemStack.m_41777_();
        itemStack1.m_41764_(1);
        survivorNpc.m_8061_(equipmentSlot, itemStack1);
        survivorNpc.m_21409_(equipmentSlot, 0.0F);
    }
}
