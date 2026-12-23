package dev.shootermode.survival;

import com.google.gson.JsonObject;
import dev.shootermode.survival.pack.BoardMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Retired in-field sale API. All sales now occur through the pre-departure quote. */
@Deprecated
public final class FieldTrade {
    private FieldTrade() {}

    public static void clear(ServerPlayer player) {}
    public static void describe(ServerPlayer player, JsonObject result, long revision) {}
    public static boolean sell(ServerPlayer player, BoardMenu menu, long revision, int slot, int n, ItemStack stack) {
        return false;
    }
}
