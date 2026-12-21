package dev.shootermode.survival.device.client;

import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.device.SurvivalDevices;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

public final class OffhandDeviceOpen {
    public static boolean open(Minecraft minecraft, ItemStack itemStack) {
        int i = FieldDeviceSlots.kind(itemStack);
        if (i == 1) {
            PdaHandRenderer.raiseThenOpen(() -> minecraft.m_91152_(new PdaMapScreen(SurvivalDevices.readPda(itemStack))));
            return true;
        } else if (i == 2) {
            minecraft.m_91152_(new DeviceScreen.Radio());
            return true;
        } else {
            return false;
        }
    }
}
