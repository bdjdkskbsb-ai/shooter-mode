package dev.shootermode.survival.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.shootermode.game.GameManager;
import dev.shootermode.game.PlayerData;
import dev.shootermode.net.Net;
import dev.shootermode.survival.FieldTrade;
import dev.shootermode.survival.SurvivalEvents;
import dev.shootermode.survival.device.FieldDeviceSlots;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;

public final class BoardTransfer {
    private static final AtomicLong NEXT = new AtomicLong();
    private static final Map<ServerPlayer, BoardTransfer.Ticket> tickets = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerPlayer, Long> frames = Collections.synchronizedMap(new WeakHashMap<>());
    private static final ItemStack EMPTY = ItemStack.f_41583_;

    private BoardTransfer() {
    }

    public static void register() {
    }

    private static boolean same(ItemStack itemStack, ItemStack itemStack1) {
        return itemStack.m_41619_() && itemStack1.m_41619_() || itemStack.m_41613_() == itemStack1.m_41613_() && ItemStack.m_150942_(itemStack, itemStack1);
    }

    private static PackGridSession open(ItemStack itemStack, int i) {
        return i != 3 && i != 4 ? null : PackGridSession.open(itemStack, i, () -> true, () -> {}, GridPackMenu::size).orElse(null);
    }

    private static void icon(JsonArray jsonArray, int i, int j, ItemStack itemStack, int k, int l, boolean bl) {
        if (!itemStack.m_41619_()) {
            ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
            if (resourceLocation != null) {
                JsonObject jsonObject = new JsonObject();
                jsonObject.addProperty("i", i);
                jsonObject.addProperty("p", j);
                jsonObject.addProperty("id", resourceLocation.toString());
                jsonObject.addProperty("n", itemStack.m_41613_());
                jsonObject.addProperty("w", k);
                jsonObject.addProperty("h", l);
                jsonObject.addProperty("r", bl);
                jsonArray.add(jsonObject);
            }
        }
    }

    public static void describe(ServerPlayer serverPlayer, JsonObject jsonObject) {
        describe(serverPlayer, jsonObject, FieldPacks.startupCurrent(serverPlayer));
    }

    static void describe(ServerPlayer serverPlayer, JsonObject jsonObject, ItemStack itemStack) {
        int i = FieldPacks.capacity(itemStack) / 9;
        PackGridSession packGridSession = open(itemStack, i);
        JsonArray jsonArray = new JsonArray();
        icon(jsonArray, 1100, 1100, itemStack, 1, 1, false);
        CompoundTag compoundTag = serverPlayer.getPersistentData().m_128469_("ShooterFieldDevices");
        ItemStack itemStack1 = serverPlayer.m_150109_().m_8020_(40);
        int j = FieldDeviceSlots.kind(itemStack1);

        for (int k = 1; k <= 2; k++) {
            ItemStack itemStack2 = ItemStack.m_41712_(compoundTag.m_128469_(k == 1 ? "Atlas" : "Radio"));
            if (FieldDeviceSlots.kind(itemStack2) != k) {
                itemStack2 = EMPTY;
            }

            icon(jsonArray, 1100 + k, 1100 + k, itemStack2, 1, 1, false);
        }

        if (packGridSession != null) {
            for (PackGridRules.Entry entry : packGridSession.entries()) {
                for (int l = 0; l < i * 9; l++) {
                    if (PackGridLayout.id(l).equals(entry.id())) {
                        icon(
                            jsonArray,
                            1000 + l,
                            1000 + entry.row() * 9 + entry.column(),
                            packGridSession.item(l),
                            entry.footprint().width(),
                            entry.footprint().height(),
                            entry.rotated()
                        );
                        break;
                    }
                }
            }
        }

        jsonObject.addProperty("active", j);
        jsonObject.addProperty("rows", packGridSession == null ? 0 : i);
        jsonObject.addProperty("blocked", i > 0 && packGridSession == null);
        jsonObject.add("items", jsonArray);
    }

    private static boolean match(ServerPlayer player) {
        PlayerData data = GameManager.data(player);
        return data != null && data.status == PlayerData.Status.ALIVE && GameManager.state != GameManager.State.ENDING;
    }

