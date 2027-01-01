package dev.shootermode.survival.device;

import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.Clone;
import net.minecraftforge.eventbus.api.EventPriority;

public final class FieldDeviceSlots {
    static final String STORE = "ShooterFieldDevices";
    private static final String PDA = "Atlas";
    private static final String RADIO = "Radio";
    private static final String NEXT = "ShooterFieldDeviceNext";
    private static final int OFFHAND = 40;

    private FieldDeviceSlots() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, FieldDeviceSlots::drop);
        MinecraftForge.EVENT_BUS.addListener(FieldDeviceSlots::clonePlayer);
        MinecraftForge.EVENT_BUS.addListener(LogicalHand::tick);
        MinecraftForge.EVENT_BUS.addListener(LogicalHand::preventSwap);
    }

    public static int kind(ItemStack itemStack) {
        if (itemStack.m_41619_() || itemStack.m_41613_() != 1) {
            return 0;
        } else if (SurvivalDevices.isAtlas(itemStack)) {
            return 1;
        } else {
            return itemStack.m_150930_(SurvivalDevices.RADIO.get()) ? 2 : 0;
        }
    }

    private static String key(int i) {
        return i == 1 ? "Atlas" : "Radio";
    }

    public static ItemStack load(CompoundTag compoundTag, int i) {
        return ItemStack.m_41712_(compoundTag.m_128469_("ShooterFieldDevices").m_128469_(key(i)));
    }

    public static void put(CompoundTag compoundTag, int i, ItemStack itemStack) {
        CompoundTag compoundTag1 = compoundTag.m_128469_("ShooterFieldDevices");
        if (itemStack.m_41619_()) {
            compoundTag1.m_128473_(key(i));
        } else {
            compoundTag1.m_128365_(key(i), itemStack.m_41739_(new CompoundTag()));
        }

        if (compoundTag1.m_128456_()) {
            compoundTag.m_128473_("ShooterFieldDevices");
        } else {
            compoundTag.m_128365_("ShooterFieldDevices", compoundTag1);
        }
    }

    public static boolean select(Inventory inventory, CompoundTag compoundTag, int i) {
        if (i != 1 && i != 2) {
            return false;
        } else {
            ItemStack itemStack = inventory.m_8020_(40);
            int j = kind(itemStack);
            if (itemStack.m_41619_() || j != 0 && load(compoundTag, j).m_41619_()) {
                if (j == i) {
                    put(compoundTag, j, itemStack);
                    inventory.m_6836_(40, ItemStack.f_41583_);
                    return true;
                } else {
                    ItemStack itemStack1 = load(compoundTag, i);
                    int k = -1;
                    if (itemStack1.m_41619_()) {
                        for (int l = 0; l < 36; l++) {
                            if (kind(inventory.m_8020_(l)) == i) {
                                k = l;
                                itemStack1 = inventory.m_8020_(l);
                                break;
                            }
                        }
                    }

                    if (kind(itemStack1) != i) {
                        return false;
                    } else {
                        if (j != 0) {
                            put(compoundTag, j, itemStack);
                        }

                        if (k >= 0) {
                            inventory.m_6836_(k, ItemStack.f_41583_);
                        } else {
                            put(compoundTag, i, ItemStack.f_41583_);
                        }

                        inventory.m_6836_(40, itemStack1);
                        return true;
                    }
                }
            } else {
                return false;
            }
        }
    }

    /** Select a normal inventory slot without moving that slot's contents. */
    static boolean stow(Inventory inventory, CompoundTag data) {
        ItemStack held=inventory.m_8020_(OFFHAND);
        int device=kind(held);
        if(device==0 || !load(data,device).m_41619_()) return false;
        put(data,device,held);
        inventory.m_6836_(OFFHAND,ItemStack.f_41583_);
        return true;
    }

    static boolean returnToBelt(Inventory inventory, CompoundTag compoundTag, int i) {
        ItemStack itemStack = load(compoundTag, i);
        if (kind(itemStack) != i) {
            return false;
        } else {
            for (int j = 0; j < 9; j++) {
                if (inventory.m_8020_(j).m_41619_()) {
                    inventory.m_6836_(j, itemStack);
                    put(compoundTag, i, ItemStack.f_41583_);
                    return true;
                }
            }

            return false;
        }
    }

    public static boolean receive(ServerPlayer serverPlayer, String string, String string1) {
        if (!"fieldDevices".equals(string)) {
            return false;
        } else if (serverPlayer != null
            && serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_())
            && serverPlayer.f_36096_ == serverPlayer.f_36095_) {
            if ("hand0".equals(string1) || "hand1".equals(string1) || "hand2".equals(string1)) {
                if (!serverPlayer.m_6117_() && serverPlayer.f_36095_.m_142621_().m_41619_()) {
                    LogicalHand.choose(serverPlayer,string1.charAt(4)-'0');
                    serverPlayer.f_36095_.m_38946_();
                }
                sync(serverPlayer);
                return true;
            }
            byte b = switch (string1) {
                case "1" -> 1;
                case "2" -> 2;
                case "return1" -> 3;
                case "return2" -> 4;
                case "stow" -> 5;
                case "sync" -> 0;
                default -> -1;
            };
            if (b < 0) {
                return true;
            } else {
                CompoundTag compoundTag = serverPlayer.getPersistentData();
                long m = serverPlayer.m_284548_().m_46467_();
                long l = compoundTag.m_128454_("ShooterFieldDeviceNext");
                if (b > 0 && b != 5 && m < l && l - m <= 3L) {
                    return true;
                } else {
                    if (b > 0) LogicalHand.clear(serverPlayer.m_150109_());
                    if (b > 0 && b != 5) compoundTag.m_128356_("ShooterFieldDeviceNext", m + 3L);
                    if (b > 0
                        && !serverPlayer.m_6117_()
                        && serverPlayer.f_36095_.m_142621_().m_41619_()
                        && (b <= 2 ? select(serverPlayer.m_150109_(), compoundTag, b) : b == 5 ? stow(serverPlayer.m_150109_(),compoundTag) : returnToBelt(serverPlayer.m_150109_(), compoundTag, b - 2))) {
                        serverPlayer.f_36095_.m_38946_();
                    }

                    sync(serverPlayer);
                    return true;
                }
            }
        } else {
            return true;
        }
    }

    public static void sync(ServerPlayer serverPlayer) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        int i = (load(compoundTag, 1).m_41619_() ? 0 : 1) | (load(compoundTag, 2).m_41619_() ? 0 : 2);
        Net.toPlayer(serverPlayer, "fieldDevices", Integer.toString(i));
        LogicalHand.sync(serverPlayer);
    }

    private static void drop(LivingDropsEvent livingDropsEvent) {
        if (livingDropsEvent.getEntity() instanceof ServerPlayer serverPlayer
            && !livingDropsEvent.isCanceled()
            && !serverPlayer.m_284548_().m_46469_().m_46207_(GameRules.f_46133_)) {
            CompoundTag compoundTag = serverPlayer.getPersistentData();

            for (int i = 1; i <= 2; i++) {
                ItemStack itemStack = load(compoundTag, i);
                if (!itemStack.m_41619_()) {
                    ItemEntity itemEntity = new ItemEntity(
                        serverPlayer.m_284548_(), serverPlayer.m_20185_(), serverPlayer.m_20186_() + 0.2, serverPlayer.m_20189_(), itemStack
                    );
                    itemEntity.m_32060_();
                    if (livingDropsEvent.getDrops().add(itemEntity)) {
                        put(compoundTag, i, ItemStack.f_41583_);
                    }
                }
            }
        }
    }

    private static void clonePlayer(Clone clone) {
        CompoundTag compoundTag = clone.getOriginal().getPersistentData();
        if (!compoundTag.m_128469_("ShooterFieldDevices").m_128456_()) {
            clone.getEntity().getPersistentData().m_128365_("ShooterFieldDevices", compoundTag.m_128469_("ShooterFieldDevices").m_6426_());
            compoundTag.m_128473_("ShooterFieldDevices");
        }
    }
}
