package dev.shootermode.survival;

import dev.shootermode.data.ClassDef;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.KitUtil;
import dev.shootermode.data.Settings;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.function.IntUnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.registries.ForgeRegistries;

public final class LootGear {
    private static final int MAX_KIT_CLASSES = 4;
    private static final int MAX_KIT_ENTRIES = 41;
    private static final String SBW = "superbwarfare";
    private static final String SBW_GUN = "com.atsuishio.superbwarfare.item.gun.GunItem";
    private static final ResourceLocation ARROW = new ResourceLocation("minecraft", "arrow");
    private static final List<String> AMMO_PATHS = List.of("handgun_ammo", "rifle_ammo", "shotgun_ammo", "sniper_ammo", "heavy_ammo");
    private static final List<String> BATTERY_PATHS = List.of("small_battery_pack", "medium_battery_pack", "large_battery_pack");
    private static final Map<String, List<String>> DEFAULT_GUNS = Map.of(
        "handgun_ammo",
        List.of("glock_17", "glock_18", "m_1911", "mp_443", "mp_5", "vector"),
        "rifle_ammo",
        List.of(
            "ak_12", "ak_47", "devotion", "hk_416", "insidious", "m_4", "m_60", "marlin", "minigun", "mk_14", "qbz_191", "qbz_95", "rpk", "sks", "trachelium"
        ),
        "shotgun_ammo",
        List.of("aa_12", "homemade_shotgun", "m_870"),
        "sniper_ammo",
        List.of("awm", "hunting_rifle", "k_98", "m_98b", "mosin_nagant", "sentinel", "svd"),
        "heavy_ammo",
        List.of("m_2_hb", "ntw_20")
    );

    private LootGear() {
    }

    public static ItemStack ammunition(ServerLevel serverLevel, ServerPlayer serverPlayer) {
        return ammunition(serverLevel, serverPlayer, true);
    }

    static ItemStack ammunitionForCache(ServerLevel serverLevel, ServerPlayer serverPlayer) {
        return ammunition(serverLevel, serverPlayer, false);
    }

    private static ItemStack ammunition(ServerLevel serverLevel, ServerPlayer serverPlayer, boolean bl) {
        if (serverPlayer != null && serverPlayer.m_9236_() == serverLevel && serverPlayer.m_6084_() && !serverPlayer.m_5833_()) {
            ItemStack itemStack = ammunitionForWeapon(serverPlayer.m_21205_(), serverLevel.f_46441_::m_188503_);
            if (!itemStack.m_41619_()) {
                return itemStack;
            }

            itemStack = ammunitionForWeapon(serverPlayer.m_21206_(), serverLevel.f_46441_::m_188503_);
            if (!itemStack.m_41619_()) {
                return itemStack;
            }

            Inventory inventory = serverPlayer.m_150109_();
            LinkedHashSet linkedHashSet = new LinkedHashSet();

            for (int i = 0; i < Math.min(inventory.m_6643_(), 41); i++) {
                ammoType(inventory.m_8020_(i)).filter(LootGear::isRegistered).ifPresent(linkedHashSet::add);
            }

            ItemStack itemStack3 = choose(List.copyOf(linkedHashSet), serverLevel.f_46441_::m_188503_);
            if (!itemStack3.m_41619_()) {
                return itemStack3;
            }
        }

        List list = ClassStore.all()
            .values()
            .stream()
            .filter(classDef1 -> classDef1 != null && classDef1.id != null && classDef1.kit != null)
            .sorted(Comparator.comparing(classDef1 -> classDef1.id))
            .toList();
        if (!list.isEmpty()) {
            int k = serverLevel.f_46441_.m_188503_(list.size());

            for (int l = 0; l < Math.min(list.size(), 4); l++) {
                ClassDef classDef = (ClassDef)list.get((k + l) % list.size());
                LinkedHashSet linkedHashSet1 = new LinkedHashSet();
                LinkedHashSet linkedHashSet2 = new LinkedHashSet();

                for (int j = 0; j < Math.min(classDef.kit.size(), 41); j++) {
                    ClassDef.KitEntry kitEntry = classDef.kit.get(j);
                    if (kitEntry != null && kitEntry.nbt != null && kitEntry.slot >= 0 && kitEntry.slot <= 40) {
                        ItemStack itemStack1 = KitUtil.decode(kitEntry.nbt);
                        ResourceLocation resourceLocation = itemId(itemStack1);
                        if (recognized(resourceLocation) && isRegistered(resourceLocation)) {
                            linkedHashSet2.add(resourceLocation);
                        } else {
                            ammoType(itemStack1).filter(LootGear::isRegistered).ifPresent(linkedHashSet1::add);
                        }
                    }
                }

                ItemStack itemStack4 = choose(List.copyOf(linkedHashSet1.isEmpty() && bl ? linkedHashSet2 : linkedHashSet1), serverLevel.f_46441_::m_188503_);
                if (!itemStack4.m_41619_()) {
                    return itemStack4;
                }
            }
        }

        if (!bl) {
            return ItemStack.f_41583_;
        } else {
            ItemStack itemStack2 = choose(availableSbwAmmo(), serverLevel.f_46441_::m_188503_);
            return itemStack2.m_41619_() ? stack(ARROW, 4 + serverLevel.f_46441_.m_188503_(5)) : itemStack2;
        }
    }

