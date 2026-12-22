package dev.shootermode.survival.pack;

import dev.shootermode.survival.device.FieldDeviceSlots;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Device transactions share the board's one-use menu revision. Never trust client item data. */
public final class DeviceTransfers {
    public static final int CURSOR = 1199;
    private static final ItemStack EMPTY = ItemStack.f_41583_;

    private DeviceTransfers() {}

    public static boolean device(int id) {
        return id == BoardMenu.ATLAS || id == BoardMenu.RADIO;
    }

    public static boolean accepts(int id, ItemStack item) {
        return device(id) && FieldDeviceSlots.kind(item) == id - BoardMenu.WORN;
    }

    record View(CompoundTag devices, ItemStack cursor, ItemStack hand) {
        static View capture(ServerPlayer player) {
            return new View(player.getPersistentData().m_128469_("ShooterFieldDevices").m_6426_(),
                player.f_36096_.m_142621_().m_41777_(), player.m_21206_().m_41777_());
        }

        boolean matches(ServerPlayer player) {
            return devices.equals(player.getPersistentData().m_128469_("ShooterFieldDevices"))
                && same(cursor, player.f_36096_.m_142621_()) && same(hand, player.m_21206_());
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a.m_41613_() == b.m_41613_() && ItemStack.m_150942_(a, b);
    }

    static boolean move(ServerPlayer player, BoardMenu board, View view, ItemStack pack,
                        int from, int to, boolean rotate) {
        if (!view.matches(player)) return false;
        boolean deposit = device(to);
        int id = deposit ? to : from;
        int other = deposit ? from : to;
        int kind = id - BoardMenu.WORN;
        CompoundTag data = player.getPersistentData();
        ItemStack stored = FieldDeviceSlots.load(data, kind);
        if (device(other)) {
            if (from != to || !board.personal() || !view.cursor.m_41619_()
                    || (stored.m_41619_() && !accepts(id, view.hand))) return false;
            return FieldDeviceSlots.select(player.m_150109_(), data, kind);
        }
        if (deposit ? !stored.m_41619_() : !accepts(id, stored)) return false;
        if (other == CURSOR) {
            if (!deposit || !accepts(id, view.cursor)) return false;
            FieldDeviceSlots.put(data, kind, FieldGrid.copyTurn(view.cursor, false));
            player.f_36096_.m_142503_(EMPTY);
            return true;
        }
        if (!view.cursor.m_41619_()) return false;
        if (BoardMenu.pack(other)) {
            int rows = FieldPacks.capacity(pack) / 9;
            if (other >= 1000 + rows * 9 || (rows != 3 && rows != 4)) return false;
            ItemStack working = pack.m_41777_();
            PackGridSession session = PackGridSession.open(working, rows, () -> true, () -> {}, GridPackMenu::size).orElse(null);
            if (session == null) return false;
            Inventory temp = new Inventory(player);
            int cell = other - 1000;
            if (deposit) {
                if (!session.withdraw(temp, cell, 0) || !accepts(id, temp.m_8020_(0))) return false;
            } else {
                temp.m_6836_(0, stored.m_41777_());
                if (!session.deposit(temp, 0, cell % 9, cell / 9, rotate)) return false;
            }
            FieldDeviceSlots.put(data, kind, deposit ? FieldGrid.copyTurn(temp.m_8020_(0), false) : EMPTY);
            if (FieldPacks.startupSwap(player, pack, working)) return true;
            FieldDeviceSlots.put(data, kind, stored);
            return false;
        }

        if (!board.movable(other)) return false;
        Slot slot = player.f_36096_.m_38853_(other);
        ItemStack before = slot.m_7993_().m_41777_();
        if (deposit) {
            if (!accepts(id, before) || !slot.m_8010_(player)) return false;
        } else if (!BoardMenu.canPlace(player, board, other, stored, rotate, id)) {
            return false;
        }
        ItemStack after = deposit ? EMPTY : FieldGrid.copyTurn(stored, BoardMenu.grid(board.raw(other)) && rotate);
        boolean committed = false;
        try {
            slot.m_269060_(after.m_41777_());
            if (!same(after, slot.m_7993_())) return false;
            FieldDeviceSlots.put(data, kind, deposit ? FieldGrid.copyTurn(before, false) : EMPTY);
            committed = true;
            return true;
        } finally {
            if (!committed) {
                FieldDeviceSlots.put(data, kind, stored);
                if (!same(before, slot.m_7993_())) slot.m_269060_(before);
            }
        }
    }
}
