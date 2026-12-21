package dev.shootermode.survival.npc;

import java.lang.reflect.Method;
import net.minecraft.world.item.ItemStack;

final class SurvivorKitMagazineMetadata {
    private static final SurvivorKitMagazineMetadata.Api API = bind();

    private SurvivorKitMagazineMetadata() {
    }

    private static SurvivorKitMagazineMetadata.Api bind() {
        try {
            Class class_ = Class.forName("com.atsuishio.superbwarfare.data.gun.GunData");
            Class class_x = Class.forName("com.atsuishio.superbwarfare.data.gun.GunProp");
            return new SurvivorKitMagazineMetadata.Api(
                class_.getMethod("from", ItemStack.class), class_.getMethod("get", class_x), class_x.getField("MAGAZINE").get(null)
            );
        } catch (LinkageError | SecurityException | ReflectiveOperationException reflectiveOperationException) {
            return null;
        }
    }

    static int capacity(ItemStack itemStack) {
        if (API != null) {
            try {
                Object object = API.from.invoke(null, new ItemStack(itemStack.m_41720_()));
                if (object != null && API.get.invoke(object, API.magazine) instanceof Integer integer && integer > 0) {
                    return SurvivorKitMagazineRules.capacity(integer);
                }
            } catch (LinkageError | RuntimeException | ReflectiveOperationException reflectiveOperationException) {
            }
        }

        return SurvivorKitMagazineRules.capacity(0);
    }

    private record Api(Method from, Method get, Object magazine) {
    }
}
