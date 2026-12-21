package dev.shootermode.survival.npc;

import dev.shootermode.data.Settings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.item.ItemStack;

final class SurvivorSbwCadence {
    private static final String SBW = "com.atsuishio.superbwarfare.data.gun.";

    private SurvivorSbwCadence() {
    }

    static SurvivorBurstClock.Plan plan(ItemStack itemStack) {
        return !itemStack.m_41619_() && SurvivorClassKits.isSbwFallbackItem(itemStack) ? read(SurvivorSbwCadence.OptionalSbw.API, itemStack.m_41777_()) : null;
    }

    static ItemStack copySelectedMode(ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return ItemStack.f_41583_;
        } else {
            ItemStack itemStack1 = new ItemStack(itemStack.m_41720_());
            if (!SurvivorClassKits.isSbwFallbackItem(itemStack)) {
                return itemStack1;
            } else {
                SurvivorSbwCadence.Api api = SurvivorSbwCadence.OptionalSbw.API;
                if (api == null) {
                    return itemStack1;
                } else {
                    try {
                        applySelectedMode(api, itemStack.m_41777_(), itemStack1);
                        return itemStack1;
                    } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                        return new ItemStack(itemStack.m_41720_());
                    }
                }
            }
        }
    }

    static boolean applySelectedMode(SurvivorSbwCadence.Api api, Object object, Object object1) throws ReflectiveOperationException {
        SurvivorSbwCadence.Data data = inspect(api, object);
        SurvivorSbwCadence.Data data1 = inspect(api, object1);
        if (data != null && data1 != null && data1.modes().size() <= 64) {
            Object object2 = api.mode.get(data.effectiveMode);
            if (!(object2 instanceof Enum)) {
                return false;
            } else {
                Object object3 = api.name.get(data.effectiveMode);

                for (int i = 0; i < data1.modes.size(); i++) {
                    Object object4 = data1.modes.get(i);
                    if (object4 != null && object2 == api.mode.get(object4) && Objects.equals(object3, api.name.get(object4))) {
                        api.setIndex.invoke(api.selectedModeIndex.get(data1.gun), i);
                        return true;
                    }
                }

                return false;
            }
        } else {
            return false;
        }
    }

    static SurvivorBurstClock.Plan read(SurvivorSbwCadence.Api api, Object object) {
        if (api != null && object != null) {
            try {
                SurvivorSbwCadence.Data data = inspect(api, object);
                if (data != null && api.mode.get(data.effectiveMode) instanceof Enum enum_) {
                    SurvivorBurstClock.Mode mode = SurvivorBurstClock.Mode.valueOf(enum_.name());
                    if (api.ammoCost.getInt(data.computed) != 1) {
                        return null;
                    } else {
                        SurvivorBurstClock.Spray spray = sprayFor(mode, api.gunType.get(data.computed));
                        int i = spray == SurvivorBurstClock.Spray.NONE ? 0 : (int)Settings.get("npcAutoSprayPause");
                        return new SurvivorBurstClock.Plan(
                            mode,
                            api.rpm.getInt(data.computed),
                            mode == SurvivorBurstClock.Mode.BURST ? api.configuredBurst.getInt(data.computed) : 1,
                            Math.max(0, api.groupCooldown.getInt(data.computed)),
                            Math.max(0, api.bolt.getInt(data.computed)),
                            Math.max(0, api.startDelay.getInt(data.computed)),
                            spray,
                            i
                        );
                    }
                } else {
                    return null;
                }
            } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                return null;
            }
        } else {
            return null;
        }
    }

    static SurvivorBurstClock.Spray sprayFor(SurvivorBurstClock.Mode mode, Object object) {
        if (mode == SurvivorBurstClock.Mode.AUTO && object instanceof Enum enum_) {
            String string = enum_.name();

            return switch (string) {
                case "RIFLE" -> SurvivorBurstClock.Spray.RIFLE;
                case "SMG" -> SurvivorBurstClock.Spray.SMG;
                default -> SurvivorBurstClock.Spray.NONE;
            };
        } else {
            return SurvivorBurstClock.Spray.NONE;
        }
    }

    private static SurvivorSbwCadence.Data inspect(SurvivorSbwCadence.Api api, Object object) throws ReflectiveOperationException {
        if (api != null && object != null) {
            Object object1 = api.from.invoke(null, object);
            Object object2 = object1 == null ? null : api.compute.invoke(object1, false);
            if ((object2 == null ? null : api.availableModes.invoke(object2)) instanceof List list && !list.isEmpty()) {
                Object object3 = api.selectedMode.invoke(object1, list);
                return object3 == null ? null : new SurvivorSbwCadence.Data(object1, object2, list, object3);
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private static SurvivorSbwCadence.Api discover() {
        try {
            return bind(
                Class.forName("com.atsuishio.superbwarfare.data.gun.GunData"),
                Class.forName("com.atsuishio.superbwarfare.data.gun.DefaultGunData"),
                Class.forName("com.atsuishio.superbwarfare.data.gun.FireModeInfo"),
                ItemStack.class
            );
        } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
            return null;
        }
    }

    static SurvivorSbwCadence.Api bind(Class<?> class_, Class<?> class_x, Class<?> class_xx, Class<?> class_xxx) throws ReflectiveOperationException {
        Field field = class_.getField("selectedFireMode");
        return new SurvivorSbwCadence.Api(
            class_.getMethod("from", class_x),
            class_.getMethod("compute", boolean.class),
            class_xxx.getMethod("availableFireModes"),
            class_.getMethod("selectedFireModeInfo", List.class),
            class_xx.getField("mode"),
            class_xx.getField("name"),
            class_xxx.getField("rpm"),
            class_xxx.getField("burstAmount"),
            class_xxx.getField("burstCooldown"),
            class_xxx.getField("boltActionTime"),
            class_xxx.getField("shootDelay"),
            class_xxx.getField("ammoCostPerShoot"),
            class_xxx.getField("gunType"),
            field,
            field.getType().getMethod("set", int.class)
        );
    }

    record Api(
        Method from,
        Method compute,
        Method availableModes,
        Method selectedMode,
        Field mode,
        Field name,
        Field rpm,
        Field configuredBurst,
        Field groupCooldown,
        Field bolt,
        Field startDelay,
        Field ammoCost,
        Field gunType,
        Field selectedModeIndex,
        Method setIndex
    ) {
    }

    private record Data(Object gun, Object computed, List<?> modes, Object effectiveMode) {
    }

    private static final class OptionalSbw {
        private static final SurvivorSbwCadence.Api API = SurvivorSbwCadence.discover();
    }
}
