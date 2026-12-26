package dev.shootermode.survival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.PrepPackSale;
import dev.shootermode.survival.pack.PrepPackTransfer;
import dev.shootermode.survival.pack.StartupPack;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.registries.ForgeRegistries;

final class PersonalStock {
    static final String KEY = "shootermode_survival_stored_stacks_v1";
    static final String ROOT = "PlayerPersisted";
    static final String STALE = "Содержимое изменилось. Повторите.";
    static final String LOCK = "Предмет недоступен. Склад сохранён.";
    static final String FULL = "Недостаточно места";
    static final ItemStack NONE = ItemStack.f_41583_;

    private PersonalStock() {
    }

    static CompoundTag write(ItemStack itemStack) {
        return itemStack.m_41619_() ? new CompoundTag() : itemStack.m_41739_(new CompoundTag());
    }

    static PersonalStock.Snapshot snapshot(ServerPlayer serverPlayer, CompoundTag compoundTag) {
        ArrayList arrayList = new ArrayList();
        Inventory inventory = serverPlayer.m_150109_();

        for (int i = 0; i < 40 && i < inventory.m_6643_(); i++) {
            arrayList.add(write(inventory.m_8020_(i)).m_6426_());
        }

        return new PersonalStock.Snapshot(
            WarehouseIntegrity.snapshot(compoundTag),
            List.copyOf(arrayList),
            PrepPackSale.snapshot(serverPlayer),
            serverPlayer.getPersistentData().m_128469_("ShooterFieldDevices").m_6426_(),
            write(inventory.m_8020_(40))
        );
    }

    private static String key(ItemStack itemStack, int i) {
        int j = FieldGrid.width(itemStack, false);
        int k = FieldGrid.height(itemStack, false);
        return j >= 1 && j <= 9 && k >= 1 && k <= 9 && i >= 0 && i < 54 ? "@" + j + k + "_" + (i < 10 ? "0" : "") + i : "";
    }

    // The width and height are part of the persisted warehouse key. Keep an existing Alpha77
    // slot until withdrawal, even on a full shelf. Newly deposited stacks always get key(stack, i).
    private static String storedKey(ItemStack stack, int i, CompoundTag grid) {
        String current = key(stack, i);
        if (!FieldLoadout.gun(stack) || current.isEmpty() || grid.m_128441_(current)) return current;
        String old = "@31" + current.substring(3);
        return grid.m_128425_(old, 3) && WarehouseGrid.Pos.decode(grid.m_128451_(old)) != null ? old : current;
    }

    private static int index(String string) {
        if (string.length() == 6 && string.charAt(0) == '@' && string.charAt(3) == '_') {
            int i = string.charAt(4) - '0';
            int j = string.charAt(5) - '0';
            return i >= 0 && i <= 5 && j >= 0 && j <= 9 ? 10 * i + j : -1;
        } else {
            return -1;
        }
    }

    private static boolean valid(ItemStack itemStack) {
        return itemStack != null && !itemStack.m_41619_() && itemStack.m_41613_() <= Math.min(itemStack.m_41741_(), 127);
    }

    static Set<String> ids(CompoundTag compoundTag) {
        return (new PersonalStock.Shelf(compoundTag)).items.keySet();
    }

    static boolean available(CompoundTag compoundTag) {
        Shelf shelf = new Shelf(compoundTag);
        projection(shelf);
        return shelf.ok;
    }

    /** Exact already-canonical stored rows only. A server-banned stored stack is
     * not movable even when registry decoding itself succeeds. */
    static Set<String> selectiveMoveStored(CompoundTag root) {
        Shelf shelf = new Shelf(root);
        if (!shelf.ok) throw new IllegalArgumentException("stored");
        Set<String> result = new java.util.LinkedHashSet<>();
        for (var entry : shelf.items.entrySet()) {
            ResourceLocation item = ForgeRegistries.ITEMS.getKey(entry.getValue().m_41720_());
            if (item != null && WarehouseIntegrity.ordinaryMoveStored(item.toString())
                && !dev.shootermode.data.Settings.bannedItems.contains(item.toString())) result.add(entry.getKey());
        }
        return Set.copyOf(result);
    }

    static int count(CompoundTag compoundTag, String string, int i) {
        PersonalStock.Shelf shelf = new PersonalStock.Shelf(compoundTag);
        if (!shelf.ok) {
            return 0;
        } else {
            ItemStack itemStack = shelf.items.get(string);
            return itemStack == null ? i : itemStack.m_41613_();
        }
    }

    private static JsonObject projection(Shelf shelf) {
        JsonObject jsonObject1 = new JsonObject();

        for (Entry entry : shelf.items.entrySet()) {
            try {
                ItemStack itemStack = (ItemStack)entry.getValue();
                String string = KitUtil.entry(-1, itemStack).nbt;
                if (string.length() > 1024) {
                    ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
                    if (resourceLocation == null) {
                        shelf.ok = false;
                        continue;
                    }

                    ItemStack itemStack1 = KitUtil.make(resourceLocation.toString(), itemStack.m_41613_());
                    if (itemStack1.m_41619_()) {
                        shelf.ok = false;
                        continue;
                    }

                    string = KitUtil.entry(-1, itemStack1).nbt;
                }

                if (string.length() > 2048) {
                    shelf.ok = false;
                } else {
                    jsonObject1.addProperty((String)entry.getKey(), string);
                }
            } catch (RuntimeException unavailable) {
                shelf.ok = false;
            }
        }

        return jsonObject1;
    }

    static void describe(CompoundTag compoundTag, JsonObject jsonObject) {
        Shelf shelf = new Shelf(compoundTag);
        jsonObject.add("stored", projection(shelf));
        jsonObject.addProperty("stockLocked", !shelf.ok);
    }

