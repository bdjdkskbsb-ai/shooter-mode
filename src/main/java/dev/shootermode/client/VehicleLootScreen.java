package dev.shootermode.client;

import net.minecraft.client.gui.screens.Screen;

final class VehicleLootScreen {
    private static final String SBW = "com.atsuishio.superbwarfare.client.screens.VehicleScreen";

    private VehicleLootScreen() {
    }

    static Screen wrap(Screen screen) {
        if (screen != null && screen.getClass().getName().equals("com.atsuishio.superbwarfare.client.screens.VehicleScreen")) {
            try {
                return SuperbVehicleLoot.create(screen);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError linkageError) {
                return null;
            }
        } else {
            return null;
        }
    }
}
