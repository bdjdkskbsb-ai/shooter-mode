package dev.shootermode.survival.npc;

import java.lang.reflect.Method;
import net.minecraft.world.item.ItemStack;

final class SurvivorVirtualDamage {
    static final float FALLBACK_HP = 3.0F;
    static final float MAX_HP = 256.0F;
    private static final String GUN_DATA = "com.atsuishio.superbwarfare.data.gun.GunData";
    private static final String GUN_PROP = "com.atsuishio.superbwarfare.data.gun.GunProp";

    private SurvivorVirtualDamage() {
    }

    static SurvivorVirtualDamage.Base forHeld(ItemStack itemStack) {
        if (!itemStack.m_41619_() && SurvivorClassKits.isSbwFallbackItem(itemStack)) {
            SurvivorVirtualDamage.Api api = SurvivorVirtualDamage.OptionalSbw.API;
            if (api == null) {
                return checked(null);
            } else {
                try {
                    return read(api, itemStack.m_41777_());
                } catch (LinkageError | RuntimeException runtimeException) {
                    return checked(null);
                }
            }
        } else {
            return checked(null);
        }
    }

    private static SurvivorVirtualDamage.Api discover() {
        try {
            return bind(
                Class.forName("com.atsuishio.superbwarfare.data.gun.GunData"), Class.forName("com.atsuishio.superbwarfare.data.gun.GunProp"), ItemStack.class
            );
        } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
            return null;
        }
    }

    static SurvivorVirtualDamage.Api bind(Class<?> class_, Class<?> class_x, Class<?> class_xx) throws ReflectiveOperationException {
        return new SurvivorVirtualDamage.Api(class_.getMethod("from", class_x), class_.getMethod("get", class_xx), class_xx.getField("DAMAGE").get(null));
    }

    static SurvivorVirtualDamage.Base read(SurvivorVirtualDamage.Api api, Object object) {
        if (api != null && object != null) {
            try {
                Object object1 = api.from.invoke(null, object);
                return checked(object1 == null ? null : api.get.invoke(object1, api.damage));
            } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
                return checked(null);
            }
        } else {
            return checked(null);
        }
    }

    static SurvivorVirtualDamage.Base checked(Object object) {
        if (object instanceof Number number) {
            double d = number.doubleValue();
            return Double.isFinite(d) && !(d < 0.0)
                ? new SurvivorVirtualDamage.Base((float)Math.min(d, 256.0), true)
                : new SurvivorVirtualDamage.Base(3.0F, false);
        } else {
            return new SurvivorVirtualDamage.Base(3.0F, false);
        }
    }

    record Api(Method from, Method get, Object damage) {
    }

    record Base(float hp, boolean fromSbw) {
    }

    private static final class OptionalSbw {
        private static final SurvivorVirtualDamage.Api API = SurvivorVirtualDamage.discover();
    }
}
