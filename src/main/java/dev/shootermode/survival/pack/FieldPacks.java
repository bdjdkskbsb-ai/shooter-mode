package dev.shootermode.survival.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.survival.SurvivalEvents;
import java.util.Collection;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class FieldPacks {
    private static final String STORAGE = "ShooterModeWornPack";
    private static final WeakHashMap<ServerPlayer, FieldPacks.Worn> LOADED = new WeakHashMap<>();
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "shootermode");
    public static final RegistryObject<Item> FIELD = ITEMS.register("field_pack", () -> new FieldPacks.PackItem(27));
    public static final RegistryObject<Item> EXPEDITION = ITEMS.register("expedition_pack", () -> new FieldPacks.PackItem(36));

    private FieldPacks() {
    }

    public static void register(IEventBus iEventBus) {
        ITEMS.register(iEventBus);
        GridPackMenu.register(iEventBus);
    }

    public static boolean portable(ItemStack stack){return capacity(stack)>0 && stack.m_41613_()==1;}

    static int capacity(ItemStack itemStack) {
        return !itemStack.m_41619_() && itemStack.m_41720_() instanceof FieldPacks.PackItem packItem ? packItem.capacity : 0;
    }

    static boolean eligible(ServerPlayer serverPlayer) {
        return serverPlayer.m_6084_()
            && !serverPlayer.m_213877_()
            && serverPlayer.f_8941_.m_9290_() == GameType.SURVIVAL
            && SurvivalEvents.activeIn(serverPlayer.m_284548_());
    }

    public static int wornCapacity(ServerPlayer serverPlayer) {
        return eligible(serverPlayer) ? capacity(state(serverPlayer).worn) : 0;
    }

    public static void receive(ServerPlayer serverPlayer, JsonObject jsonObject) {
        if (!FieldPackSlot.receive(serverPlayer, jsonObject)) {
            JsonElement jsonElement = jsonObject.get("a");
            if (jsonElement != null && jsonElement.isJsonPrimitive() && jsonElement.getAsJsonPrimitive().isString()) {
                String string = jsonElement.getAsString();
                if ("grid".equals(string)) {
                    if (eligible(serverPlayer) && serverPlayer.f_36096_ instanceof GridPackMenu gridPackMenu) {
                        gridPackMenu.action(serverPlayer, jsonObject);
                    }
                } else if ("open".equals(string) || "remove".equals(string)) {
                    if (!eligible(serverPlayer)) {
                        feedback(serverPlayer, "disabled");
                    } else if (serverPlayer.f_36096_ == serverPlayer.f_36095_) {
                        FieldPacks.Worn worn = state(serverPlayer);
                        ItemStack itemStack = worn.worn;
                        if (capacity(itemStack) == 0) {
                            feedback(serverPlayer, "empty");
                        } else if ("open".equals(string)) {
                            BooleanSupplier booleanSupplier = () -> worn.worn == itemStack && eligible(serverPlayer);
                            Runnable runnable = () -> persist(serverPlayer, worn);
                            if (!GridPackMenu.open(serverPlayer, itemStack, capacity(itemStack) / 9, booleanSupplier, runnable)) {
                                if (PackGridSession.readable(itemStack, capacity(itemStack) / 9)) {
                                    WornPackMenu.open(serverPlayer, itemStack, capacity(itemStack), booleanSupplier, runnable);
                                } else {
                                    feedback(serverPlayer, "unreadable");
                                }
                            }
                        } else {
                            int i = FieldGrid.firstVacancyPreservingSeal(serverPlayer.m_150109_(),itemStack);
                            if (i < 0) {
                                feedback(serverPlayer, "full");
                            } else {
                                serverPlayer.m_150109_().m_6836_(i, itemStack);
                                worn.worn = ItemStack.f_41583_;
                                persist(serverPlayer, worn);
                                serverPlayer.m_150109_().m_6596_();
                                serverPlayer.f_36095_.m_38946_();
                                feedback(serverPlayer, "removed");
                            }
                        }
                    }
                }
            }
        }
    }

    static boolean nestable(ItemStack itemStack) {
        if (itemStack.m_41619_()) {
            return true;
        } else {
            Item item = itemStack.m_41720_();
            ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(item);
            return !dev.shootermode.survival.SealedRecoveryBackpack.is(itemStack)
                && !(item instanceof FieldPacks.PackItem)
                && !(item instanceof BundleItem)
                && !(item instanceof BlockItem blockItem && blockItem.m_40614_() instanceof ShulkerBoxBlock)
                && itemStack.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().isEmpty()
                && (
                    resourceLocation == null
                        || !resourceLocation.m_135815_().contains("backpack")
                            && !resourceLocation.m_135815_().contains("rucksack")
                            && !resourceLocation.m_135815_().contains("sportsbag")
                );
        }
    }

    static void feedback(ServerPlayer serverPlayer, String string) {
        serverPlayer.m_5661_(Component.m_237115_("gui.shootermode.pack." + string), true);
    }

    static FieldPacks.Worn state(ServerPlayer serverPlayer) {
        return LOADED.computeIfAbsent(
            serverPlayer,
            serverPlayer1 -> FieldPacks.Worn.load(serverPlayer1.getPersistentData().m_128469_("PlayerPersisted").m_128469_("ShooterModeWornPack"))
        );
    }

    static void persist(ServerPlayer serverPlayer, FieldPacks.Worn worn) {
        CompoundTag compoundTag = serverPlayer.getPersistentData();
        CompoundTag compoundTag1 = compoundTag.m_128469_("PlayerPersisted").m_6426_();
        if (worn.worn.m_41619_()) {
            compoundTag1.m_128473_("ShooterModeWornPack");
        } else {
            compoundTag1.m_128365_("ShooterModeWornPack", worn.worn.m_41739_(new CompoundTag()));
        }

        compoundTag.m_128365_("PlayerPersisted", compoundTag1);
    }

    static ItemStack startupCurrent(ServerPlayer serverPlayer) {
        return state(serverPlayer).worn;
    }

    static boolean startupSwap(ServerPlayer serverPlayer, ItemStack itemStack, ItemStack itemStack1) {
        FieldPacks.Worn worn = state(serverPlayer);
        if (worn.worn != itemStack) {
            return false;
        } else {
            worn.worn = itemStack1;

            try {
                persist(serverPlayer, worn);
                return true;
            } catch (RuntimeException runtimeException) {
                worn.worn = itemStack;
                return false;
            }
        }
    }

    /** Add the worn stack to the ordinary in-raid death drop transaction. The
     * stack itself owns its complete contents and layout; never unpack it into
     * a second set of drops. Called by RecoveryLoot after its scope/rule checks. */
    public static boolean collectDeathDrop(ServerPlayer player, Collection<ItemEntity> drops) {
        return collectWornDrop(player, drops) != null;
    }

    /** Exact committed entity for the body renderer. Never infer wear from equal spare stacks. */
    public static ItemEntity collectWornDrop(ServerPlayer player, Collection<ItemEntity> drops) {
        FieldPacks.Worn worn = state(player);
        ItemStack original = worn.worn;
        if (capacity(original) == 0 || original.m_41613_() != 1) return null;
        CompoundTag root = player.getPersistentData().m_128469_("PlayerPersisted").m_6426_();
        ItemEntity drop = null;
        boolean added = false;
        boolean committed = false;
        try {
            CompoundTag exact = original.m_41739_(new CompoundTag());
            ItemStack copy = ItemStack.m_41712_(exact.m_6426_());
            if (!exact.equals(copy.m_41739_(new CompoundTag()))) return null;
            drop = new ItemEntity(player.m_284548_(), player.m_20185_(), player.m_20186_() + .2,
                player.m_20189_(), copy);
            drop.m_32060_();
            if (!(added = drops.add(drop))) return null;
            // Invalidate any still-open pack session and remove only the pack
            // key from the persisted root before the respawn clone is created.
            worn.worn = ItemStack.f_41583_;
            persist(player, worn);
            CompoundTag expected = root.m_6426_();
            expected.m_128473_(STORAGE);
            if (!expected.equals(player.getPersistentData().m_128469_("PlayerPersisted"))) return null;
            committed = true;
            return drop;
        } catch (RuntimeException failure) {
            return null;
        } finally {
            if (!committed && added) {
                drops.remove(drop);
                worn.worn = original;
                player.getPersistentData().m_128365_("PlayerPersisted", root);
            }
        }
    }

    private static final class PackItem extends Item {
        final int capacity;

        PackItem(int i) {
            super(new Properties().m_41487_(1));
            this.capacity = i;
        }

        @Override
        public InteractionResultHolder<ItemStack> m_7203_(Level level, Player player, InteractionHand interactionHand) {
            ItemStack itemStack = player.m_21120_(interactionHand);
            if (!player.m_6144_()) {
                return InteractionResultHolder.m_19098_(itemStack);
            } else if (level.f_46443_) {
                return InteractionResultHolder.m_19092_(itemStack, true);
            } else if (player instanceof ServerPlayer serverPlayer) {
                if (!FieldPacks.eligible(serverPlayer)) {
                    FieldPacks.feedback(serverPlayer, "disabled");
                    return InteractionResultHolder.m_19100_(itemStack);
                } else if (serverPlayer.f_36096_ == serverPlayer.f_36095_ && itemStack.m_41613_() == 1) {
                    FieldPacks.Worn worn = FieldPacks.state(serverPlayer);
                    if (!worn.worn.m_41619_()) {
                        FieldPacks.feedback(serverPlayer, "occupied");
                        return InteractionResultHolder.m_19100_(itemStack);
                    } else {
                        serverPlayer.m_21008_(interactionHand, ItemStack.f_41583_);
                        worn.worn = itemStack;
                        FieldPacks.persist(serverPlayer, worn);
                        serverPlayer.f_36095_.m_38946_();
                        FieldPacks.feedback(serverPlayer, "equip");
                        return InteractionResultHolder.m_19092_(ItemStack.f_41583_, false);
                    }
                } else {
                    return InteractionResultHolder.m_19100_(itemStack);
                }
            } else {
                return InteractionResultHolder.m_19098_(itemStack);
            }
        }

        @Override
        public void m_7373_(ItemStack itemStack, Level level, List<Component> list, TooltipFlag tooltipFlag) {
            list.add(Component.m_237110_("gui.shootermode.pack.hint", this.capacity));
        }
    }

    static final class Worn {
        ItemStack worn = ItemStack.f_41583_;

        static FieldPacks.Worn load(CompoundTag compoundTag) {
            FieldPacks.Worn wornx = new FieldPacks.Worn();
            ItemStack itemStack = ItemStack.m_41712_(compoundTag);
            if (FieldPacks.capacity(itemStack) > 0 && itemStack.m_41613_() == 1) {
                wornx.worn = itemStack;
            }

            return wornx;
        }
    }
}
