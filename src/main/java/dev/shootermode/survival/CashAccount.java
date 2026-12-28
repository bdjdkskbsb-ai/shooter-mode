package dev.shootermode.survival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.survival.pack.FieldGrid;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Server-side cash quotes and settlement for preparation. */
final class CashAccount {
    private static final String STALE = "Данные изменились. Обновите счёт.";
    private static final String INVALID = "Некорректная сумма или операция.";
    private static final String FULL = "Недостаточно места в доступном инвентаре.";
    private static final int MAIN = 36;
    private static final int GRID_START = 9;

    private CashAccount() {}

    static void describe(ServerPlayer player, boolean economyEnabled, JsonObject result) {
        result.addProperty("cashTotal", total(player));
        int maxNotes = (MAIN - GRID_START) * CurrencyItems.STACK;
        int capacity = economyEnabled && personal(player) ? maxNotes - place(player, maxNotes).remaining() : 0;
        result.addProperty("cashWithdrawCapacity", capacity);
    }

    private static boolean owned(ServerPlayer player, int raw, ItemStack replacement) {
        Slot slot = PersonalStock.owned(player, raw);
        return slot != null && slot.m_8010_(player)
            && (replacement.m_41619_() || slot.m_5857_(replacement) && replacement.m_41613_() <= slot.m_5866_(replacement));
    }

    private static int total(ServerPlayer player) {
        int count = 0;
        Inventory inventory = player.m_150109_();
        for (int i = 0; i < MAIN; i++) {
            ItemStack stack = inventory.m_8020_(i);
            if (CurrencyItems.exact(stack) && owned(player, i, ItemStack.f_41583_)) count += stack.m_41613_();
        }
        return count;
    }

