package dev.shootermode.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.shootermode.ShooterMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

public final class ClassStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, ClassDef> CLASSES = new LinkedHashMap<>();

    private ClassStore() {
    }

    public static Map<String, ClassDef> all() {
        return CLASSES;
    }

    public static ClassDef get(String string) {
        return string == null ? null : CLASSES.get(string);
    }

    public static ClassDef first() {
        return CLASSES.values().stream().findFirst().orElse(null);
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("shootermode").resolve("classes.json");
    }

    public static String toJson() {
        return GSON.toJson(new ArrayList<>(CLASSES.values()));
    }

    public static List<ClassDef> parse(String string) {
        List<ClassDef> list = GSON.fromJson(string, (new TypeToken<List<ClassDef>>() {}).getType());
        if (list == null) {
            throw new IllegalArgumentException("Пустой список классов");
        } else {
            for (ClassDef classDef : list) {
                if (classDef == null || classDef.id == null || classDef.id.isBlank()) {
                    throw new IllegalArgumentException("Класс без идентификатора");
                }

                if (classDef.name == null || classDef.name.isBlank()) {
                    classDef.name = classDef.id;
                }

                if (classDef.description == null) {
                    classDef.description = "";
                }

                if (classDef.kit == null) {
                    classDef.kit = new ArrayList<>();
                }

                classDef.limit = Math.max(0, Math.min(20, classDef.limit));
            }

            return list;
        }
    }

    public static void replaceAll(List<ClassDef> list) {
        CLASSES.clear();

        for (ClassDef classDef : list) {
            CLASSES.put(classDef.id, classDef);
        }
    }

    public static void load() {
        CLASSES.clear();
        Path path = file();
        if (Files.exists(path)) {
            try {
                replaceAll(parse(Files.readString(path)));
            } catch (RuntimeException | IOException iOException) {
                ShooterMod.LOGGER.error("Не удалось прочитать classes.json", (Throwable)iOException);
            }
        }

        if (CLASSES.isEmpty()) {
            createDefaults();
            save();
        } else {
            ClassDef classDef = CLASSES.get("fpv");
            if (classDef != null && "FPV-оператор".equals(classDef.name)) {
                CLASSES.put("fpv", droneOperator());
                save();
                ShooterMod.LOGGER.info("Класс «FPV-оператор» заменён на «Оператор дронов» (Skyfront)");
            } else if (classDef != null) {
                boolean bl = false;

                for (ClassDef.KitEntry kitEntry : classDef.kit) {
                    ItemStack itemStack = KitUtil.decode(kitEntry.nbt);
                    if (!itemStack.m_41619_() && itemStack.m_41720_().toString().contains("battery_pack")) {
                        boolean bl1 = itemStack.getCapability(ForgeCapabilities.ENERGY)
                            .map(iEnergyStorage -> iEnergyStorage.getEnergyStored() > 0)
                            .orElse(true);
                        if (!bl1) {
                            ItemStack itemStack1 = charged(ForgeRegistries.ITEMS.getKey(itemStack.m_41720_()).toString());
                            if (!itemStack1.m_41619_()) {
                                itemStack1.m_41764_(itemStack.m_41613_());
                                kitEntry.nbt = KitUtil.entry(kitEntry.slot, itemStack1).nbt;
                                bl = true;
                            }
                        }
                    }
                }

                if (bl) {
                    save();
                    ShooterMod.LOGGER.info("Аккумуляторы в наборе класса «{}» заряжены", classDef.name);
                }
            }
        }
    }

    public static void save() {
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, toJson());
        } catch (IOException iOException) {
            ShooterMod.LOGGER.error("Не удалось сохранить classes.json", (Throwable)iOException);
        }
    }

    private static void put(ClassDef classDef, int i, String string, int j) {
        ItemStack itemStack = KitUtil.make(string, j);
        if (!itemStack.m_41619_()) {
            classDef.kit.add(KitUtil.entry(i, itemStack));
        }
    }

    private static int putMany(ClassDef classDef, int i, String string, int j) {
        ItemStack itemStack = KitUtil.make(string, 1);
        if (itemStack.m_41619_()) {
            return i;
        } else {
            int k = Math.max(1, itemStack.m_41741_());

            while (j > 0) {
                int l = Math.min(k, j);
                put(classDef, i++, string, l);
                j -= l;
            }

            return i;
        }
    }

    static ItemStack charged(String string) {
        ItemStack itemStack = KitUtil.make(string, 1);
        if (itemStack.m_41619_()) {
            return itemStack;
        } else {
            itemStack.getCapability(ForgeCapabilities.ENERGY).ifPresent(iEnergyStorage -> iEnergyStorage.receiveEnergy(Integer.MAX_VALUE, false));
            return itemStack;
        }
    }

    private static void putCharged(ClassDef classDef, int i, String string) {
        ItemStack itemStack = charged(string);
        if (!itemStack.m_41619_()) {
            classDef.kit.add(KitUtil.entry(i, itemStack));
        }
    }

    static ClassDef droneOperator() {
        String string = "superbwarfare:";
        String string1 = "skyfront:";
        ClassDef classDef = new ClassDef("fpv", "Оператор дронов");
        classDef.description = "Дроны Skyfront: FPV с гранатой РПГ, Mavic, Шахед с пультом и пусковой, РЭБ.";
        classDef.limit = 2;
        put(classDef, 0, string + "mp_5", 1);
        put(classDef, 1, string + "handgun_ammo", 64);
        int i = 2;
        i = putMany(classDef, i, string1 + "fpv_drone", 3);
        i = putMany(classDef, i, string + "rpg_rocket_standard", 3);
        i = putMany(classDef, i, string1 + "drone", 1);

        for (int j = 0; j < 4; j++) {
            i = putMany(classDef, i, string + "monitor", 1);
        }

        i = putMany(classDef, i, string1 + "shahed_136", 1);
        i = putMany(classDef, i, string1 + "launcher", 1);
        i = putMany(classDef, i, string1 + "shahed_terminal", 1);
        i = putMany(classDef, i, string1 + "reb", 1);
        putCharged(classDef, i, string + "medium_battery_pack");
        armor(classDef, "capblack");
        return classDef;
    }

    private static void armor(ClassDef classDef, String string) {
        String string1 = "caps_awim_tactical_gear_rework:";
        put(classDef, 36, string1 + string + "_boots", 1);
        put(classDef, 37, string1 + string + "_leggings", 1);
        put(classDef, 38, string1 + string + "_chestplate", 1);
        put(classDef, 39, string1 + string + "_helmet", 1);
    }

    private static void createDefaults() {
        String string = "superbwarfare:";
        ClassDef classDef = new ClassDef("assault", "Штурмовик");
        classDef.description = "Универсальный боец: автомат и ручной пулемёт.";
        put(classDef, 0, string + "ak_12", 1);
        put(classDef, 1, string + "rpk", 1);
        put(classDef, 2, string + "glock_17", 1);
        put(classDef, 3, string + "rifle_ammo", 64);
        put(classDef, 4, string + "rifle_ammo", 64);
        put(classDef, 5, string + "rifle_ammo", 64);
        put(classDef, 6, string + "handgun_ammo", 48);
        put(classDef, 7, string + "hand_grenade", 2);
        armor(classDef, "koyotset");
        CLASSES.put(classDef.id, classDef);
        ClassDef classDef1 = new ClassDef("grenadier", "Гранатомётчик");
        classDef1.description = "Борьба с техникой и укреплениями. Javelin: всего 2 ракеты.";
        classDef1.limit = 2;
        put(classDef1, 0, string + "rpg", 1);
        put(classDef1, 1, string + "javelin", 1);
        put(classDef1, 2, string + "glock_17", 1);
        put(classDef1, 3, string + "rpg_rocket_standard", 3);
        put(classDef1, 4, string + "javelin_missile", 2);
        put(classDef1, 5, string + "handgun_ammo", 48);
        armor(classDef1, "kzonerusssetoperator");
        CLASSES.put(classDef1.id, classDef1);
        CLASSES.put("fpv", droneOperator());
        ClassDef classDef2 = new ClassDef("sniper", "Снайпер");
        classDef2.description = "Дальний бой, ПНВ.";
        classDef2.limit = 2;
        put(classDef2, 0, string + "svd", 1);
        put(classDef2, 1, string + "glock_17", 1);
        put(classDef2, 2, string + "sniper_ammo", 64);
        put(classDef2, 3, string + "sniper_ammo", 32);
        put(classDef2, 4, string + "handgun_ammo", 48);
        put(classDef2, 5, "caps_awim_tactical_gear_rework:nvgmodule", 1);
        armor(classDef2, "capolive");
        CLASSES.put(classDef2.id, classDef2);
        ClassDef classDef3 = new ClassDef("medic", "Медик");
        classDef3.description = "Поднимает лежащих союзников (удерживайте ПКМ).";
        classDef3.limit = 2;
        classDef3.canRevive = true;
        put(classDef3, 0, string + "mp_5", 1);
        put(classDef3, 1, string + "handgun_ammo", 96);
        put(classDef3, 2, string + "medical_kit", 3);
        put(classDef3, 3, "caps_awim_tactical_gear_rework:bandage", 6);
        armor(classDef3, "tarkoveight");
        CLASSES.put(classDef3.id, classDef3);
    }
}