    private static void reply(ServerPlayer serverPlayer, long l, boolean bl) {
        boolean pvp = match(serverPlayer);
        AbstractContainerMenu abstractContainerMenu = serverPlayer.f_36096_;
        ItemStack itemStack = pvp ? EMPTY : FieldPacks.startupCurrent(serverPlayer);
        ItemStack[] itemStacks = new ItemStack[abstractContainerMenu.f_38839_.size()];

        for (int i = 0; i < itemStacks.length; i++) {
            itemStacks[i] = abstractContainerMenu.m_38853_(i).m_7993_().m_41777_();
        }

        BoardTransfer.Ticket ticket = new BoardTransfer.Ticket(
            NEXT.incrementAndGet(), l, new WeakReference<>(abstractContainerMenu), itemStack, itemStack.m_41777_(), itemStacks, pvp,
            pvp ? null : DeviceTransfers.View.capture(serverPlayer)
        );
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("rev", ticket.revision);
        jsonObject.addProperty("menu", abstractContainerMenu.f_38840_);
        if (pvp) {
            // No survival inventory, sale quote or device data crosses into a match.
            jsonObject.addProperty("active", 0);
            jsonObject.addProperty("rows", 0);
            jsonObject.addProperty("blocked", false);
            jsonObject.add("items", new JsonArray());
        } else {
            describe(serverPlayer, jsonObject);
            FieldTrade.describe(serverPlayer, jsonObject, ticket.revision);
        }
        jsonObject.addProperty("reject", bl);
        tickets.put(serverPlayer, ticket);
        Net.toPlayer(serverPlayer, "fieldBoard", jsonObject.toString());
    }

    public static boolean receive(ServerPlayer serverPlayer, String string, String string1) {
        if (!"fieldBoard".equals(string)) {
            return false;
        } else if (serverPlayer == null
            || !serverPlayer.m_6084_()
            || serverPlayer.m_213877_()
            || serverPlayer.f_8941_.m_9290_() != GameType.SURVIVAL
            || (!SurvivalEvents.activeIn(serverPlayer.m_284548_()) && !match(serverPlayer))
            || string1 == null
            || string1.length() > 80) {
            return true;
        } else if ("close".equals(string1)) {
            tickets.remove(serverPlayer);
            frames.remove(serverPlayer);
            FieldTrade.clear(serverPlayer);
            return true;
        } else {
            AbstractContainerMenu abstractContainerMenu = serverPlayer.f_36096_;
            if (abstractContainerMenu != null && abstractContainerMenu.m_6875_(serverPlayer)) {
                BoardMenu boardMenu = BoardMenu.inspect(serverPlayer, abstractContainerMenu);
                if (boardMenu == null) {
                    return true;
                } else {
                    long l = serverPlayer.m_284548_().m_46467_();
                    boolean bl = "view".equals(string1);
                    boolean bl1 = !bl && string1.matches("[0-9]{1,18} sell [0-9]{1,2} [1-9][0-9]{0,2}");
                    if (!bl && !bl1 && !string1.matches("[0-9]{1,18} [0-9]{1,4} [0-9]{1,4} [01]")) {
                        return true;
                    } else {
                        long m = frames.getOrDefault(serverPlayer, Long.MIN_VALUE);
                        if (bl && m == l) {
                            return true;
                        } else {
                            if (bl && boardMenu.personal() && !tickets.containsKey(serverPlayer)) FieldLoadout.arrange(serverPlayer, false);
                            frames.put(serverPlayer, l);
                            boolean bl2 = false;
                            if (!bl) {
                                String[] strings = string1.split(" ");
                                BoardTransfer.Ticket ticket = tickets.get(serverPlayer);
                                if (ticket == null || ticket.revision != Long.parseLong(strings[0])) {
                                    return true;
                                }

                                tickets.remove(serverPlayer);
                                bl2 = l < ticket.tick
                                    || l - ticket.tick > 600L
                                    || abstractContainerMenu != ticket.menu.get()
                                    || serverPlayer.m_6117_()
                                    || (!abstractContainerMenu.m_142621_().m_41619_()
                                        && (ticket.pvp || bl1 || !strings[1].equals(Integer.toString(DeviceTransfers.CURSOR))))
                                    || ticket.pvp != match(serverPlayer)
                                    || (ticket.pvp && bl1)
                                    || (!ticket.pvp && (FieldPacks.startupCurrent(serverPlayer) != ticket.pack
                                        || !same(ticket.pack, ticket.snapshot)))
                                    || (
                                        bl1
                                            ? !sell(serverPlayer, boardMenu, ticket, Integer.parseInt(strings[2]), Integer.parseInt(strings[3]))
                                            : !move(
                                                serverPlayer,
                                                boardMenu,
                                                ticket,
                                                Integer.parseInt(strings[1]),
                                                Integer.parseInt(strings[2]),
                                                strings[3].equals("1")
                                            )
                                    );
                                abstractContainerMenu.m_38946_();
                            }

                            reply(serverPlayer, l, bl2);
                            return true;
                        }
                    }
                }
            } else {
                return true;
            }
        }
    }