    private static int amount(JsonElement element) {
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) return -1;
        String s = element.getAsString();
        return s.length() <= 5 && s.matches("[1-9][0-9]{0,4}") ? Integer.parseInt(s) : -1;
    }

    private static boolean personal(ServerPlayer player) {
        return player != null && player.m_6084_() && !player.m_213877_() && !player.m_6117_()
            && player.f_8941_.m_9290_() == GameType.SURVIVAL
            && player.f_36096_ == player.f_36095_ && player.f_36095_.m_142621_().m_41619_();
    }

    private static boolean stateAllows(ServerPlayer player) {
        return personal(player) && SurvivalLaunch.economyProblem(player) == null;
    }

    static String exchange(ServerPlayer player, JsonObject operation, CompoundTag persisted, PersonalStock.Snapshot snapshot) {
        if (!stateAllows(player)) return "Обмен наличных доступен только в подготовке перед вылазкой.";
        if (operation == null || operation.size() != 2 || snapshot == null) return INVALID;
        JsonElement op = operation.get("op");
        int n = amount(operation.get("n"));
        if (op == null || !op.isJsonPrimitive() || !op.getAsJsonPrimitive().isString() || n < 1) return INVALID;
        String action = op.getAsString();
        if (!"deposit".equals(action) && !"withdraw".equals(action)) return INVALID;
        CompoundTag root = player.getPersistentData();
        CompoundTag before = persisted.m_6426_();
        if (!root.m_128469_(PersonalStock.ROOT).equals(before) || !snapshot.equals(PersonalStock.snapshot(player, before))) return STALE;
        int balance = SupplyAccount.balance(before);
        Plan plan;
        long next;
        if ("deposit".equals(action)) {
            next = (long) balance + n;
            if (next > FieldIncome.MAX) return "Достигнут лимит счёта.";
            if (n > total(player)) return "Недостаточно наличных в доступном инвентаре.";
            plan = take(player, n);
            if (plan.remaining != 0) return STALE;
        } else {
            next = (long) balance - n;
            if (next < 0L) return "Недостаточно денег на счёте.";
            plan = place(player, n);
            if (plan.remaining != 0) return FULL;
        }
        CompoundTag after = before.m_6426_();
        after.m_128405_(SupplyAccount.CREDIT, (int)next);
        if (!stateAllows(player) || !snapshot.equals(PersonalStock.snapshot(player, before))
                || !root.m_128469_(PersonalStock.ROOT).equals(before)) return STALE;
        return commit(player, plan, before, after) ? "" : STALE;
    }

    private record Plan(Map<Integer, ItemStack> expected, Map<Integer, ItemStack> replacement, int remaining) {}

    private static void stage(Inventory simulated, Inventory actual, Map<Integer, ItemStack> expected,
                              Map<Integer, ItemStack> replacement, int raw, ItemStack item) {
        expected.putIfAbsent(raw, actual.m_8020_(raw).m_41777_());
        replacement.put(raw, item.m_41777_());
        simulated.m_6836_(raw, item.m_41777_());
    }

    private static Inventory simulate(ServerPlayer player) {
        Inventory simulated = new Inventory(player);
        for (int i = 0; i < MAIN; i++) simulated.m_6836_(i, player.m_150109_().m_8020_(i).m_41777_());
        return simulated;
    }

    private static Plan take(ServerPlayer player, int requested) {
        Inventory actual = player.m_150109_(), simulated = simulate(player);
        Map<Integer, ItemStack> expected = new LinkedHashMap<>(), replacement = new LinkedHashMap<>();
        int left = requested;
        for (int raw = 0; raw < MAIN && left > 0; raw++) {
            ItemStack stack = simulated.m_8020_(raw);
            if (!CurrencyItems.exact(stack) || !owned(player, raw, ItemStack.f_41583_)) continue;
            int n = Math.min(left, stack.m_41613_());
            int remainder = stack.m_41613_() - n;
            ItemStack after = remainder == 0 ? ItemStack.f_41583_ : CurrencyItems.notes(remainder);
            if (!owned(player, raw, after)) continue;
            stage(simulated, actual, expected, replacement, raw, after);
            left -= n;
        }
        return new Plan(expected, replacement, left);
    }

    /** Only legal free grid cells and compatible ordinary note stacks; never overwrite a covered cell. */
    private static Plan place(ServerPlayer player, int requested) {
        Inventory actual = player.m_150109_(), simulated = simulate(player);
        Map<Integer, ItemStack> expected = new LinkedHashMap<>(), replacement = new LinkedHashMap<>();
        int left = requested;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int raw = GRID_START; raw < MAIN && left > 0; raw++) {
                ItemStack stack = simulated.m_8020_(raw);
                if (pass == 0 ? !CurrencyItems.exact(stack) : !stack.m_41619_()) continue;
                int count = stack.m_41619_() ? 0 : stack.m_41613_();
                Slot slot = PersonalStock.owned(player, raw);
                if (slot == null) continue;
                int n = Math.min(left, Math.min(CurrencyItems.STACK, slot.m_5866_(CurrencyItems.notes(1))) - count);
                if (n <= 0) continue;
                ItemStack after = CurrencyItems.notes(count + n);
                if (!owned(player, raw, after) || !FieldGrid.fits(simulated, after, raw, false, raw)) continue;
                stage(simulated, actual, expected, replacement, raw, after);
                left -= n;
            }
        }
        return new Plan(expected, replacement, left);
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return PersonalStock.write(a).equals(PersonalStock.write(b));
    }

    /** Both the pocket inventory and account are saved as part of this player's normal save. */
    private static boolean commit(ServerPlayer player, Plan plan, CompoundTag before, CompoundTag after) {
        if (plan.expected.isEmpty()) return false;
        Inventory inventory = player.m_150109_();
        CompoundTag root = player.getPersistentData();
        boolean rootExisted = root.m_128441_(PersonalStock.ROOT);
        for (Map.Entry<Integer, ItemStack> entry : plan.expected.entrySet()) {
            int raw = entry.getKey();
            if (!same(inventory.m_8020_(raw), entry.getValue()) || !owned(player, raw, plan.replacement.get(raw))) return false;
        }
        boolean complete = false, wroteWallet = false;
        try {
            plan.replacement.forEach((raw, stack) -> inventory.m_6836_(raw, stack.m_41777_()));
            for (Map.Entry<Integer, ItemStack> entry : plan.replacement.entrySet()) {
                if (!same(inventory.m_8020_(entry.getKey()), entry.getValue())) return false;
            }
            if (before != null) {
                if (!root.m_128469_(PersonalStock.ROOT).equals(before)) return false;
                wroteWallet = true;
                root.m_128365_(PersonalStock.ROOT, after);
                if (!root.m_128469_(PersonalStock.ROOT).equals(after)) return false;
            }
            complete = true;
            return true;
        } catch (RuntimeException ex) {
            return false;
        } finally {
            if (!complete) {
                plan.expected.forEach((raw, stack) -> inventory.m_6836_(raw, stack.m_41777_()));
                if (wroteWallet) {
                    if (rootExisted) root.m_128365_(PersonalStock.ROOT, before);
                    else root.m_128473_(PersonalStock.ROOT);
                }
            }
            inventory.m_6596_();
            player.f_36095_.m_38946_();
        }
    }

    /** Ordinary game quest prize, never writes the account. Any remainder is a normal world item. */
    static void grant(ServerPlayer player, int amount) {
        if (amount < 1 || amount > CurrencyItems.STACK) throw new IllegalArgumentException("Invalid note reward");
        Plan plan = personal(player) ? place(player, amount) : new Plan(Map.of(), Map.of(), amount);
        int remainder = plan.expected.isEmpty() || !commit(player, plan, null, null) ? amount : plan.remaining;
        if (remainder > 0) player.m_36176_(CurrencyItems.notes(remainder), false);
    }
}
