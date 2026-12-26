package dev.shootermode.survival.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.net.Net;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;

final class FieldPackSlot {
    private static final String PUT = "slotEquip";
    private static final String TAKE = "slotTake";
    private static final WeakHashMap<ServerPlayer, Long> NEXT = new WeakHashMap<>();

    private FieldPackSlot() {
    }

    static boolean receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        JsonElement jsonElement = jsonObject.get("a");
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
            String string = jsonElement.getAsString();
            if (!"slotEquip".equals(string) && !"slotTake".equals(string)) {
                return false;
            } else {
                JsonElement jsonElement1 = jsonObject.get("k");
                if (jsonObject.size() == 2 && jsonElement1 != null && jsonElement1.isJsonPrimitive() && jsonElement1.getAsJsonPrimitive().isNumber()) {
                    String string1 = jsonElement1.getAsString();
                    int i = "27".equals(string1) ? 27 : ("36".equals(string1) ? 36 : 0);
                    if (i != 0 && FieldPacks.eligible(serverPlayer) && serverPlayer.f_36096_ == serverPlayer.f_36095_) {
                        long l = System.nanoTime();
                        Long long1 = NEXT.get(serverPlayer);
                        if (long1 != null && l - long1 < 0L) {
                            return true;
                        } else {
                            NEXT.put(serverPlayer, l + 100000000L);
                            InventoryMenu inventoryMenu = serverPlayer.f_36095_;
                            FieldPacks.Worn worn = FieldPacks.state(serverPlayer);
                            ItemStack itemStack = inventoryMenu.m_142621_();
                            ItemStack itemStack1 = worn.worn;
                            if ("slotEquip".equals(string)) {
                                if (!itemStack1.m_41619_()) {
                                    FieldPacks.feedback(serverPlayer, "occupied");
                                    return true;
                                }

                                if (itemStack.m_41619_() || itemStack.m_41613_() != 1 || FieldPacks.capacity(itemStack) != i) {
                                    return true;
                                }

                                if (!PackGridSession.readable(itemStack, i / 9)) {
                                    FieldPacks.feedback(serverPlayer, "unreadable");
                                    return true;
                                }
                            } else if (!itemStack.m_41619_() || itemStack1.m_41619_() || itemStack1.m_41613_() != 1 || FieldPacks.capacity(itemStack1) != i) {
                                return true;
                            }

                            Inventory inventory = serverPlayer.m_150109_();
                            boolean bl = "slotEquip".equals(string);
                            int j = bl ? -1 : FieldGrid.firstVacancyPreservingSeal(inventory,itemStack1);
                            if (bl || j >= 0 && j < 36 && inventory.m_8020_(j).m_41619_()) {
                                ItemStack itemStack2 = bl ? itemStack : ItemStack.f_41583_;
                                worn.worn = itemStack2;

                                try {
                                    if (bl) {
                                        inventoryMenu.m_142503_(ItemStack.f_41583_);
                                    } else {
                                        inventory.m_6836_(j, itemStack1);
                                    }

                                    FieldPacks.persist(serverPlayer, worn);
                                } catch (RuntimeException runtimeException) {
                                    worn.worn = itemStack1;
                                    if (bl) {
                                        inventoryMenu.m_142503_(itemStack);
                                    } else {
                                        inventory.m_6836_(j, ItemStack.f_41583_);
                                    }

                                    inventoryMenu.m_38946_();
                                    FieldPacks.feedback(serverPlayer, "unreadable");
                                    return true;
                                }

                                inventory.m_6596_();
                                inventoryMenu.m_38946_();
                                Net.toPlayer(serverPlayer, "survivalFieldUi", "{\"active\":true,\"packSlots\":" + FieldPacks.capacity(itemStack2) + "}");
                                FieldPacks.feedback(serverPlayer, "slotEquip".equals(string) ? "equip" : "removed");
                                return true;
                            } else {
                                FieldPacks.feedback(serverPlayer, "full");
                                return true;
                            }
                        }
                    } else {
                        return true;
                    }
                } else {
                    return true;
                }
            }
        } else {
            return false;
        }
    }
}