    static int number(JsonObject jsonObject, String string, int i) {
        JsonElement jsonElement = jsonObject.get(string);
        if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isNumber()) {
            String string1 = jsonElement.getAsString();
            if (!string1.isEmpty() && string1.length() <= 3 && string1.matches("0|[1-9][0-9]{0,2}")) {
                int j = Integer.parseInt(string1);
                return j > i ? -1 : j;
            } else {
                return -1;
            }
        } else {
            return -1;
        }
    }

    static Slot owned(ServerPlayer serverPlayer, int i) {
        if (i >= 0 && i < 40 && i < serverPlayer.m_150109_().m_6643_() && serverPlayer.f_36096_ == serverPlayer.f_36095_) {
            Slot slot = serverPlayer.f_36095_.m_38853_(i < 9 ? i + 36 : (i >= 36 ? 44 - i : i));
            return slot.f_40218_ == serverPlayer.m_150109_() && slot.m_150661_() == i && slot.m_6659_() ? slot : null;
        } else {
            return null;
        }
    }

    private static boolean same(ItemStack itemStack, ItemStack itemStack1) {
        return itemStack.m_41619_() && itemStack1.m_41619_()
            || itemStack.m_41613_() == itemStack1.m_41613_() && ItemStack.m_150942_(itemStack, itemStack1) && write(itemStack).equals(write(itemStack1));
    }

    static String exchange(ServerPlayer serverPlayer, JsonObject jsonObject, CompoundTag compoundTag, PersonalStock.Snapshot snapshot) {
        if (!WarehouseIntegrity.mutable(compoundTag)) return LOCK;
        if (serverPlayer.f_36096_ == serverPlayer.f_36095_
            && serverPlayer.f_36095_.m_142621_().m_41619_()
            && !serverPlayer.m_6117_()
            && !serverPlayer.m_213877_()
            && serverPlayer.m_6084_()
            && (serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL || serverPlayer.f_8941_.m_9290_() == GameType.CREATIVE)
            && snapshot.equals(snapshot(serverPlayer, compoundTag))) {
            JsonElement jsonElement = jsonObject.get("exchange");
            if (jsonElement != null && jsonElement.isJsonObject() && !jsonObject.has("move") && !jsonObject.has("basket")) {
                JsonObject jsonObject1 = jsonElement.getAsJsonObject();
                int i = number(jsonObject1, "slot", 40) - 1;
                int j = number(jsonObject1, "at", 108);
                int k = number(jsonObject1, "n", 127);
                int l = number(jsonObject1, "turn", 1);
                int m = number(jsonObject1, "op", 1);
                JsonElement jsonElement1 = jsonObject1.get("key");
                if (jsonObject1.size() == 6
                    && i >= -1
                    && k >= 1
                    && j >= 0
                    && l >= 0
                    && m >= 0
                    && jsonElement1 != null
                    && jsonElement1.isJsonPrimitive()
                    && jsonElement1.getAsJsonPrimitive().isString()) {
                    String string = jsonElement1.getAsString();
                    if (string.length() > 6) {
                        return "Содержимое изменилось. Повторите.";
                    } else {
                        PersonalStock.Shelf shelf = new PersonalStock.Shelf(compoundTag);
                        if (!shelf.ok) {
                            return "Предмет недоступен. Склад сохранён.";
                        } else {
                            var linkedHashMap = new LinkedHashMap<>(StartupWarehouse.placements(compoundTag, StartupWarehouse.read(compoundTag)));
                            if (linkedHashMap.size() == StartupWarehouse.read(compoundTag).size() + shelf.items.size() && WarehouseGrid.valid(linkedHashMap)) {
                                StartupWarehouse.Planned planned = StartupWarehouse.plan(serverPlayer, jsonObject, compoundTag);
                                if (planned.error() != null) {
                                    return planned.error();
                                } else {
                                    LinkedHashMap<Integer, ItemStack> linkedHashMap1 = new LinkedHashMap<>();
                                    LinkedHashMap<Integer, ItemStack> linkedHashMap2 = new LinkedHashMap<>();

                                    for (StartupWarehouse.Slot slot : planned.plan().slots()) {
                                        linkedHashMap2.put(slot.index(), slot.stack());
                                    }

                                    String string2 = m == 0
                                        ? deposit(serverPlayer, i, k, j, string, shelf, linkedHashMap, linkedHashMap1)
                                        : withdraw(serverPlayer, i, k, j, string, l != 0, shelf, linkedHashMap, linkedHashMap1, linkedHashMap2);
                                    if (!string2.isEmpty()) {
                                        return string2;
                                    } else if (!linkedHashMap1.isEmpty()
                                        && WarehouseGrid.valid(linkedHashMap)
                                        && linkedHashMap.keySet().containsAll(shelf.items.keySet())) {
                                        CompoundTag compoundTag3 = compoundTag.m_6426_();
                                        CompoundTag compoundTag1 = compoundTag3.m_6426_();
                                        compoundTag1.m_128365_(KEY, shelf.encoded());
                                        if (!WarehouseIntegrity.seal(compoundTag1, StartupWarehouse.read(compoundTag), linkedHashMap)) return LOCK;
                                        PersonalStock.Shelf shelf1 = new PersonalStock.Shelf(compoundTag1);
                                        if (shelf1.ok && shelf.items.keySet().equals(shelf1.items.keySet())) {
                                            for (Entry entry : shelf.items.entrySet()) {
                                                if (!same((ItemStack)entry.getValue(), shelf1.items.get(entry.getKey()))) {
                                                    return "Предмет недоступен. Склад сохранён.";
                                                }
                                            }

                                            if (snapshot.equals(snapshot(serverPlayer, serverPlayer.getPersistentData().m_128469_("PlayerPersisted")))
                                                && serverPlayer.getPersistentData().m_128469_("PlayerPersisted").equals(compoundTag)) {
                                                Inventory inventory = serverPlayer.m_150109_();
                                                LinkedHashMap<Integer, ItemStack> linkedHashMap3 = new LinkedHashMap<>();

                                                for (Integer integer : linkedHashMap1.keySet()) {
                                                    linkedHashMap3.put(integer, inventory.m_8020_(integer));
                                                }

                                                boolean bl = false;

                                                String string1;
                                                try {
                                                    for (Entry entry1 : linkedHashMap1.entrySet()) {
                                                        inventory.m_6836_((Integer)entry1.getKey(), ((ItemStack)entry1.getValue()).m_41777_());
                                                    }

                                                    if (!serverPlayer.getPersistentData().m_128469_("PlayerPersisted").equals(compoundTag3)) {
                                                        return "Содержимое изменилось. Повторите.";
                                                    }

                                                    Iterator iterator = linkedHashMap1.entrySet().iterator();

                                                    Entry entry2;
                                                    do {
                                                        if (!iterator.hasNext()) {
                                                            if (!StartupWarehouse.commitRoot(serverPlayer, compoundTag3, compoundTag1)) return STALE;
                                                            bl = true;
                                                            return "";
                                                        }

                                                        entry2 = (Entry)iterator.next();
                                                    } while (same((ItemStack)entry2.getValue(), inventory.m_8020_((Integer)entry2.getKey())));

                                                    string1 = "Содержимое изменилось. Повторите.";
                                                } catch (RuntimeException runtimeException) {
                                                    return "Содержимое изменилось. Повторите.";
                                                } finally {
                                                    if (!bl) {
                                                        linkedHashMap3.forEach((integer1, itemStack) -> inventory.m_6836_(integer1, itemStack));
                                                    }

                                                    serverPlayer.f_36095_.m_38946_();
                                                }

                                                return string1;
                                            } else {
                                                return "Содержимое изменилось. Повторите.";
                                            }
                                        } else {
                                            return "Предмет недоступен. Склад сохранён.";
                                        }
                                    } else {
                                        return "Содержимое изменилось. Повторите.";
                                    }
                                }
                            } else {
                                return "Предмет недоступен. Склад сохранён.";
                            }
                        }
                    }
                } else {
                    return "Содержимое изменилось. Повторите.";
                }
            } else {
                return "Содержимое изменилось. Повторите.";
            }
        } else {
            return "Содержимое изменилось. Повторите.";
        }
    }

    /** One-use preparation quote moves one exact device, never synthesizes from a client stack. */
    static String deviceMove(ServerPlayer player, JsonObject op, CompoundTag root, Snapshot snapshot) {
        if (SurvivalLaunch.devicePrepProblem(player) != null || player.f_36096_ != player.f_36095_
                || !player.f_36095_.m_142621_().m_41619_() || player.m_6117_()
                || !snapshot.equals(snapshot(player, root))) return STALE;
        root = root.m_6426_();
        if (!op.keySet().equals(Set.of("from", "to", "at", "turn"))) return LOCK;
        JsonElement f = op.get("from"), t = op.get("to");
        if (!f.isJsonPrimitive() || !f.getAsJsonPrimitive().isString()
                || !t.isJsonPrimitive() || !t.getAsJsonPrimitive().isString()) return LOCK;
        String from = f.getAsString(), to = t.getAsString();
        int at = number(op, "at",108), turn = number(op, "turn",1);
        boolean deposit = to.equals("d1") || to.equals("d2");
        boolean withdraw = from.equals("d1") || from.equals("d2");
        if (at < 0 || turn < 0 || deposit == withdraw || from.length() > 64 || to.length() > 64) return LOCK;
        int kind = (deposit ? to : from).charAt(1)-'0';
        CompoundTag data = player.getPersistentData();
        CompoundTag devices = data.m_128469_("ShooterFieldDevices").m_6426_();
        CompoundTag newDevices = new CompoundTag();
        newDevices.m_128365_("ShooterFieldDevices", devices.m_6426_());
        CompoundTag next = root.m_6426_();
        Inventory inventory = player.m_150109_();
        ItemStack stored = FieldDeviceSlots.load(data,kind);
        ItemStack hand = inventory.m_8020_(40);
        boolean active = FieldDeviceSlots.kind(hand)==kind;
        String other = deposit ? from : to;
        int raw = other.startsWith("$") && other.substring(1).matches("[0-9]|[1-3][0-9]|40") ? Integer.parseInt(other.substring(1)) : -1;
        if (raw >= 36 && raw != 40) return LOCK;
        ItemStack before = raw >= 0 ? inventory.m_8020_(raw).m_41777_() : NONE;
        ItemStack after = before;
        boolean changeHand = false;
        boolean warehouse = raw < 0;
        if (warehouse && !WarehouseIntegrity.mutable(root)) return LOCK;
        Shelf shelf = warehouse ? new Shelf(root) : null;
        Map<String,Integer> stock = warehouse ? new LinkedHashMap<>(StartupWarehouse.read(root)) : null;
        Map<String,WarehouseGrid.Pos> positions = warehouse ? new LinkedHashMap<>(StartupWarehouse.placements(root, stock)) : null;
        if (warehouse && (!shelf.ok || positions.size()!=stock.size()+shelf.items.size() || !WarehouseGrid.valid(positions))) return LOCK;
        ItemStack moving;
        if (deposit) {
            if (!stored.m_41619_() || (active && raw!=40)) return LOCK;
            if (raw >= 0) {
                Slot slot = raw == 40 ? null : owned(player,raw);
                if (raw != 40 && (slot == null || !slot.m_8010_(player))) return LOCK;
                moving = before;
                after=NONE;
            } else if (shelf.items.containsKey(other)) {
                if (positions.get(other).encode()!=at) return STALE;
                moving = shelf.items.get(other);
                if (FieldDeviceSlots.kind(moving)!=kind || !removeSale(next,other,moving,1)) return LOCK;
                positions.remove(other);
            } else {
                StarterShop.Offer offer = StarterShop.available().get(other);
                int count = stock.getOrDefault(other,0);
                if (offer==null || count<1 || offer.units()!=1 || positions.get(other).encode()!=at) return LOCK;
                moving=StarterShop.make(offer,1);
                if (FieldDeviceSlots.kind(moving)!=kind) return LOCK;
                if (count==1) {stock.remove(other);positions.remove(other);}
                else stock.put(other,count-1);
            }
            if (FieldDeviceSlots.kind(moving)!=kind) return LOCK;
            FieldDeviceSlots.put(newDevices,kind,FieldGrid.copyTurn(moving,false));
        } else {
            // The dedicated icon can represent an active offhand when its stored slot is empty.
            if (FieldDeviceSlots.kind(stored)==kind) moving=stored;
            else if (stored.m_41619_() && active) {moving=hand; changeHand=true;}
            else return LOCK;
            if (raw >= 0) {
                if (!before.m_41619_() || (changeHand && raw==40)) return LOCK;
                after=FieldGrid.copyTurn(moving,BoardMenu.grid(raw) && turn!=0);
                if (raw != 40) {
                    Slot slot=owned(player,raw);
                    if (slot==null || !FieldLoadout.accepts(raw,after) || !slot.m_5857_(after)
                            || slot.m_5866_(after)<1 || (BoardMenu.grid(raw)
                            && !FieldGrid.stageExact(inventory,new LinkedHashMap<>(),after,raw))) return FULL;
                }
            } else if (other.equals("warehouse")) {
                String key=shelf.free(moving);
                if (key.isEmpty()) return FULL;
                WarehouseGrid.Pos pos=WarehouseGrid.Pos.decode(at);
                if (pos==null) {
                    for (int c=1;c<=108;c++) {
                        positions.put(key,WarehouseGrid.Pos.decode(c));
                        if (WarehouseGrid.valid(positions)) {pos=positions.get(key);break;}
                    }
                }
                if (pos==null) return FULL;
                positions.put(key,pos);
                if (!WarehouseGrid.valid(positions)) return FULL;
                CompoundTag items=next.m_128469_(KEY).m_6426_();
                items.m_128365_(Integer.toString(index(key)),write(moving));
                next.m_128365_(KEY,items);
            } else return LOCK;
            FieldDeviceSlots.put(newDevices,kind,NONE);
        }
        if (warehouse && !WarehouseIntegrity.seal(next, stock, positions)) return LOCK;
        if (!snapshot.equals(snapshot(player,data.m_128469_(ROOT))) || !data.m_128469_(ROOT).equals(root)) return STALE;
        boolean committed=false, devicesWritten=false, rootWritten=false;
        try {
            if (raw>=0) inventory.m_6836_(raw,after.m_41777_());
            if (changeHand) inventory.m_6836_(40,NONE);
            if ((raw>=0 && !same(after,inventory.m_8020_(raw))) || (changeHand && !inventory.m_8020_(40).m_41619_())
                || !root.equals(data.m_128469_(ROOT)) || !devices.equals(data.m_128469_("ShooterFieldDevices"))) return STALE;
            devicesWritten=true;
            if (newDevices.m_128441_("ShooterFieldDevices")) data.m_128365_("ShooterFieldDevices",newDevices.m_128469_("ShooterFieldDevices"));
            else data.m_128473_("ShooterFieldDevices");
            rootWritten=true;
            data.m_128365_(ROOT,next);
            if (!data.m_128469_(ROOT).equals(next)
                    || !data.m_128469_("ShooterFieldDevices").equals(newDevices.m_128469_("ShooterFieldDevices"))) return STALE;
            committed=true;
            return "";
        } catch (RuntimeException failure) {
            return LOCK;
        } finally {
            if (!committed) {
                if (raw>=0) inventory.m_6836_(raw,before);
                inventory.m_6836_(40,hand);
                if (devicesWritten) {
                    if (devices.m_128456_()) data.m_128473_("ShooterFieldDevices");
                    else data.m_128365_("ShooterFieldDevices",devices);
                }
                if (rootWritten) data.m_128365_(ROOT,root);
            }
            player.f_36095_.m_38946_();
            FieldDeviceSlots.sync(player);
        }
    }

    /** Move one exact existing native or stored pack into/out of its actual
     * worn slot. Catalog purchases remain on the existing preview path. */
    static String packMove(ServerPlayer player, JsonObject op, CompoundTag root, Snapshot snapshot) {
        if (SurvivalLaunch.devicePrepProblem(player) != null || player.f_36096_ != player.f_36095_
                || !player.f_36095_.m_142621_().m_41619_() || player.m_6117_()
                || !snapshot.equals(snapshot(player,root))) return STALE;
        root = root.m_6426_();
        if (!op.keySet().equals(Set.of("from","to","at","turn"))) return LOCK;
        JsonElement f=op.get("from"), t=op.get("to");
        if (!f.isJsonPrimitive() || !f.getAsJsonPrimitive().isString()
                || !t.isJsonPrimitive() || !t.getAsJsonPrimitive().isString()) return LOCK;
        String from=f.getAsString(),to=t.getAsString();
        int at=number(op,"at",108),turn=number(op,"turn",1);
        boolean equip=to.equals("worn"), remove=from.equals("worn");
        if (equip==remove || at<0 || turn<0 || from.length()>64 || to.length()>64) return LOCK;
        String other=equip?from:to;
        int raw=other.startsWith("$") && other.substring(1).matches("[0-9]|[1-3][0-9]|40")
            ? Integer.parseInt(other.substring(1)):-1;
        if (raw>=36 && raw!=40) return LOCK;
        Inventory inventory=player.m_150109_();
        ItemStack before=raw>=0?inventory.m_8020_(raw).m_41777_():NONE;
        ItemStack after=before, old=StartupPack.worn(player), replacement=NONE;
        CompoundTag next=root.m_6426_();
        if (equip && !old.m_41619_() || remove && old.m_41619_()) return LOCK;
        if (raw>=0) {
            if (at!=0) return LOCK;
            Slot slot=raw==40 ? null : owned(player,raw);
            if (raw!=40 && slot==null) return LOCK;
            if (equip) {
                if (!StartupPack.canWear(before) || raw!=40 && !slot.m_8010_(player)) return LOCK;
                replacement=before;
                after=NONE;
            } else {
                if (!before.m_41619_()) return FULL;
                after=old;
                if (raw!=40 && (!FieldLoadout.accepts(raw,after) || !slot.m_5857_(after)
                        || slot.m_5866_(after)<1 || BoardMenu.grid(raw)
                        && !FieldGrid.stageExact(inventory,new LinkedHashMap<>(),after,raw))) return FULL;
            }
        } else {
            if (!WarehouseIntegrity.mutable(root)) return LOCK;
            Shelf shelf=new Shelf(root);
            Map<String,Integer> stock=StartupWarehouse.read(root);
            Map<String,WarehouseGrid.Pos> positions=new LinkedHashMap<>(StartupWarehouse.placements(root,stock));
            if (!shelf.ok || positions.size()!=stock.size()+shelf.items.size() || !WarehouseGrid.valid(positions)) return LOCK;
            if (equip) {
                ItemStack moving=shelf.items.get(other);
                if (moving==null || !StartupPack.canWear(moving) || positions.get(other).encode()!=at
                        || !removeSale(next,other,moving,1)) return LOCK;
                replacement=moving;
                positions.remove(other);
            } else {
                if (!other.equals("warehouse")) return LOCK;
                String key=shelf.free(old);
                if (key.isEmpty()) return FULL;
                WarehouseGrid.Pos pos=WarehouseGrid.Pos.decode(at);
                if (pos==null) {
                    for(int i=1;i<=108;i++) {
                        positions.put(key,WarehouseGrid.Pos.decode(i));
                        if(WarehouseGrid.valid(positions)) {pos=positions.get(key);break;}
                    }
                }
                if(pos==null) return FULL;
                positions.put(key,pos);
                if(!WarehouseGrid.valid(positions)) return FULL;
                CompoundTag items=next.m_128469_(KEY).m_6426_();
                items.m_128365_(Integer.toString(index(key)),write(old));
                next.m_128365_(KEY,items);
            }
            if (!WarehouseIntegrity.seal(next, stock, positions)) return LOCK;
        }
        if(!snapshot.equals(snapshot(player,player.getPersistentData().m_128469_(ROOT)))
                || !root.equals(player.getPersistentData().m_128469_(ROOT))) return STALE;
        boolean committed=false;
        try {
            if(raw>=0) {
                inventory.m_6836_(raw,after.m_41777_());
                if(!same(after,inventory.m_8020_(raw))) return STALE;
            }
            if(!StartupPack.replaceActual(player,snapshot.pack(),replacement,root,next)) return LOCK;
            committed=true;
            return "";
        } catch(RuntimeException failure) {
            return LOCK;
        } finally {
            if(!committed && raw>=0) inventory.m_6836_(raw,before);
            inventory.m_6596_();
            player.f_36095_.m_38946_();
        }
    }

    /** Only known ordinary vanilla supplies may recover from the otherwise restricted hand. */
    private static boolean ordinaryOffhandRecoveryItem(ItemStack stack) {
        if(stack.m_41619_() || !FieldLoadout.ordinaryThirdMismatch(stack) || !BoardMenu.nestable(stack)) return false;
        var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        if(id==null) return false;
        return switch(id.toString()) {
            case "minecraft:paper", "minecraft:bread", "minecraft:apple", "minecraft:carrot", "minecraft:potato",
                 "minecraft:baked_potato", "minecraft:beetroot", "minecraft:melon_slice", "minecraft:sweet_berries",
                 "minecraft:glow_berries", "minecraft:cookie", "minecraft:pumpkin_pie", "minecraft:cooked_beef",
                 "minecraft:cooked_porkchop", "minecraft:cooked_chicken", "minecraft:cooked_mutton",
                 "minecraft:cooked_rabbit", "minecraft:cooked_cod", "minecraft:cooked_salmon", "minecraft:beef",
                 "minecraft:porkchop", "minecraft:chicken", "minecraft:mutton", "minecraft:rabbit", "minecraft:cod",
                 "minecraft:salmon", "minecraft:book", "minecraft:feather", "minecraft:string", "minecraft:stick",
                 "minecraft:wheat", "minecraft:sugar", "minecraft:coal", "minecraft:charcoal", "minecraft:clay_ball",
                 "minecraft:brick", "minecraft:leather", "minecraft:iron_ingot", "minecraft:copper_ingot",
                 "minecraft:gold_ingot", "minecraft:flint" -> true;
            default -> false;
        };
    }

    /** Raw40 is a recovery source only, not a general owned() or ordinaryRaw() slot. */
    private static Slot offhandRecoverySource(ServerPlayer player) {
        if(player.f_36096_!=player.f_36095_ || player.f_36095_.f_38839_.size()!=46
                || player.m_150109_().m_6643_()<=40) return null;
        Slot slot=player.f_36095_.m_38853_(45);
        return slot.f_40218_==player.m_150109_() && slot.m_150661_()==40 && slot.m_6659_()?slot:null;
    }

    /** Exact owned ordinary cells and the actual worn backpack, under the one-use prep quote. */
    static String personalMove(ServerPlayer player, JsonObject op, CompoundTag root, Snapshot snapshot) {
        if (SurvivalLaunch.devicePrepProblem(player)!=null || player.f_36096_!=player.f_36095_
                || !player.f_36095_.m_142621_().m_41619_() || player.m_6117_()
                || !snapshot.equals(snapshot(player,root))) return STALE;
        root = root.m_6426_();
        if (!op.keySet().equals(Set.of("from","to","n","at","turn"))) return LOCK;
        JsonElement f=op.get("from"),t=op.get("to");
        if(!f.isJsonPrimitive() || !f.getAsJsonPrimitive().isString() || !t.isJsonPrimitive() || !t.getAsJsonPrimitive().isString()) return LOCK;
        String from=f.getAsString(),to=t.getAsString();
        int n=number(op,"n",127),at=number(op,"at",108),turn=number(op,"turn",1);
        if(n<1 || at<0 || turn<0 || from.length()>12 || to.length()>12) return LOCK;
        boolean offhandRecovery="$40".equals(from);
        int source=offhandRecovery?40:"$2".equals(from)?2:ordinaryRaw(from), dest=ordinaryRaw(to), packSource=packCell(from), packDest=packCell(to);
        if(offhandRecovery && (dest<3 || dest>35 || at!=0)) return LOCK;
        boolean stockSource=index(from)>=0, stockDest=index(to)>=0 || to.equals("warehouse");
        if ((stockSource || stockDest) && !WarehouseIntegrity.mutable(root)) return LOCK;
        if (!(source>=0 || packSource>=0 || stockSource) || !(dest>=0 || packDest>=0 || stockDest)
                || source>=0 && source==dest || stockSource && packDest<0 || stockDest && packSource<0
                || !stockDest && at!=0) return LOCK;
        Inventory inventory=player.m_150109_();
        LinkedHashMap<Integer,ItemStack> changes=new LinkedHashMap<>();
        CompoundTag next=root.m_6426_();
        PrepPackTransfer pack=packSource>=0 || packDest>=0?PrepPackTransfer.open(player):null;
        if((packSource>=0 || packDest>=0) && pack==null) return LOCK;
        Shelf shelf=stockSource || stockDest?new Shelf(root):null;
        Map<String,Integer> stock=StartupWarehouse.read(root);
        Map<String,WarehouseGrid.Pos> positions=stockSource || stockDest?new LinkedHashMap<>(StartupWarehouse.placements(root,stock)):null;
        if(shelf!=null && (!shelf.ok || positions.size()!=stock.size()+shelf.items.size() || !WarehouseGrid.valid(positions))) return LOCK;
        ItemStack original;
        if(source>=0) {
            Slot slot=offhandRecovery?offhandRecoverySource(player):owned(player,source);
            if(slot==null || !slot.m_8010_(player)) return LOCK;
            original=slot.m_7993_().m_41777_();
            if(offhandRecovery && !ordinaryOffhandRecoveryItem(original)) return LOCK;
            if(source==2 && !FieldLoadout.ordinaryThirdMismatch(original)) return LOCK;
        } else if(packSource>=0) original=pack.item(packSource);
        else original=shelf.items.get(from);
        if(!valid(original) || n>original.m_41613_() || !same(original,ItemStack.m_41712_(write(original).m_6426_()))) return STALE;
        if(SealedRecoveryBackpack.is(original) && (dest<9 || dest>=36 || !SealedRecoveryBackpack.validTransport(original)))return LOCK;
        ItemStack moving=original.m_255036_(n), remainder=left(original,n);
        if(source>=0) changes.put(source,remainder);
        else if(packSource>=0) { if(!pack.remove(packSource,n)) return LOCK; }
        else {
            if(!removeSale(next,from,original,n)) return LOCK;
            if(remainder.m_41619_()) positions.remove(from);
        }
        if(dest>=0) {
            Slot slot=owned(player,dest);
            if(slot==null || !FieldLoadout.accepts(dest,moving)) return LOCK;
            ItemStack existing=slot.m_7993_();
            // Drops target a real vacant anchor or a compatible exact stack, never a covered cell.
            if(BoardMenu.grid(dest) && existing.m_41619_()) {
                int covered=FieldGrid.owner(inventory,dest);
                if(covered>=0 && !(covered==source && remainder.m_41619_())) return FULL;
            }
            ItemStack placed=FieldGrid.copyTurn(moving,BoardMenu.grid(dest) && turn!=0);
            if(!existing.m_41619_()) {
                if(!same(existing.m_255036_(1),placed.m_255036_(1))) return FULL;
                placed=existing.m_255036_(existing.m_41613_()+n);
            }
            if(placed.m_41613_()>placed.m_41741_() || slot.m_5866_(placed)<placed.m_41613_() || !slot.m_5857_(placed)) return FULL;
            if(BoardMenu.grid(dest) && existing.m_41619_() && !FieldGrid.stageExact(inventory,changes,placed,dest)) return FULL;
            changes.put(dest,placed);
        } else if(packDest>=0) {
            if(!pack.insert(player,moving,packDest,turn!=0)) return FULL;
        } else {
            if(at==0) return LOCK;
            String changedKey;
            if(index(to)>=0) {
                changedKey=to;
                ItemStack existing=shelf.items.get(to);
                WarehouseGrid.Pos pos=positions.get(to);
                if(existing==null || pos==null || pos.encode()!=at || !same(existing.m_255036_(1),moving.m_255036_(1))
                        || existing.m_41613_()+n>Math.min(127,existing.m_41741_())) return FULL;
                shelf.items.put(to,existing.m_255036_(existing.m_41613_()+n));
            } else {
                String key=shelf.free(moving);
                WarehouseGrid.Pos pos=WarehouseGrid.Pos.decode(at);
                if(key.isEmpty() || pos==null) return FULL;
                changedKey=key;
                positions.put(key,pos);
                shelf.items.put(key,moving);
            }
            if(!WarehouseGrid.valid(positions)) return FULL;
            CompoundTag contents=next.m_128469_(KEY).m_6426_();
            contents.m_128365_(Integer.toString(index(changedKey)),write(shelf.items.get(changedKey)));
            next.m_128365_(KEY,contents);
        }
        if(shelf!=null) {
            if (!WarehouseIntegrity.seal(next, stock, positions)) return LOCK;
            Shelf check=new Shelf(next);
            if(stockDest) {
                if(!shelf.items.keySet().equals(check.items.keySet())) return LOCK;
                for(var entry:shelf.items.entrySet()) if(!same(entry.getValue(),check.items.get(entry.getKey()))) return LOCK;
            }
        }
        if(!root.equals(player.getPersistentData().m_128469_(ROOT)) || !snapshot.equals(snapshot(player,root))) return STALE;
        LinkedHashMap<Integer,ItemStack> before=new LinkedHashMap<>();
        changes.forEach((raw,stack)->before.put(raw,inventory.m_8020_(raw).m_41777_()));
        boolean committed=false;
        try {
            changes.forEach((raw,stack)->inventory.m_6836_(raw,stack.m_41777_()));
            for(var entry:changes.entrySet()) if(!same(entry.getValue(),inventory.m_8020_(entry.getKey()))) return STALE;
            if(pack!=null) {
                if(!StartupPack.replaceActual(player,snapshot.pack(),pack.replacement(),root,next)) return LOCK;
            } else if(!root.equals(player.getPersistentData().m_128469_(ROOT))) return STALE;
            committed=true;
            return "";
        } catch(RuntimeException failure) {
            return STALE;
        } finally {
            if(!committed) before.forEach(inventory::m_6836_);
            inventory.m_6596_();
            player.f_36095_.m_38946_();
        }
    }

    private static int ordinaryRaw(String id) {
        if(!id.matches("\\$(?:[3-9]|[12][0-9]|3[0-5])")) return -1;
        return Integer.parseInt(id.substring(1));
    }

    private static int packCell(String id) {
        if(!id.matches("p(?:[0-9]|[12][0-9]|3[0-5])")) return -1;
        return Integer.parseInt(id.substring(1));
    }

    static Map<String, ItemStack> saleItems(CompoundTag root) {
        Shelf shelf = new Shelf(root);
        return shelf.ok ? Collections.unmodifiableMap(new LinkedHashMap<>(shelf.items)) : Map.of();
    }

    /** Updates only a detached copy of PlayerPersisted. The caller publishes it with credit on success. */
    static boolean removeSale(CompoundTag root, String key, ItemStack expected, int amount) {
        Shelf shelf = new Shelf(root);
        ItemStack original = shelf.items.get(key);
        if (!shelf.ok || original == null || !same(original, expected) || amount < 1
                || amount > original.m_41613_()) return false;
        String stored = Integer.toString(index(key));
        CompoundTag contents = root.m_128469_(KEY).m_6426_();
        if (!contents.m_128425_(stored, 10) || !contents.m_128469_(stored).equals(write(original))) return false;
        ItemStack remainder = left(original, amount);
        if (remainder.m_41619_()) {
            shelf.items.remove(key);
            contents.m_128473_(stored);
        } else {
            shelf.items.put(key, remainder);
            contents.m_128365_(stored, write(remainder));
        }
        // Keep even unrelated old/unknown keys rather than rebuilding the entire stored compound.
        root.m_128365_(KEY, contents);
        Shelf verify = new Shelf(root);
        if (!verify.ok || !shelf.items.keySet().equals(verify.items.keySet())) return false;
        for (var entry : shelf.items.entrySet()) {
            if (!same(entry.getValue(), verify.items.get(entry.getKey()))) return false;
        }
        return true;
    }

    static ItemStack left(ItemStack itemStack, int i) {
        int j = itemStack.m_41613_() - i;
        return j < 1 ? NONE : itemStack.m_255036_(j);
    }

    static String deposit(
        ServerPlayer serverPlayer,
        int i,
        int j,
        int k,
        String string,
        PersonalStock.Shelf shelf,
        Map<String, WarehouseGrid.Pos> map,
        Map<Integer, ItemStack> map1
    ) {
        Slot slot = owned(serverPlayer, i);
        if (slot != null && slot.m_8010_(serverPlayer) && (string.isEmpty() || shelf.items.containsKey(string))) {
            ItemStack itemStack = slot.m_7993_();
            if (SealedRecoveryBackpack.is(itemStack)) return LOCK;
            if (!valid(itemStack) || itemStack.m_41613_() < j) {
                return "Содержимое изменилось. Повторите.";
            } else if (!same(itemStack, ItemStack.m_41712_(write(itemStack).m_6426_()))) {
                return "Предмет недоступен. Склад сохранён.";
            } else {
                int l = j;

                for (Entry entry : shelf.items.entrySet()) {
                    if (l == 0) {
                        break;
                    }

                    if ((k <= 0 || !string.isEmpty()) && (string.isEmpty() || ((String)entry.getKey()).equals(string))) {
                        ItemStack itemStack1 = (ItemStack)entry.getValue();
                        if (ItemStack.m_150942_(itemStack, itemStack1)) {
                            if (!string.isEmpty() && ((WarehouseGrid.Pos)map.get(string)).encode() != k) {
                                return "Содержимое изменилось. Повторите.";
                            }

                            int m = Math.min(l, Math.min(127, itemStack1.m_41741_()) - itemStack1.m_41613_());
                            if (m > 0) {
                                entry.setValue(itemStack1.m_255036_(itemStack1.m_41613_() + m));
                                l -= m;
                            }
                        }
                    }
                }

                if (l > 0 && string.isEmpty()) {
                    String string1 = shelf.free(itemStack);
                    if (!string1.isEmpty()) {
                        if (k != 0) {
                            map.put(string1, WarehouseGrid.Pos.decode(k));
                            if (!WarehouseGrid.valid(map)) {
                                return "Недостаточно места";
                            }

                            shelf.items.put(string1, itemStack.m_255036_(l));
                            l = 0;
                        } else {
                            label75:
                            for (int n : new int[]{0, 54}) {
                                for (int o = 1; o <= 54; o++) {
                                    map.put(string1, WarehouseGrid.Pos.decode(n + o));
                                    if (WarehouseGrid.valid(map)) {
                                        shelf.items.put(string1, itemStack.m_255036_(l));
                                        l = 0;
                                        break label75;
                                    }
                                }
                            }

                            if (l > 0) {
                                map.remove(string1);
                            }
                        }
                    }
                }

                if (l == j) {
                    return "Недостаточно места";
                } else {
                    map1.put(i, left(itemStack, j - l));
                    return "";
                }
            }
        } else {
            return "Содержимое изменилось. Повторите.";
        }
    }

    static String withdraw(
        ServerPlayer serverPlayer,
        int i,
        int j,
        int k,
        String string,
        boolean bl,
        PersonalStock.Shelf shelf,
        Map<String, WarehouseGrid.Pos> map,
        Map<Integer, ItemStack> map1,
        Map<Integer, ItemStack> map2
    ) {
        ItemStack itemStack = shelf.items.get(string);
        if (itemStack != null && ((WarehouseGrid.Pos)map.get(string)).encode() == k && itemStack.m_41613_() >= j) {
            int l = j;

            for (int m = 0; m < 2 && l > 0; m++) {
                for (int n = 0; n < (i < 0 ? 36 : 1) && l > 0; n++) {
                    int o = i >= 0 ? i : (9 + n) % 36;
                    Slot slot = owned(serverPlayer, o);
                    if (slot != null && FieldLoadout.accepts(o, itemStack) && !map2.containsKey(o) && !map1.containsKey(o)) {
                        ItemStack itemStack1 = slot.m_7993_();
                        boolean bl1 = itemStack1.m_41619_();
                        if (m == 0 != bl1 && (bl1 || ItemStack.m_150942_(itemStack1, itemStack))) {
                            int p = Math.min(itemStack.m_41741_(), slot.m_5866_(itemStack));
                            int q = bl1 ? 0 : itemStack1.m_41613_();
                            int r = Math.min(l, p - q);
                            if (r > 0) {
                                ItemStack itemStack2 = (bl1 ? itemStack : itemStack1).m_255036_(q + r);
                                if (bl1 && !BoardMenu.grid(o)) itemStack2 = FieldGrid.copyTurn(itemStack2, false);
                                if (bl1 && BoardMenu.grid(o)) {
                                    itemStack2 = FieldGrid.copyTurn(itemStack2, bl);
                                    if (!FieldGrid.stageExact(serverPlayer.m_150109_(), map2, itemStack2, o)) {
                                        if (i >= 0) {
                                            continue;
                                        }

                                        itemStack2 = FieldGrid.copyTurn(itemStack2, !bl);
                                        if (!FieldGrid.stageExact(serverPlayer.m_150109_(), map2, itemStack2, o)) {
                                            continue;
                                        }
                                    }
                                }

                                if (slot.m_5857_(itemStack2) && slot.m_5866_(itemStack2) >= itemStack2.m_41613_()) {
                                    map1.put(o, itemStack2);
                                    map2.put(o, itemStack2);
                                    l -= r;
                                }
                            }
                        }
                    }
                }
            }

            if (l == j) {
                return "Недостаточно места";
            } else {
                ItemStack itemStack3 = left(itemStack, j - l);
                if (itemStack3.m_41619_()) {
                    shelf.items.remove(string);
                    map.remove(string);
                } else {
                    shelf.items.put(string, itemStack3);
                }

                return "";
            }
        } else {
            return "Содержимое изменилось. Повторите.";
        }
    }

    private static final class Shelf {
        final LinkedHashMap<String, ItemStack> items = new LinkedHashMap<>();
        boolean ok = true;

        Shelf(CompoundTag compoundTag) {
            if (compoundTag.m_128441_("shootermode_survival_stored_stacks_v1")
                && !(compoundTag.m_128423_("shootermode_survival_stored_stacks_v1") instanceof CompoundTag)) {
                this.ok = false;
            } else {
                CompoundTag compoundTag1 = compoundTag.m_128469_(KEY);
                for (String key : compoundTag1.m_128431_())
                    if (!key.matches("0|[1-9]|[1-4][0-9]|5[0-3]")) this.ok = false;

                for (int i = 0; i < 54; i++) {
                    String string = Integer.toString(i);
                    if (compoundTag1.m_128441_(string)) {
                        if (compoundTag1.m_128423_(string) instanceof CompoundTag compoundTag2) {
                            try {
                                ItemStack itemStack = ItemStack.m_41712_(compoundTag2.m_6426_());
                                if (PersonalStock.valid(itemStack) && PersonalStock.write(itemStack).equals(compoundTag2)) {
                                    String string1 = storedKey(itemStack, i, compoundTag.m_128469_(StartupWarehouse.GRID));
                                    if (string1.isEmpty()) {
                                        this.ok = false;
                                    } else {
                                        this.items.put(string1, itemStack);
                                    }
                                } else {
                                    this.ok = false;
                                }
                            } catch (RuntimeException runtimeException) {
                                this.ok = false;
                            }
                        } else {
                            this.ok = false;
                        }
                    }
                }
            }
        }

        String free(ItemStack itemStack) {
            boolean[] bl = new boolean[54];

            for (String string : this.items.keySet()) {
                bl[PersonalStock.index(string)] = true;
            }

            for (int i = 0; i < 54; i++) {
                if (!bl[i]) {
                    return PersonalStock.key(itemStack, i);
                }
            }

            return "";
        }

        CompoundTag encoded() {
            CompoundTag compoundTag = new CompoundTag();
            this.items.forEach((string, itemStack) -> compoundTag.m_128365_(Integer.toString(PersonalStock.index(string)), PersonalStock.write(itemStack)));
            return compoundTag;
        }
    }

    record Snapshot(WarehouseIntegrity.Snapshot raw, List<CompoundTag> slots, CompoundTag pack, CompoundTag devices, CompoundTag hand) {
    }
}
