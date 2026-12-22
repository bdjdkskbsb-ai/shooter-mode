package dev.shootermode.client;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import dev.shootermode.ShooterMod;

/** Optional binding while the two Alpha78 branches can still be built separately. */
final class PocketInput {
    private static final Method POCKET = lookup("selectPocket");
    private static final Method WEAPON = lookup("selectWeapon");

    private PocketInput() {}

    private static Method lookup(String name) {
        try {
            Class<?> actions = Class.forName("dev.shootermode.client.PocketActions", false, PocketInput.class.getClassLoader());
            Method method = actions.getDeclaredMethod(name, int.class);
            return Modifier.isStatic(method.getModifiers()) && method.canAccess(null) ? method : null;
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (NoSuchMethodException | LinkageError invalid) {
            ShooterMod.LOGGER.warn("Missing inventory action {}", name, invalid);
            return null;
        }
    }

    static void select(int action) {
        if (action < 0 || action >= 9) return;
        Method method = action < 6 ? POCKET : WEAPON;
        if (method == null) return;
        try {
            method.invoke(null, action < 6 ? action : action - 6);
        } catch (ReflectiveOperationException ex) {
            ShooterMod.LOGGER.warn("Inventory action {} failed", action, ex);
        }
    }
}
