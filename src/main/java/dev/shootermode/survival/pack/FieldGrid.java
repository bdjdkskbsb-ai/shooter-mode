package dev.shootermode.survival.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.survival.SurvivalEvents;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.IntFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

public final class FieldGrid {
    private static final String TURN = "ShooterModeFieldTurnV1";
    private static final int FIRST = 9;
    private static final int END = 36;
    private static final int[] BASE = new int[]{9, 13, 21};
    private static final int[] COLS = new int[]{4, 4, 5};
    private static final int[] ROWS = new int[]{1, 2, 3};

    private FieldGrid() {
    }

    private static int group(int i) {
        return i >= 9 && i < 36 ? (i < 13 ? 0 : (i < 21 ? 1 : 2)) : -1;
    }

    private static int shape(ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41741_() == 1) {
            PackGridRules.Size size = GridPackMenu.size(itemStack);
            return size.width() << 4 | size.height();
        } else {
            return 17;
        }
    }

    public static int width(ItemStack itemStack, boolean bl) {
        int i = shape(itemStack);
        return bl ? i & 15 : i >> 4;
    }

    public static int height(ItemStack itemStack, boolean bl) {
        int i = shape(itemStack);
        return bl ? i >> 4 : i & 15;
    }

    public static boolean rotated(Inventory inventory, int i) {
        return group(i) >= 0 && turned(inventory.m_8020_(i));
    }

    public static boolean turned(ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41741_() == 1) {
            CompoundTag compoundTag = itemStack.m_41783_();
            return compoundTag != null && compoundTag.m_128471_("ShooterModeFieldTurnV1");
        } else {
            return false;
        }
    }

    public static ItemStack copyTurn(ItemStack itemStack, boolean bl) {
        ItemStack itemStack1 = itemStack.m_41777_();
        if (bl && width(itemStack, false) != height(itemStack, false)) {
            itemStack1.m_41784_().m_128379_("ShooterModeFieldTurnV1", true);
        } else {
            CompoundTag compoundTag = itemStack1.m_41783_();
            if (compoundTag != null && compoundTag.m_128425_("ShooterModeFieldTurnV1", 1)) {
                compoundTag.m_128473_("ShooterModeFieldTurnV1");
                if (compoundTag.m_128456_()) {
                    itemStack1.m_41751_(null);
                }
            }
        }

        return itemStack1;
    }

    private static int rectangle(int i, int j, int k) {
        int l = group(i);
        if (l < 0) {
            return 0;
        } else {
            int m = i - BASE[l];
            int n = m % COLS[l];
            int o = m / COLS[l];
            if (n + j <= COLS[l] && o + k <= ROWS[l]) {
                int p = 0;

                for (int q = 0; q < k; q++) {
                    p |= (1 << j) - 1 << i - 9 + q * COLS[l];
                }

                return p;
            } else {
                return 0;
            }
        }
    }

    private static FieldGrid.Layout layout(IntFunction<ItemStack> intFunction, int i) {
        int j = 0;
        int k = 0;
        int[] l = new int[27];

        for (int m = 9; m < 36; m++) {
            if (m != i && !((ItemStack)intFunction.apply(m)).m_41619_()) {
                j |= 1 << m - 9;
            }
        }

        for (int p = 9; p < 36; p++) {
            int n = 1 << p - 9;
            if ((j & n) != 0) {
                ItemStack itemStack = (ItemStack)intFunction.apply(p);
                boolean bl = turned(itemStack);
                int o = rectangle(p, width(itemStack, bl), height(itemStack, bl));
                l[p - 9] = o != 0 && (o & (j ^ n | k)) == 0 ? o : n;
                k |= l[p - 9];
            }
        }

        return new FieldGrid.Layout(l);
    }

    public static int owner(Inventory inventory, int i) {
        if (group(i) < 0) {
            return -1;
        } else {
            int j = 1 << i - 9;
            FieldGrid.Layout layout = layout(inventory::m_8020_, -1);

            for (int k = 0; k < layout.masks.length; k++) {
                if ((j & layout.masks[k]) != 0) {
                    return k + 9;
                }
            }

            return -1;
        }
    }

    public static boolean isOverflow(Inventory inventory, int i) {
        if (group(i) >= 0 && !inventory.m_8020_(i).m_41619_()) {
            ItemStack itemStack = inventory.m_8020_(i);
            boolean bl = turned(itemStack);
            return Integer.bitCount(layout(inventory::m_8020_, -1).masks[i - 9]) != width(itemStack, bl) * height(itemStack, bl);
        } else {
            return false;
        }
    }

    public static boolean fits(Inventory inventory, ItemStack itemStack, int i, boolean bl, int j) {
        return fits(inventory::m_8020_, itemStack, i, bl, j);
    }

    private static boolean fits(IntFunction<ItemStack> intFunction, ItemStack itemStack, int i, boolean bl, int j) {
        if (group(i) >= 0 && !itemStack.m_41619_()) {
            int k = rectangle(i, width(itemStack, bl), height(itemStack, bl));
            if (k == 0) {
                return false;
            } else {
                FieldGrid.Layout layout = layout(intFunction, j);

                for (int l : layout.masks) {
                    if ((k & l) != 0) {
                        return false;
                    }
                }

                return true;
            }
        } else {
            return false;
        }
    }

    public static Entry<Integer, ItemStack> stage(Inventory inventory, Map<Integer, ItemStack> map, ItemStack itemStack, int i, int j) {
        if (group(i) >= 0 && j > i && group(j - 1) == group(i)) {
            IntFunction intFunction = l -> map.containsKey(l) ? (ItemStack)map.get(l) : inventory.m_8020_(l);

            for (int k = i; k < j; k++) {
                if (fits(intFunction, itemStack, k, false, -1)) {
                    return Map.entry(k, copyTurn(itemStack, false));
                }

                if (fits(intFunction, itemStack, k, true, -1)) {
                    return Map.entry(k, copyTurn(itemStack, true));
                }
            }

            return null;
        } else {
            return null;
        }
    }

    public static boolean stageExact(Inventory inventory, Map<Integer, ItemStack> map, ItemStack itemStack, int i) {
        return fits(j -> map.containsKey(j) ? (ItemStack)map.get(j) : inventory.m_8020_(j), itemStack, i, turned(itemStack), -1);
    }

    /** Guard only already carried sealed recovery bags. Ordinary layouts without
     * a seal keep the existing vanilla/native behavior. */
    public static boolean preservesSeals(Inventory inv, int dst, ItemStack incoming) {
        if (!BoardMenu.grid(dst) || !hasSeal(inv)) return true;
        Layout before=layout(inv::m_8020_,-1);
        Layout after=layout(i-> i==dst?incoming:inv.m_8020_(i),-1);
        for(int raw=9;raw<36;raw++) {
            if (raw==dst || !dev.shootermode.survival.SealedRecoveryBackpack.is(inv.m_8020_(raw))) continue;
            if (Integer.bitCount(after.masks[raw-9])<Integer.bitCount(before.masks[raw-9])) return false;
        }
        return true;
    }

    public static boolean hasSeal(Inventory inv) {
        for (int i=0;i<41;i++) if (dev.shootermode.survival.SealedRecoveryBackpack.is(inv.m_8020_(i))) return true;
        return false;
    }

    public static int firstVacancyPreservingSeal(Inventory inv,ItemStack incoming) {
        if(!hasSeal(inv))return inv.m_36062_();
        for(int i=0;i<36;i++)if(inv.m_8020_(i).m_41619_() && preservesSeals(inv,i,incoming))return i;
        return -1;
    }

    /** A vanilla automatic insertion can merge a stack before placing the
     * remainder into its first physical empty slot. In the exceptional case that
     * this could compress a seal, refuse rather than silently overlap. */
    public static boolean safeNativeAdd(Inventory inv,int explicit,ItemStack incoming) {
        if (!hasSeal(inv) || incoming.m_41619_()) return true;
        if(explicit>=0) return explicit<41
            && !dev.shootermode.survival.SealedRecoveryBackpack.is(inv.m_8020_(explicit))
            && preservesSeals(inv,explicit,incoming);
        int count=incoming.m_41613_();
        if(count>incoming.m_41741_()) return false;
        int merge=inv.m_36050_(incoming);
        if(!incoming.m_41768_() && merge>=0) {
            ItemStack existing=inv.m_8020_(merge);
            if (Math.min(existing.m_41741_(),inv.m_6893_())-existing.m_41613_()>=count) return true;
        }
        int dst=inv.m_36062_();
        return dst<0 || preservesSeals(inv,dst,incoming);
    }

    /** A first vacant physical cell may be covered; use a later suitable
     * vacant anchor when the entire incoming ordinary stack fits. Explicit
     * slot insertions are never redirected, and recursion is only one step
     * to a prevalidated different explicit slot. */
    public static boolean redirectNativeAdd(Inventory inv,int explicit,ItemStack incoming) {
        if(explicit>=0 || incoming.m_41619_()
                || incoming.m_41613_()>Math.min(inv.m_6893_(),incoming.m_41741_()))return false;
        for(int raw=0;raw<36;raw++) {
            if(inv.m_8020_(raw).m_41619_() && preservesSeals(inv,raw,incoming))
                return inv.m_36040_(raw,incoming);
        }
        return false;
    }

    /** For returning an existing cursor item or other native insertion, only
     * one independently valid empty 2x2 personal anchor can receive a seal. */
    public static boolean insertNativeSeal(Inventory inv,int explicit,ItemStack incoming) {
        if (!dev.shootermode.survival.SealedRecoveryBackpack.validTransport(incoming)) return false;
        for (int i=0;i<41;i++) if (inv.m_8020_(i)==incoming) return false;
        for(int raw=9;raw<36;raw++) {
            if(explicit>=0 && explicit!=raw) continue;
            ItemStack previous=inv.m_8020_(raw);
            if(!previous.m_41619_() || !stageExact(inv,Map.of(),incoming,raw)) continue;
            ItemStack copy=incoming.m_41777_();
            CompoundTag exact=incoming.m_41739_(new CompoundTag());
            boolean consumed=false;
            try {
                inv.m_6836_(raw,copy);
                if (!exact.equals(inv.m_8020_(raw).m_41739_(new CompoundTag()))) return false;
                incoming.m_41764_(0);
                consumed=true;
                inv.m_6596_();
                return true;
            } finally {
                if (!consumed && inv.m_8020_(raw)==copy) inv.m_6836_(raw,previous);
            }
        }
        return false;
    }
    public static void receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && serverPlayer.f_36096_ == serverPlayer.f_36095_) {
            InventoryMenu inventoryMenu = serverPlayer.f_36095_;
            if (inventoryMenu.getClass() == InventoryMenu.class && inventoryMenu.f_38839_.size() == 46) {
                JsonElement jsonElement = jsonObject.get("op");
                if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
                    int i = integer(jsonObject.get("slot"));
                    int j = integer(jsonObject.get("rot"));
                    if (j >= 0 && j <= 1) {
                        if ("drag".equals(jsonElement.getAsString())) {
                            drag(serverPlayer, inventoryMenu, i, integer(jsonObject.get("dst")), j == 1);
                        } else if (group(i) >= 0) {
                            Inventory inventory = serverPlayer.m_150109_();
                            Slot slot = inventoryMenu.m_38853_(i);
                            if (slot.f_40218_ == inventory && slot.m_150661_() == i && slot.m_6659_()) {
                                ItemStack itemStack = slot.m_7993_();
                                ItemStack itemStack1 = inventoryMenu.m_142621_();
                                boolean bl = j == 1;
                                String string = jsonElement.getAsString();
                                switch (string) {
                                    case "pick":
                                        if (itemStack.m_41619_() || !itemStack1.m_41619_() || !slot.m_8010_(serverPlayer)) {
                                            return;
                                        }
                                        if ((dev.shootermode.survival.SealedRecoveryBackpack.is(itemStack) || hasSeal(inventory))
                                                && !dev.shootermode.survival.RecoverySealReturns.canAcquire(serverPlayer,itemStack))return;

                                        ItemStack itemStack2 = copyTurn(itemStack, false);
                                        slot.m_5852_(ItemStack.f_41583_);
                                        inventoryMenu.m_142503_(itemStack2);
                                        break;
                                    case "put":
                                        if (itemStack1.m_41619_()
                                            || !itemStack.m_41619_()
                                            || !slot.m_5857_(itemStack1)
                                            || itemStack1.m_41613_() > slot.m_5866_(itemStack1)) {
                                            return;
                                        }

                                        if (!fits(inventory, itemStack1, i, bl, -1)) {
                                            noSpace(serverPlayer);
                                            return;
                                        }

                                        slot.m_5852_(copyTurn(itemStack1, bl));
                                        inventoryMenu.m_142503_(ItemStack.f_41583_);
                                        break;
                                    case "smallLeft":
                                    case "smallRight":
                                        if (width(itemStack1, false) != 1
                                            || height(itemStack1, false) != 1
                                            || width(itemStack, false) != 1
                                            || height(itemStack, false) != 1
                                            || !itemStack1.m_41619_() && !itemStack.m_41619_() && !ItemStack.m_150942_(itemStack1, itemStack)) {
                                            return;
                                        }

                                        int k = owner(inventory, i);
                                        if (k >= 0 && k != i) {
                                            return;
                                        }

                                        inventoryMenu.m_150399_(i, "smallRight".equals(jsonElement.getAsString()) ? 1 : 0, ClickType.PICKUP, serverPlayer);
                                        break;
                                    case "rotate":
                                        if (!itemStack1.m_41619_()
                                            || itemStack.m_41619_()
                                            || !slot.m_8010_(serverPlayer)
                                            || !slot.m_5857_(itemStack)
                                            || width(itemStack, false) == height(itemStack, false)
                                            || bl == turned(itemStack)) {
                                            return;
                                        }

                                        if (!fits(inventory, itemStack, i, bl, i)) {
                                            noSpace(serverPlayer);
                                            return;
                                        }

                                        slot.m_5852_(copyTurn(itemStack, bl));
                                        break;
                                    default:
                                        return;
                                }

                                inventoryMenu.m_38946_();
                            }
                        }
                    }
                }
            }
        }
    }

    private static int inventoryIndex(int i) {
        if (i >= 5 && i <= 8) {
            return 44 - i;
        } else if (i >= 9 && i <= 35) {
            return i;
        } else if (i >= 36 && i <= 44) {
            return i - 36;
        } else {
            return i == 45 ? 40 : -1;
        }
    }

    private static boolean owns(Slot slot, Inventory inventory, int i) {
        return slot.f_40218_ == inventory && slot.m_150661_() == i && slot.m_6659_();
    }

    static void drag(ServerPlayer serverPlayer, InventoryMenu inventoryMenu, int i, int j, boolean bl) {
        int k = inventoryIndex(i);
        int l = inventoryIndex(j);
        if (k >= 0 && l >= 0 && k != l && inventoryMenu.m_142621_().m_41619_()) {
            Inventory inventory = serverPlayer.m_150109_();
            Slot slot = inventoryMenu.m_38853_(i);
            Slot slot1 = inventoryMenu.m_38853_(j);
            if (owns(slot, inventory, k) && owns(slot1, inventory, l) && slot.m_8010_(serverPlayer)) {
                ItemStack itemStack = slot.m_7993_();
                ItemStack itemStack1 = slot1.m_7993_();
                if (!itemStack.m_41619_() && FieldLoadout.accepts(l, itemStack) && slot1.m_5857_(itemStack)) {
                    int m = slot1.m_5866_(itemStack);
                    ItemStack itemStack2;
                    ItemStack itemStack3;
                    if (itemStack1.m_41619_()) {
                        if (itemStack.m_41613_() > m) {
                            return;
                        }

                        if (group(l) >= 0 && !fits(inventory, itemStack, l, bl, k)) {
                            noSpace(serverPlayer);
                            return;
                        }

                        itemStack2 = ItemStack.f_41583_;
                        itemStack3 = copyTurn(itemStack, group(l) >= 0 && bl);
                    } else if (ItemStack.m_150942_(itemStack, itemStack1) && itemStack.m_41741_() > 1) {
                        int n = Math.min(itemStack.m_41613_(), m - itemStack1.m_41613_());
                        if (n <= 0) {
                            return;
                        }

                        itemStack2 = itemStack.m_255036_(itemStack.m_41613_() - n);
                        itemStack3 = itemStack1.m_255036_(itemStack1.m_41613_() + n);
                    } else {
                        if (!FieldLoadout.accepts(k, itemStack1) || !slot1.m_8010_(serverPlayer)
                            || !slot.m_5857_(itemStack1)
                            || itemStack.m_41613_() > m
                            || itemStack1.m_41613_() > slot.m_5866_(itemStack1)) {
                            return;
                        }

                        boolean bl1 = group(k) >= 0 && turned(itemStack1);
                        IntFunction intFunction = q -> q != k && q != l ? inventory.m_8020_(q) : ItemStack.f_41583_;
                        if (group(l) >= 0 && !fits(intFunction, itemStack, l, bl, -1)) {
                            noSpace(serverPlayer);
                            return;
                        }

                        itemStack3 = copyTurn(itemStack, group(l) >= 0 && bl);
                        IntFunction intFunction1 = p -> p == l ? itemStack3 : (ItemStack)intFunction.apply(p);
                        if (group(k) >= 0 && !fits(intFunction1, itemStack1, k, bl1, -1)) {
                            noSpace(serverPlayer);
                            return;
                        }

                        itemStack2 = copyTurn(itemStack1, bl1);
                    }

                    BoardTransfer.transfer(slot, itemStack2, slot1, itemStack3);
                    inventoryMenu.m_38946_();
                }
            }
        }
    }

    private static void noSpace(ServerPlayer serverPlayer) {
        serverPlayer.m_5661_(Component.m_237113_("Предмет не помещается. Поверните его или освободите место."), true);
    }

    private static int integer(JsonElement jsonElement) {
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            String string = jsonElement.getAsString();
            if (string.length() != 0 && string.length() <= 2) {
                for (int i = 0; i < string.length(); i++) {
                    if (string.charAt(i) < '0' || string.charAt(i) > '9') {
                        return -1;
                    }
                }

                return Integer.parseInt(string);
            } else {
                return -1;
            }
        } else {
            return -1;
        }
    }

    private record Layout(int[] masks) {
    }
}