    public static ItemStack ammunitionForWeapon(ItemStack itemStack, IntUnaryOperator intUnaryOperator) {
        return ammoType(itemStack).map(resourceLocation -> rolledAmmo(resourceLocation, intUnaryOperator)).orElse(ItemStack.f_41583_);
    }

    public static List<ResourceLocation> availableSbwAmmo() {
        return AMMO_PATHS.stream().map(string -> new ResourceLocation("superbwarfare", string)).filter(LootGear::isRegistered).toList();
    }

    public static ItemStack chargedBattery(ServerLevel serverLevel) {
        ArrayList arrayList = new ArrayList(BATTERY_PATHS.size());

        for (String string : BATTERY_PATHS) {
            ResourceLocation resourceLocation = new ResourceLocation("superbwarfare", string);
            if (isRegistered(resourceLocation)) {
                arrayList.add(resourceLocation);
            }
        }

        if (arrayList.isEmpty()) {
            return ItemStack.f_41583_;
        } else {
            int l = serverLevel.f_46441_.m_188503_(arrayList.size());

            for (int m = 0; m < arrayList.size(); m++) {
                ItemStack itemStack = stack((ResourceLocation)arrayList.get((l + m) % arrayList.size()), 1);
                Optional optional = itemStack.getCapability(ForgeCapabilities.ENERGY).resolve();
                if (!optional.isEmpty()) {
                    IEnergyStorage iEnergyStorage = (IEnergyStorage)optional.get();
                    int i = iEnergyStorage.getMaxEnergyStored();
                    if (i > 0 && iEnergyStorage.canReceive()) {
                        for (int j = 0; j < 16 && iEnergyStorage.getEnergyStored() < i; j++) {
                            int k = i - Math.max(0, iEnergyStorage.getEnergyStored());
                            if (iEnergyStorage.receiveEnergy(k, false) <= 0) {
                                break;
                            }
                        }

                        if (iEnergyStorage.getEnergyStored() > 0) {
                            return itemStack;
                        }
                    }
                }
            }

            return ItemStack.f_41583_;
        }
    }

    private static Optional<ResourceLocation> ammoType(ItemStack itemStack) {
        ResourceLocation resourceLocation = itemId(itemStack);
        if (resourceLocation == null || banned(resourceLocation)) {
            return Optional.empty();
        } else if (itemStack.m_150930_(Items.f_42411_) || itemStack.m_150930_(Items.f_42717_)) {
            return Optional.of(ARROW);
        } else if (!isSbwGun(itemStack)) {
            return Optional.empty();
        } else {
            LootGear.ReadResult readResult = LootGear.OptionalSbwAmmo.read(itemStack);
            if (readResult.bound) {
                return Optional.ofNullable(readResult.ammo);
            } else {
                return "superbwarfare".equals(resourceLocation.m_135827_())
                    ? baseline(resourceLocation.m_135815_()).map(string -> new ResourceLocation("superbwarfare", string))
                    : Optional.empty();
            }
        }
    }

    static Optional<String> baseline(String string) {
        return DEFAULT_GUNS.entrySet().stream().filter(entry -> entry.getValue().contains(string)).map(Entry::getKey).findFirst();
    }

