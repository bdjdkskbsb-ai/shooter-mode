package dev.shootermode.survival;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** No crafting in the active game mode. Vanilla play outside that mode is unaffected. */
@Mod.EventBusSubscriber(modid = "shootermode")
public final class FieldCraftPolicy {
    private FieldCraftPolicy() {}

    public static boolean active(Player player) {
        return player instanceof ServerPlayer server && server.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(server.m_284548_());
    }

    public static boolean crafting(AbstractContainerMenu menu) {
        return menu instanceof InventoryMenu || menu instanceof CraftingMenu;
    }

    public static boolean rejectClick(AbstractContainerMenu menu, int slot, ClickType type, Player player) {
        if (!active(player) || !crafting(menu)) return false;
        // A native workbench may still be open when another player starts Survival.
        // Its shift-click from player storage tries to fill inputs 1..9 before moving
        // between storage sections, so blocking only direct input clicks is insufficient.
        if (menu.getClass() == CraftingMenu.class && type == ClickType.QUICK_MOVE
            && slot >= 10 && slot < menu.f_38839_.size()
            && menu.m_38853_(slot).f_40218_ == player.m_150109_()) return true;
        int last = menu instanceof InventoryMenu ? 4 : 9;
        if (slot < 0 || slot > last) return false;
        // A pre-existing input can still be recovered without creating a result or putting more in.
        if (slot > 0 && !menu.m_38853_(slot).m_7993_().m_41619_()
            && (type == ClickType.QUICK_MOVE || type == ClickType.PICKUP && menu.m_142621_().m_41619_())) return false;
        return true;
    }

    @SubscribeEvent
    public static void table(PlayerInteractEvent.RightClickBlock event) {
        if (active(event.getEntity()) && "minecraft:crafting_table".equals(String.valueOf(ForgeRegistries.BLOCKS.getKey(event.getLevel().m_8055_(event.getPos()).m_60734_())))) {
            event.setCanceled(true);
        }
    }
}
