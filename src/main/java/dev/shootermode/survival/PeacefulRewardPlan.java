package dev.shootermode.survival;

import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.data.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A local server-thread plan for ordinary task rewards; no account or world-drop operations. */
public final class PeacefulRewardPlan {
    private static final int MAIN = 36;
    private static final int GRID_START = 9;
    private final ServerPlayer player;
    private final ItemStack[] before = new ItemStack[MAIN];
    private final Inventory staged;
    private final List<ItemStack> submitted = new ArrayList<>();
    private boolean used;

    private PeacefulRewardPlan(ServerPlayer player) {
        this.player = player;
        staged = new Inventory(player);
        for (int i = 0; i < MAIN; i++) {
            before[i] = player.m_150109_().m_8020_(i).m_41777_();
            staged.m_6836_(i, before[i].m_41777_());
        }
    }

    public static boolean allowed(ServerPlayer player) {
        return FieldIncome.allowed(player) && !player.m_6117_()
            && player.f_36096_ == player.f_36095_ && player.f_36095_.m_142621_().m_41619_();
    }

    public static PeacefulRewardPlan prepare(ServerPlayer player, Item required, int count, List<ItemStack> rewards) {
        if (!allowed(player) || count < 0 || count > 64 || count > 0 && required == null
            || Settings.bannedItems.contains("shootermode:banknote")
            || rewards == null || rewards.isEmpty()) return null;
        PeacefulRewardPlan plan = new PeacefulRewardPlan(player);
        int remaining = count;
        for (int i = 0; i < MAIN && remaining > 0; i++) {
            ItemStack stack = plan.staged.m_8020_(i);
            if (!stack.m_150930_(required) || stack.m_41619_() || !plan.owned(i, ItemStack.f_41583_)) continue;
            int take = Math.min(remaining, stack.m_41613_());
            ItemStack rest = stack.m_255036_(stack.m_41613_() - take);
            ItemStack removed = stack.m_255036_(take);
            if (!plan.owned(i, rest) || !sameOne(stack, removed) || !rest.m_41619_() && !sameOne(stack, rest)) continue;
            plan.submitted.add(removed);
            plan.staged.m_6836_(i, rest);
            remaining -= take;
        }
        if (remaining != 0) return null;
        for (ItemStack reward : rewards) {
            if (reward.m_41619_() || !plan.place(reward)) return null;
        }
        if (!plan.place(CurrencyItems.notes(FieldIncome.PAY))) return null;
        return plan;
    }

    public List<ItemStack> submitted() {
        return submitted.stream().map(ItemStack::m_41777_).toList();
    }

    private boolean owned(int raw, ItemStack stack) {
        Slot slot = PersonalStock.owned(player, raw);
        return slot != null && slot.m_8010_(player)
            && (stack.m_41619_() || slot.m_5857_(stack) && stack.m_41613_() <= slot.m_5866_(stack));
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return PersonalStock.write(a).equals(PersonalStock.write(b));
    }

    private static boolean sameOne(ItemStack a, ItemStack b) {
        return !a.m_41619_() && !b.m_41619_() && ItemStack.m_150942_(a, b)
            && same(a.m_255036_(1), b.m_255036_(1));
    }

    private boolean place(ItemStack reward) {
        int left = reward.m_41613_();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int raw = GRID_START; raw < MAIN && left > 0; raw++) {
                ItemStack stack = staged.m_8020_(raw);
                if (pass == 0 ? !sameOne(stack, reward) : !stack.m_41619_()) continue;
                Slot slot = PersonalStock.owned(player, raw);
                if (slot == null) continue;
                int current = stack.m_41619_() ? 0 : stack.m_41613_();
                int insert = Math.min(left, Math.min(reward.m_41741_(), slot.m_5866_(reward)) - current);
                if (insert <= 0) continue;
                ItemStack after = (stack.m_41619_() ? reward : stack).m_255036_(current + insert);
                if (!sameOne(reward, after) || !owned(raw, after) || !FieldGrid.fits(staged, after, raw, FieldGrid.turned(after), raw)) continue;
                staged.m_6836_(raw, after);
                left -= insert;
            }
        }
        return left == 0;
    }

    /** The caller's finalizer must perform its own state rollback if it fails. It runs only
     * after the complete planned inventory has been written and verified. */
    public boolean commit(BooleanSupplier finish) {
        if (used || !allowed(player)) return false;
        used = true;
        Inventory actual = player.m_150109_();
        for (int i = 0; i < MAIN; i++) {
            if (!same(actual.m_8020_(i), before[i])) return false;
            if (!same(staged.m_8020_(i), before[i]) && !owned(i, staged.m_8020_(i))) return false;
        }
        boolean committed = false;
        try {
            for (int i = 0; i < MAIN; i++) {
                if (!same(staged.m_8020_(i), before[i])) actual.m_6836_(i, staged.m_8020_(i).m_41777_());
            }
            for (int i = 0; i < MAIN; i++) if (!same(actual.m_8020_(i), staged.m_8020_(i))) return false;
            committed = finish.getAsBoolean();
            return committed;
        } catch (RuntimeException ex) {
            return false;
        } finally {
            if (!committed) for (int i = 0; i < MAIN; i++) {
                if (!same(actual.m_8020_(i), before[i])) actual.m_6836_(i, before[i].m_41777_());
            }
            actual.m_6596_();
            player.f_36095_.m_38946_();
        }
    }
}