    private static boolean sell(ServerPlayer serverPlayer, BoardMenu boardMenu, BoardTransfer.Ticket ticket, int i, int j) {
        return boardMenu.personal()
            && i >= 9
            && i <= 44
            && checked(serverPlayer, boardMenu, ticket, i)
            && FieldTrade.sell(serverPlayer, boardMenu, ticket.revision, i, j, ticket.slots[i]);
    }

    private static boolean checked(ServerPlayer serverPlayer, BoardMenu boardMenu, BoardTransfer.Ticket ticket, int i) {
        if (BoardMenu.pack(i) || i == 1100) {
            return !ticket.pvp;
        } else if (boardMenu.movable(i) && i < ticket.slots.length) {
            Slot slot = serverPlayer.f_36096_.m_38853_(i);
            return slot.m_6659_() && same(slot.m_7993_(), ticket.slots[i]);
        } else {
            return false;
        }
    }

    private static boolean move(ServerPlayer serverPlayer, BoardMenu boardMenu, BoardTransfer.Ticket ticket, int i, int j, boolean bl) {
        if (DeviceTransfers.device(i) || DeviceTransfers.device(j)) {
            if (ticket.pvp) return false;
            if (!DeviceTransfers.device(i) && i != DeviceTransfers.CURSOR && !checked(serverPlayer, boardMenu, ticket, i)) return false;
            if (!DeviceTransfers.device(j) && !checked(serverPlayer, boardMenu, ticket, j)) return false;
            boolean moved = DeviceTransfers.move(serverPlayer, boardMenu, ticket.devices, ticket.pack, i, j, bl);
            FieldDeviceSlots.sync(serverPlayer);
            return moved;
        }
        if (checked(serverPlayer, boardMenu, ticket, i) && checked(serverPlayer, boardMenu, ticket, j)) {
            AbstractContainerMenu abstractContainerMenu = serverPlayer.f_36096_;
            Inventory inventory = serverPlayer.m_150109_();
            if (i != 1100 && j != 1100) {
                if (!BoardMenu.pack(i) && !BoardMenu.pack(j)) {
                    Slot slot1 = abstractContainerMenu.m_38853_(i);
                    Slot slot2 = abstractContainerMenu.m_38853_(j);
                    ItemStack itemStack3 = slot1.m_7993_();
                    if (!itemStack3.m_41619_() && slot1.m_8010_(serverPlayer)) {
                        int n = boardMenu.raw(j);
                        if (!slot2.m_7993_().m_41619_() && i != j) {
                            ItemStack itemStack5 = slot2.m_7993_();
                            if (FieldLoadout.accepts(n, itemStack3) && ItemStack.m_150942_(itemStack3, itemStack5) && slot2.m_5857_(itemStack3) && itemStack3.m_41741_() > 1) {
                                int o = Math.min(itemStack3.m_41613_(), slot2.m_5866_(itemStack3) - itemStack5.m_41613_());
                                return o <= 0
                                    ? false
                                    : transfer(slot1, itemStack3.m_255036_(itemStack3.m_41613_() - o), slot2, itemStack5.m_255036_(itemStack5.m_41613_() + o));
                            } else {
                                return false;
                            }
                        } else if (BoardMenu.canPlace(serverPlayer, boardMenu, j, itemStack3, bl, i) && (i != j || boardMenu.rotates(j))) {
                            ItemStack itemStack4 = FieldGrid.copyTurn(itemStack3, boardMenu.rotates(j) && bl);
                            return transfer(slot1, EMPTY, slot2, itemStack4);
                        } else {
                            return false;
                        }
                    } else {
                        return false;
                    }
                } else {
                    int m = FieldPacks.capacity(ticket.pack) / 9;
                    ItemStack itemStack2 = ticket.pack.m_41777_();
                    PackGridSession packGridSession = open(itemStack2, m);
                    if (packGridSession != null && (!BoardMenu.pack(j) || j < 1000 + m * 9)) {
                        int k = (j - 1000) % 9;
                        int l = (j - 1000) / 9;
                        if (BoardMenu.pack(i) && BoardMenu.pack(j)) {
                            return packGridSession.move(i - 1000, k, l, bl) && FieldPacks.startupSwap(serverPlayer, ticket.pack, itemStack2);
                        } else {
                            Inventory inventory1 = new Inventory(serverPlayer);
                            if (BoardMenu.pack(j)) {
                                Slot slot3 = abstractContainerMenu.m_38853_(i);
                                if (slot3.m_8010_(serverPlayer) && !slot3.m_7993_().m_41619_()) {
                                    inventory1.m_6836_(0, FieldGrid.copyTurn(slot3.m_7993_(), false));
                                    return packGridSession.deposit(inventory1, 0, k, l, bl) && swap(serverPlayer, ticket, slot3, itemStack2, EMPTY);
                                } else {
                                    return false;
                                }
                            } else if (!packGridSession.withdraw(inventory1, i - 1000, 0)) {
                                return false;
                            } else {
                                ItemStack itemStack1 = inventory1.m_8020_(0);
                                return !BoardMenu.canPlace(serverPlayer, boardMenu, j, itemStack1, bl, i)
                                    ? false
                                    : swap(
                                        serverPlayer,
                                        ticket,
                                        abstractContainerMenu.m_38853_(j),
                                        itemStack2,
                                        FieldGrid.copyTurn(itemStack1, boardMenu.rotates(j) && bl)
                                    );
                            }
                        }
                    } else {
                        return false;
                    }
                }
            } else if (boardMenu.personal() && i != j && !BoardMenu.pack(i) && !BoardMenu.pack(j)) {
                Slot slot = abstractContainerMenu.m_38853_(i == 1100 ? j : i);
                if (i != 1100) {
                    ItemStack itemStack = slot.m_7993_();
                    return ticket.pack.m_41619_()
                            && slot.m_8010_(serverPlayer)
                            && itemStack.m_41613_() == 1
                            && FieldPacks.capacity(itemStack) > 0
                            && open(itemStack, FieldPacks.capacity(itemStack) / 9) != null
                        ? swap(serverPlayer, ticket, slot, itemStack, EMPTY)
                        : false;
                } else {
                    return !ticket.pack.m_41619_() && BoardMenu.canPlace(serverPlayer, boardMenu, j, ticket.pack, bl, i)
                        ? swap(serverPlayer, ticket, slot, EMPTY, ticket.pack)
                        : false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private static boolean write(Slot slot, ItemStack itemStack) {
        slot.m_269060_(itemStack.m_41777_());
        return same(slot.m_7993_(), itemStack);
    }

    private static void restore(Slot slot, ItemStack itemStack) {
        if (!same(slot.m_7993_(), itemStack)) {
            try {
                write(slot, itemStack);
            } catch (RuntimeException runtimeException) {
                if (!same(slot.m_7993_(), itemStack)) {
                    throw runtimeException;
                }
            }

            if (!same(slot.m_7993_(), itemStack)) {
                throw new IllegalStateException("Storage refused inventory rollback");
            }
        }
    }

    static boolean transfer(Slot slot, ItemStack itemStack, Slot slot1, ItemStack itemStack1) {
        ItemStack itemStack2 = slot.m_7993_().m_41777_();
        ItemStack itemStack3 = slot1.m_7993_().m_41777_();
        boolean bl = false;

        boolean bl1;
        try {
            if (slot != slot1 && (!write(slot, itemStack) || !same(slot1.m_7993_(), itemStack3))) {
                return false;
            }

            if (!write(slot1, itemStack1) || slot != slot1 && !same(slot.m_7993_(), itemStack)) {
                return false;
            }

            bl = true;
            bl1 = true;
        } catch (RuntimeException runtimeException) {
            return false;
        } finally {
            if (!bl) {
                try {
                    restore(slot1, itemStack3);
                } finally {
                    if (slot != slot1) {
                        restore(slot, itemStack2);
                    }
                }
            }
        }

        return bl1;
    }

    private static boolean swap(ServerPlayer serverPlayer, BoardTransfer.Ticket ticket, Slot slot, ItemStack itemStack, ItemStack itemStack1) {
        if (FieldPacks.startupCurrent(serverPlayer) == ticket.pack && same(ticket.pack, ticket.snapshot)) {
            ItemStack itemStack2 = slot.m_7993_().m_41777_();
            boolean committed = false;
            try {
                committed = write(slot, itemStack1)
                    && FieldPacks.startupCurrent(serverPlayer) == ticket.pack
                    && same(ticket.pack, ticket.snapshot)
                    && FieldPacks.startupSwap(serverPlayer, ticket.pack, itemStack);
                return committed;
            } catch (RuntimeException failure) {
                return false;
            } finally {
                // Both the slot and the worn pack must commit together.
                if (!committed) restore(slot, itemStack2);
            }
        } else {
            return false;
        }
    }

    private record Ticket(long revision, long tick, WeakReference<AbstractContainerMenu> menu, ItemStack pack, ItemStack snapshot, ItemStack[] slots, boolean pvp, DeviceTransfers.View devices) {
    }
}