    private static boolean isSbwGun(ItemStack itemStack) {
        for (Class class_ = itemStack.m_41720_().getClass(); class_ != null; class_ = class_.getSuperclass()) {
            if ("com.atsuishio.superbwarfare.item.gun.GunItem".equals(class_.getName())) {
                return true;
            }
        }

        return false;
    }

    private static ItemStack rolledAmmo(ResourceLocation resourceLocation, IntUnaryOperator intUnaryOperator) {
        boolean bl = "heavy_ammo".equals(resourceLocation.m_135815_()) || "sniper_ammo".equals(resourceLocation.m_135815_());
        return stack(resourceLocation, bl ? 2 + intUnaryOperator.applyAsInt(4) : 4 + intUnaryOperator.applyAsInt(7));
    }

    private static ItemStack choose(List<ResourceLocation> list, IntUnaryOperator intUnaryOperator) {
        return list.isEmpty() ? ItemStack.f_41583_ : rolledAmmo((ResourceLocation)list.get(intUnaryOperator.applyAsInt(list.size())), intUnaryOperator);
    }

    private static boolean recognized(ResourceLocation resourceLocation) {
        return resourceLocation != null
            && (ARROW.equals(resourceLocation) || "superbwarfare".equals(resourceLocation.m_135827_()) && AMMO_PATHS.contains(resourceLocation.m_135815_()));
    }

    private static boolean banned(ResourceLocation resourceLocation) {
        return Settings.bannedItems.contains(resourceLocation.toString());
    }

    private static ResourceLocation itemId(ItemStack itemStack) {
        return itemStack.m_41619_() ? null : ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
    }

    private static boolean isRegistered(ResourceLocation resourceLocation) {
        return !stack(resourceLocation, 1).m_41619_();
    }

    private static ItemStack stack(ResourceLocation resourceLocation, int i) {
        if (resourceLocation != null && !banned(resourceLocation)) {
            Item item = ForgeRegistries.ITEMS.getValue(resourceLocation);
            if (item != null && item != Items.f_41852_) {
                ItemStack itemStack = new ItemStack(item, i);
                itemStack.m_41764_(Math.min(i, itemStack.m_41741_()));
                return itemStack;
            } else {
                return ItemStack.f_41583_;
            }
        } else {
            return ItemStack.f_41583_;
        }
    }

    private static final class OptionalSbwAmmo {
        private static final LootGear.ReadResult UNAVAILABLE = new LootGear.ReadResult(false, null);
        private static final LootGear.OptionalSbwAmmo.Api API = bind();

        private static LootGear.OptionalSbwAmmo.Api bind() {
            try {
                Class class_ = Class.forName("com.atsuishio.superbwarfare.data.gun.GunData");
                Class class_x = Class.forName("com.atsuishio.superbwarfare.data.gun.AmmoConsumer");
                Class class_xx = Class.forName("com.atsuishio.superbwarfare.data.gun.Ammo");
                return new LootGear.OptionalSbwAmmo.Api(
                    class_.getMethod("from", ItemStack.class),
                    class_.getMethod("selectedAmmoConsumer"),
                    class_x.getMethod("getPlayerAmmoType"),
                    class_xx.getMethod("getItemStack")
                );
            } catch (LinkageError | SecurityException | ReflectiveOperationException reflectiveOperationException) {
                return null;
            }
        }

        static LootGear.ReadResult read(ItemStack itemStack) {
            if (API == null) {
                return UNAVAILABLE;
            } else {
                try {
                    Object object = API.from.invoke(null, itemStack.m_41777_());
                    Object object1 = object == null ? null : API.selected.invoke(object);
                    Object object2 = object1 == null ? null : API.playerType.invoke(object1);
                    if (object2 == null) {
                        return new LootGear.ReadResult(true, null);
                    } else {
                        ResourceLocation resourceLocation = API.stack.invoke(object2) instanceof ItemStack itemStack1 ? LootGear.itemId(itemStack1) : null;
                        return new LootGear.ReadResult(true, LootGear.recognized(resourceLocation) ? resourceLocation : null);
                    }
                } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                    return UNAVAILABLE;
                }
            }
        }

        private record Api(Method from, Method selected, Method playerType, Method stack) {
        }
    }

    private record ReadResult(boolean bound, ResourceLocation ammo) {
    }
}
