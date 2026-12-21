package dev.shootermode.survival;

import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.Settings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.ForgeRegistries;

final class ZombieClassGear {
    private static final String CAPS = "caps_awim_tactical_gear_rework";
    private static final String SBW_GUN = "com.atsuishio.superbwarfare.item.gun.GunItem";
    private static final String DONE = "shootermode_survival_zombie_gear_applied";

    private ZombieClassGear() {
    }

    static void apply(ServerLevel serverLevel, Zombie zombie) {
        if (!zombie.getPersistentData().m_128471_("shootermode_survival_zombie_gear_applied")) {
            zombie.getPersistentData().m_128379_("shootermode_survival_zombie_gear_applied", true);
            zombie.m_21553_(false);

            for (EquipmentSlot equipmentSlot : EquipmentSlot.values()) {
                zombie.m_8061_(equipmentSlot, ItemStack.f_41583_);
                zombie.m_21409_(equipmentSlot, 0.0F);
            }

            int i = ZombieSpawnRules.armorPieces(serverLevel.f_46441_.m_188503_(100));
            boolean bl = ZombieSpawnRules.weapon(serverLevel.f_46441_.m_188503_(100));
            if (i != 0 || bl) {
                EnumMap enumMap = new EnumMap<>(EquipmentSlot.class);
                LinkedHashSet linkedHashSet = new LinkedHashSet();
                List list = ClassStore.all()
                    .values()
                    .stream()
                    .filter(classDef1 -> classDef1 != null && classDef1.id != null && classDef1.kit != null && !classDef1.kit.isEmpty())
                    .sorted(Comparator.comparing(classDef1 -> classDef1.id))
                    .toList();
                if (!list.isEmpty()) {
                    ClassDef classDef = (ClassDef)list.get(serverLevel.f_46441_.m_188503_(list.size()));
                    classDef.kit
                        .stream()
                        .filter(kitEntry -> kitEntry != null && kitEntry.nbt != null && kitEntry.slot >= 0 && kitEntry.slot <= 40)
                        .limit(41L)
                        .sorted(Comparator.comparingInt(kitEntry -> kitEntry.slot))
                        .forEach(kitEntry -> {
                            ItemStack itemStack = KitUtil.decode(kitEntry.nbt);
                            if (!itemStack.m_41619_()) {
                                Item item = itemStack.m_41720_();
                                ResourceLocation resourceLocation1 = ForgeRegistries.ITEMS.getKey(item);
                                if (allowed(resourceLocation1)) {
                                    if (i > 0) {
                                        addCaps(enumMap, resourceLocation1, item);
                                    }

                                    if (bl && weapon(resourceLocation1, item)) {
                                        linkedHashSet.add(item);
                                    }
                                }
                            }
                        });
                }

                if (enumMap.size() < i) {
                    for (ResourceLocation resourceLocation : SurvivalEquipment.capsOutfit(serverLevel.f_46441_::m_188503_)) {
                        if (allowed(resourceLocation)) {
                            addCaps(enumMap, resourceLocation, ForgeRegistries.ITEMS.getValue(resourceLocation));
                        }
                    }
                }

                ArrayList arrayList = new ArrayList(enumMap.entrySet());

                for (int j = 0; j < i && !arrayList.isEmpty(); j++) {
                    Entry entry = (Entry)arrayList.remove(serverLevel.f_46441_.m_188503_(arrayList.size()));
                    zombie.m_8061_((EquipmentSlot)entry.getKey(), new ItemStack((ItemLike)entry.getValue()));
                }

                if (!linkedHashSet.isEmpty()) {
                    ArrayList arrayList1 = new ArrayList(linkedHashSet);
                    zombie.m_8061_(EquipmentSlot.MAINHAND, new ItemStack((ItemLike)arrayList1.get(serverLevel.f_46441_.m_188503_(arrayList1.size()))));
                }
            }
        }
    }

    private static boolean allowed(ResourceLocation resourceLocation) {
        return resourceLocation != null && !Settings.bannedItems.contains(resourceLocation.toString());
    }

    private static void addCaps(EnumMap<EquipmentSlot, Item> enumMap, ResourceLocation resourceLocation, Item item) {
        if ("caps_awim_tactical_gear_rework".equals(resourceLocation.m_135827_())
            && item instanceof ArmorItem armorItem
            && armorItem.m_40402_().m_20743_() == Type.ARMOR) {
            enumMap.putIfAbsent(armorItem.m_40402_(), item);
        }
    }

    private static boolean weapon(ResourceLocation resourceLocation, Item item) {
        if (!(item instanceof SwordItem) && !(item instanceof AxeItem)) {
            if (!"superbwarfare".equals(resourceLocation.m_135827_())) {
                return false;
            } else {
                for (Class class_ = item.getClass(); class_ != null; class_ = class_.getSuperclass()) {
                    if ("com.atsuishio.superbwarfare.item.gun.GunItem".equals(class_.getName())) {
                        return true;
                    }
                }

                return false;
            }
        } else {
            return true;
        }
    }
}
