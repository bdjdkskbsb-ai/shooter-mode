package dev.shootermode.client;

import com.google.gson.JsonParser;
import dev.shootermode.survival.pack.BoardMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.client.event.ScreenEvent.Opening;

public final class BoardClient {
    private BoardClient() {
    }

    public static void register() {
    }

    static boolean fits(int i, int j) {
        return i >= 192 && j >= 150;
    }

    public static boolean route(Opening opening) {
        Minecraft minecraft = Minecraft.m_91087_();
        Screen screen = opening.getNewScreen();
        // F8 changes the HUD/personal-interface preference, not whether ordinary
        // live Survival containers must be searched. Keep the existing menu/fit checks.
        if (screen != null && minecraft.f_91074_ != null
                && (FieldUiState.enabled(minecraft)
                    || screen.getClass() == ContainerScreen.class && FieldUiState.activeGame(minecraft))
                && (!ClientState.inMatch() || "ALIVE".equals(ClientState.status()) && !"ENDING".equals(ClientState.str("st")))) {
            Class class_ = screen.getClass();
            boolean bl = class_ == InventoryScreen.class || class_ == FieldInventoryScreen.class;
            boolean bl1 = class_.getName().equals("com.atsuishio.superbwarfare.client.screens.VehicleScreen");
            boolean loot = class_ == ContainerScreen.class || class_ == ShulkerBoxScreen.class
                || class_ == HopperScreen.class || class_ == DispenserScreen.class;
            if (!bl && !bl1 && !loot) {
                return false;
            } else if (screen instanceof AbstractContainerScreen abstractContainerScreen) {
                AbstractContainerMenu abstractContainerMenu = abstractContainerScreen.m_6262_();
                BoardMenu boardMenu = BoardMenu.inspect(minecraft.f_91074_, abstractContainerMenu);
                if (boardMenu != null
                    && boardMenu.personal() == bl
                    && boardMenu.vehicle() == bl1
                    && fits(minecraft.m_91268_().m_85445_(), minecraft.m_91268_().m_85446_())) {
                    opening.setNewScreen(new BoardScreen(minecraft.f_91074_, abstractContainerMenu, boardMenu, screen.m_96636_()));
                    return true;
                } else {
                    return true;
                }
            } else {
                return true;
            }
        } else {
            return false;
        }
    }

    public static boolean receive(String string, String string1) {
        if ("recoveryDeployResult".equals(string)) {
            if (Minecraft.m_91087_().f_91080_ instanceof BoardScreen boardScreen)
                boardScreen.recoveryDeployResult(string1);
            return true;
        }
        if (!"fieldBoard".equals(string)) {
            return false;
        } else {
            if (Minecraft.m_91087_().f_91080_ instanceof BoardScreen boardScreen) {
                try {
                    boardScreen.update(JsonParser.parseString(string1).getAsJsonObject());
                } catch (RuntimeException runtimeException) {
                }
            }

            return true;
        }
    }
}
