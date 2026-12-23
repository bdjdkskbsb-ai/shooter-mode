package dev.shootermode.survival;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** A physical, ordinary Minecraft item. One note is exactly one game credit. */
public final class CurrencyItems {
    public static final int STACK = 64;
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "shootermode");
    public static final RegistryObject<Item> BANKNOTE = ITEMS.register("banknote", () -> new Item(new Item.Properties().m_41487_(STACK)));

    private CurrencyItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    public static ItemStack notes(int count) {
        if (count < 1 || count > STACK) throw new IllegalArgumentException("Invalid note stack");
        return new ItemStack(BANKNOTE.get(), count);
    }

    /** Do not turn arbitrary tagged or oversized stacks into account credit. */
    public static boolean exact(ItemStack stack) {
        int count = stack.m_41613_();
        return count >= 1 && count <= STACK && !stack.m_41619_()
            && stack.m_150930_(BANKNOTE.get())
            && PersonalStock.write(stack).equals(PersonalStock.write(notes(count)));
    }
}
