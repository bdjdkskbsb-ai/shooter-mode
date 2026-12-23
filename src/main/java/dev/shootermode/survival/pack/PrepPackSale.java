package dev.shootermode.survival.pack;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Ordinary in-game item sale: build a detached removal and atomically publish it with the account. */
public final class PrepPackSale {
    private static final String ROOT = "PlayerPersisted";
    private static final String WORN = "ShooterModeWornPack";

    private PrepPackSale() {}

    private static CompoundTag encoded(ItemStack stack) {
        return stack.m_41619_() ? new CompoundTag() : stack.m_41739_(new CompoundTag());
    }

    public static CompoundTag snapshot(ServerPlayer player) {
        return encoded(FieldPacks.startupCurrent(player));
    }

    private static PackGridSession openDetached(ItemStack pack) {
        int rows = FieldPacks.capacity(pack) / 9;
        if (rows != 3 && rows != 4) return null;
        return PackGridSession.open(pack, rows, () -> true, () -> {}, GridPackMenu::size).orElse(null);
    }

    public static Map<Integer, ItemStack> items(ServerPlayer player) {
        ItemStack copy = FieldPacks.startupCurrent(player).m_41777_();
        PackGridSession view = openDetached(copy);
        if (view == null || !view.saleReady()) return Map.of();
        LinkedHashMap<Integer, ItemStack> items = new LinkedHashMap<>();
        for (int i = 0; i < FieldPacks.capacity(copy); i++) {
            ItemStack stack = view.item(i);
            if (!stack.m_41619_()) items.put(i, stack);
        }
        return items;
    }

    public static Plan plan(ServerPlayer player, int index, ItemStack expected, int n) {
        ItemStack original = FieldPacks.startupCurrent(player);
        CompoundTag before = encoded(original);
        if (original.m_41619_() || index < 0 || index >= FieldPacks.capacity(original)) return null;
        ItemStack replacement = original.m_41777_();
        PackGridSession detached = openDetached(replacement);
        if (detached == null || !detached.saleReady() || n < 1 || n > expected.m_41613_()
                || !encoded(detached.item(index)).equals(encoded(expected))) return null;
        Map<Integer, CompoundTag> untouched = new LinkedHashMap<>();
        for (int i = 0; i < FieldPacks.capacity(original); i++) {
            if (i != index) untouched.put(i, encoded(detached.item(i)));
        }
        var layout = expected.m_41613_() == n
            ? detached.entries().stream().filter(entry -> !entry.id().equals(PackGridLayout.id(index))).toList()
            : java.util.List.copyOf(detached.entries());
        if (!detached.removeForSale(index, n)) return null;
        PackGridSession check = openDetached(replacement);
        if (check == null || !check.saleReady() || !layout.equals(check.entries())) return null;
        ItemStack remainder = n == expected.m_41613_() ? ItemStack.f_41583_
            : expected.m_255036_(expected.m_41613_() - n);
        if (!encoded(check.item(index)).equals(encoded(remainder))) return null;
        for (var entry : untouched.entrySet())
            if (!entry.getValue().equals(encoded(check.item(entry.getKey())))) return null;
        return new Plan(original, before, replacement);
    }

    public static boolean commit(ServerPlayer player, Plan plan, CompoundTag before, CompoundTag next) {
        FieldPacks.Worn worn = FieldPacks.state(player);
        CompoundTag current = player.getPersistentData().m_128469_(ROOT);
        if (plan == null || worn.worn != plan.original || !encoded(worn.worn).equals(plan.expected)
                || !before.equals(current) || !before.m_128469_(WORN).equals(plan.expected)) return false;
        CompoundTag candidate = next.m_6426_();
        candidate.m_128365_(WORN, encoded(plan.replacement));
        ItemStack old = worn.worn;
        boolean committed = false;
        try {
            worn.worn = plan.replacement;
            if (!before.equals(player.getPersistentData().m_128469_(ROOT))) return false;
            player.getPersistentData().m_128365_(ROOT, candidate);
            committed = candidate.equals(player.getPersistentData().m_128469_(ROOT));
            return committed;
        } catch (RuntimeException failure) {
            return false;
        } finally {
            if (!committed) {
                worn.worn = old;
                player.getPersistentData().m_128365_(ROOT, before.m_6426_());
            }
        }
    }

    public record Plan(ItemStack original, CompoundTag expected, ItemStack replacement) {}
}
