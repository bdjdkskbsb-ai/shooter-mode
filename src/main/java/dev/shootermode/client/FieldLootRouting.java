package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent.Opening;

final class FieldLootRouting {
    private static final String STOCK_VEHICLE_SCREEN = "com.atsuishio.superbwarfare.client.screens.VehicleScreen";

    private FieldLootRouting() {
    }

    static void open(Opening opening) {
        Screen screen = opening.getNewScreen();
        if (screen != null && FieldUiState.enabled(Minecraft.m_91087_())) {
            Screen screen1 = FieldLootScreen.wrap(screen);
            if (screen1 != null && screen1 != screen) {
                opening.setNewScreen(screen1);
            } else if ("com.atsuishio.superbwarfare.client.screens.VehicleScreen".equals(screen.getClass().getName())) {
                try {
                    screen1 = VehicleLootScreen.wrap(screen);
                    if (screen1 != null && screen1 != screen) {
                        opening.setNewScreen(screen1);
                    }
                } catch (LinkageError linkageError) {
                }
            }
        }
    }
}
