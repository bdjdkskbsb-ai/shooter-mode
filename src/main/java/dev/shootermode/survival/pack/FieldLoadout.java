package dev.shootermode.survival.pack;

import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.registries.ForgeRegistries;

/** Inventory indices, never menu slot ids. No duplicate storage or dependency on client classes. */
public final class FieldLoadout {
    public static final int WEAPONS = 3;
    public static final int POCKETS = 6;
    private static final String SBW = "com.atsuishio.superbwarfare.item.gun.";
    private static final Set<String> SUPPLIES = Set.of(
        "superbwarfare:armor_plate", "superbwarfare:armor_plate_infinite",
        "superbwarfare:medical_kit", "caps_awim_tactical_gear_rework:bandage",
        "superbwarfare:hand_grenade", "superbwarfare:rgo_grenade",
        "superbwarfare:m18_smoke_grenade", "superbwarfare:stun_grenade",
        "superbwarfare:flashbang", "superbwarfare:molotov"
    );

    // Resolve the optional mod by inheritance once per class. Add-ons may subclass a concrete SBW item.
    private static final ClassValue<Profile> PROFILES = new ClassValue<>() {
        @Override protected Profile computeValue(Class<?> type) {
            Profile profile = Profile.STANDARD;
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                if (c.getName().equals(SBW + "GunItem")) return profile;
                String pkg = c.getPackageName();
                if (pkg.equals(SBW + "handgun") || c.getName().equals(SBW + "special.TaserItem")) {
                    profile = Profile.SHORT;
                } else if (pkg.equals(SBW + "smg") || c.getName().equals(SBW + "launcher.M79Item")) {
                    profile = Profile.COMPACT;
                } else if (pkg.equals(SBW + "sniper") || pkg.equals(SBW + "machinegun")
                        || pkg.equals(SBW + "launcher")) {
                    profile = Profile.LONG;
                }
            }
            return Profile.OTHER;
        }
    };

    private enum Profile {
        OTHER(1, 1), SHORT(2, 1), COMPACT(3, 1), STANDARD(4, 2), LONG(5, 2);
        final PackGridRules.Size size;
        Profile(int w, int h) { size = new PackGridRules.Size(w, h); }
    }

    private FieldLoadout() {}

    static PackGridRules.Size gunSize(ItemStack stack) {
        return PROFILES.get(stack.m_41720_().getClass()).size;
    }

    public static boolean gun(ItemStack stack) {
        return !stack.m_41619_() && PROFILES.get(stack.m_41720_().getClass()) != Profile.OTHER;
    }

    public static boolean weapon(ItemStack stack) {
        if (stack.m_41619_()) return false;
        var item = stack.m_41720_();
        return gun(stack) || item instanceof SwordItem || item instanceof TridentItem
            || item instanceof BowItem || item instanceof CrossbowItem;
    }

    public static boolean supply(ItemStack stack) {
        if (stack.m_41619_()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        return id != null && SUPPLIES.contains(id.toString());
    }

    public static boolean pocket(int raw) {
        return raw >= WEAPONS && raw < WEAPONS + POCKETS;
    }

    /** Existing mismatches can always be taken out. Only validate the destination of a new placement. */
    public static boolean accepts(int raw, ItemStack stack) {
        if (dev.shootermode.survival.SealedRecoveryBackpack.is(stack)) return BoardMenu.grid(raw);
        if (raw < 0 || raw >= WEAPONS + POCKETS || stack.m_41619_()) return true;
        // Pockets are physical single cells, not a medical/ammunition whitelist.
        // Keep supply() solely for preferential auto-arrangement of old kits.
        if (pocket(raw)) return FieldGrid.width(stack, false) == 1 && FieldGrid.height(stack, false) == 1;
        if (raw == 2) return weapon(stack) && !supply(stack) && (!gun(stack) || gunSize(stack).width() <= 2);
        return weapon(stack);
    }

    /** Legacy ordinary stack in the reserved third cell, not a valid new placement. */
    public static boolean ordinaryThirdMismatch(ItemStack stack) {
        return !stack.m_41619_() && !weapon(stack);
    }

    /** At an authorized Survival inventory boundary, try a visible legal empty cell.
     * A full inventory preserves the legacy stack in its original removable cell. */
    public static void normalizeOrdinaryThird(ServerPlayer player) {
        if(player.f_8941_.m_9290_()!=GameType.SURVIVAL) return;
        var menu=BoardMenu.inspect(player,player.f_36096_);
        if(menu==null || !menu.personal() || !player.f_36096_.m_142621_().m_41619_() || player.m_6117_()) return;
        ItemStack item=player.m_150109_().m_8020_(2);
        if(!ordinaryThirdMismatch(item)) return;
        // Prefer normal pocket cells only if this exact stack fits, then the ordinary grid.
        for(int dst=3;dst<36;dst++) {
            if(!accepts(dst,item)) continue;
            if(place(player,menu,2,dst,false) || BoardMenu.grid(dst) && place(player,menu,2,dst,true)) {
                player.f_36096_.m_38946_();
                return;
            }
        }
        player.m_5661_(Component.m_237115_("gui.shootermode.reserved.recovery"),true);
    }

    /** Reconcile issued kits and legacy hotbar contents only at an inventory boundary.
     * Never replace an occupied slot. If there is no room, retain the original removable stack. */
    public static void arrange(ServerPlayer player, boolean issuedKit) {
        var menu = BoardMenu.inspect(player, player.f_36096_);
        if (menu == null || !menu.personal() || !player.f_36096_.m_142621_().m_41619_() || player.m_6117_()) return;
        normalizeOrdinaryThird(player);
        var inventory = player.m_150109_();
        boolean changed = false;
        for (int raw = 0; raw < WEAPONS + POCKETS; raw++) {
            ItemStack item = inventory.m_8020_(raw);
            if (item.m_41619_() || accepts(raw, item) || raw==2 && ordinaryThirdMismatch(item)) continue;
            int start = supply(item) ? WEAPONS : weapon(item) ? 0 : WEAPONS + POCKETS;
            for (int dst = start; dst < 36; dst++) {
                if (dst < 9 && !accepts(dst, item)) continue;
                if (place(player, menu, raw, dst, false) || BoardMenu.grid(dst) && place(player, menu, raw, dst, true)) {
                    changed = true;
                    break;
                }
            }
        }
        // Alpha77 class kits may leave gaps previously used for ammunition. Preserve user positions on reopen.
        if (issuedKit) {
            for (int raw = WEAPONS + 1; raw < WEAPONS + POCKETS; raw++) {
                if (!supply(inventory.m_8020_(raw))) continue;
                for (int dst = WEAPONS; dst < raw; dst++) {
                    if (place(player, menu, raw, dst, false)) {
                        changed = true;
                        break;
                    }
                }
            }
        }
        if (changed) player.f_36096_.m_38946_();
    }

    private static boolean place(ServerPlayer player, BoardMenu menu, int raw, int dst, boolean rotated) {
        var inv = player.m_150109_();
        if (!inv.m_8020_(dst).m_41619_()) return false;
        int from = menu.slot(raw), to = menu.slot(dst);
        var source = player.f_36096_.m_38853_(from);
        var stack = source.m_7993_();
        if (stack.m_41619_() || !source.m_6659_() || !source.m_8010_(player)
                || !BoardMenu.canPlace(player, menu, to, stack, rotated, from)) return false;
        return BoardTransfer.transfer(source, ItemStack.f_41583_, player.f_36096_.m_38853_(to),
            FieldGrid.copyTurn(stack, rotated));
    }
}
