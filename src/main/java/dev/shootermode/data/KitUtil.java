package dev.shootermode.data;

import dev.shootermode.game.GameManager;
import dev.shootermode.survival.pack.FieldLoadout;
import net.minecraft.server.level.ServerPlayer;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public final class KitUtil {
    private KitUtil() {
    }

    public static ClassDef.KitEntry entry(int i, ItemStack itemStack) {
        return new ClassDef.KitEntry(i, itemStack.m_41739_(new CompoundTag()).toString());
    }

    public static ItemStack decode(String string) {
        try {
            return ItemStack.m_41712_(TagParser.m_129359_(string));
        } catch (RuntimeException | CommandSyntaxException commandSyntaxException) {
            return ItemStack.f_41583_;
        }
    }

    public static ItemStack make(String string, int i) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(string));
        return item != null && item != Items.f_41852_ ? new ItemStack(item, i) : ItemStack.f_41583_;
    }

    public static List<ClassDef.KitEntry> capture(Player player) {
        ArrayList arrayList = new ArrayList();
        Inventory inventory = player.m_150109_();

        for (int i = 0; i < inventory.m_6643_(); i++) {
            ItemStack itemStack = inventory.m_8020_(i);
            if (!itemStack.m_41619_()) {
                arrayList.add(entry(i, itemStack));
            }
        }

        return arrayList;
    }

    public static void give(Player player, ClassDef classDef) {
        Inventory inventory = player.m_150109_();
        inventory.m_6211_();

        for (ClassDef.KitEntry kitEntry : classDef.kit) {
            ItemStack itemStack = decode(kitEntry.nbt);
            if (!itemStack.m_41619_() && !Settings.bannedItems.contains(ForgeRegistries.ITEMS.getKey(itemStack.m_41720_()).toString())) {
                if (kitEntry.slot >= 0 && kitEntry.slot < inventory.m_6643_()) {
                    inventory.m_6836_(kitEntry.slot, itemStack);
                } else {
                    inventory.m_36054_(itemStack);
                }
            }
        }

        if (player instanceof ServerPlayer server && GameManager.data(server) != null) FieldLoadout.arrange(server, true);
        inventory.f_35977_ = 0;
        player.f_36095_.m_38946_();
    }

    public static List<String> summary(ClassDef classDef) {
        ArrayList arrayList = new ArrayList();

        for (ClassDef.KitEntry kitEntry : classDef.kit) {
            ItemStack itemStack = decode(kitEntry.nbt);
            if (!itemStack.m_41619_()) {
                arrayList.add(itemStack.m_41613_() + " × " + itemStack.m_41786_().getString());
            }
        }

        return arrayList;
    }
}
