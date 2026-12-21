package dev.shootermode.survival;

import com.google.gson.JsonObject;
import dev.shootermode.survival.pack.BoardMenu;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

public final class FieldTrade {
    private static final Set<String> BUY = Set.of("bread", "ration", "med", "wrap", "light");
    private static final Map<ServerPlayer, FieldTrade.Quote> offers = Collections.synchronizedMap(new WeakHashMap<>());

    private FieldTrade() {
    }

    public static void clear(ServerPlayer serverPlayer) {
        offers.remove(serverPlayer);
    }

    private static String id(ItemStack itemStack) {
        ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
        return resourceLocation == null ? "" : resourceLocation.toString();
    }

    static int bid(ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41613_() <= Math.min(itemStack.m_41741_(), 127)) {
            String string = id(itemStack);

            for (StarterShop.Offer offer : StarterShop.all()) {
                if (BUY.contains(offer.id()) && offer.item().equals(string) && offer.units() >= 1) {
                    ItemStack itemStack1 = StarterShop.make(offer, 1);
                    if (!itemStack1.m_41619_()
                        && ItemStack.m_150942_(itemStack1, itemStack)
                        && PersonalStock.write(itemStack1).equals(PersonalStock.write(itemStack.m_255036_(1)))) {
                        return offer.price() / offer.units() / 4;
                    }

                    return 0;
                }
            }

            return 0;
        } else {
            return 0;
        }
    }

    public static void describe(ServerPlayer serverPlayer, JsonObject jsonObject, long l) {
        clear(serverPlayer);
        if (FieldIncome.allowed(serverPlayer) && serverPlayer.f_36096_ == serverPlayer.f_36095_) {
            int i = FieldIncome.balance(serverPlayer);
            int[] j = new int[45];
            JsonObject jsonObject1 = new JsonObject();

            for (int k = 0; k < 36; k++) {
                Slot slot = PersonalStock.owned(serverPlayer, k);
                if (slot != null && slot.m_8010_(serverPlayer)) {
                    ItemStack itemStack = slot.m_7993_();
                    int m = bid(itemStack);
                    if (m >= 1) {
                        int n = k < 9 ? k + 36 : k;
                        j[n] = m;
                        JsonObject jsonObject2 = new JsonObject();
                        jsonObject2.addProperty("price", m);
                        jsonObject2.addProperty("name", id(itemStack));
                        jsonObject2.addProperty("n", itemStack.m_41613_());
                        jsonObject1.add(Integer.toString(n), jsonObject2);
                    }
                }
            }

            offers.put(serverPlayer, new FieldTrade.Quote(l, i, j));
            jsonObject.addProperty("balance", i);
            jsonObject.addProperty("room", 99999 - i);
            jsonObject.add("bids", jsonObject1);
        }
    }

    public static boolean sell(ServerPlayer serverPlayer, BoardMenu boardMenu, long l, int i, int j, ItemStack itemStack) {
        FieldTrade.Quote quote = offers.remove(serverPlayer);
        if (quote != null
            && quote.revision == l
            && FieldIncome.allowed(serverPlayer)
            && boardMenu.personal()
            && i >= 9
            && i <= 44
            && j >= 1
            && j <= 127
            && serverPlayer.f_36096_ == serverPlayer.f_36095_
            && !serverPlayer.m_6117_()
            && serverPlayer.f_36095_.m_142621_().m_41619_()) {
            int k = boardMenu.raw(i);
            Slot slot = PersonalStock.owned(serverPlayer, k);
            if (slot != null && slot == serverPlayer.f_36095_.m_38853_(i) && slot.m_8010_(serverPlayer)) {
                ItemStack itemStack1 = slot.m_7993_();
                if (!itemStack1.m_41619_() && itemStack1.m_41613_() >= j && PersonalStock.write(itemStack1).equals(PersonalStock.write(itemStack))) {
                    int m = bid(itemStack1);
                    int n = FieldIncome.balance(serverPlayer);
                    long o = (long)m * j;
                    if (n == quote.cash && m == quote.unit[i] && o > 0L && o <= 99999 - n) {
                        CompoundTag compoundTag = FieldIncome.saved(serverPlayer).m_6426_();
                        CompoundTag compoundTag1 = compoundTag.m_6426_();
                        compoundTag1.m_128405_("shootermode_survival_credit_v2", n + (int)o);
                        ItemStack itemStack2 = PersonalStock.left(itemStack1, j);
                        Inventory inventory = serverPlayer.m_150109_();
                        boolean bl = false;

                        boolean bl1;
                        try {
                            inventory.m_6836_(k, itemStack2.m_41777_());
                            if (!PersonalStock.write(slot.m_7993_()).equals(PersonalStock.write(itemStack2))
                                || !FieldIncome.saved(serverPlayer).equals(compoundTag)) {
                                return false;
                            }

                            serverPlayer.getPersistentData().m_128365_("PlayerPersisted", compoundTag1);
                            bl = true;
                            bl1 = true;
                        } catch (RuntimeException runtimeException) {
                            return false;
                        } finally {
                            if (!bl) {
                                inventory.m_6836_(k, itemStack1);
                            }
                        }

                        return bl1;
                    } else {
                        return false;
                    }
                } else {
                    return false;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    private record Quote(long revision, int cash, int[] unit) {
    }
}
