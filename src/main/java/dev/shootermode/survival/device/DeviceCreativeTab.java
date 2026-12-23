package dev.shootermode.survival.device;

import dev.shootermode.survival.CurrencyItems;
import dev.shootermode.survival.pack.FieldPacks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

public final class DeviceCreativeTab {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.f_279569_, "shootermode");
    private static final ResourceKey<CreativeModeTab> KEY = ResourceKey.m_135785_(Registries.f_279569_, new ResourceLocation("shootermode", "survival_devices"));

    private DeviceCreativeTab() {
    }

    public static void register(IEventBus iEventBus) {
        TABS.register(iEventBus);
        iEventBus.addListener(DeviceCreativeTab::buildContents);
    }

    static void buildContents(BuildCreativeModeTabContentsEvent buildCreativeModeTabContentsEvent) {
        if (KEY.equals(buildCreativeModeTabContentsEvent.getTabKey())) {
            buildCreativeModeTabContentsEvent.accept(SurvivalDevices.PDA);
            buildCreativeModeTabContentsEvent.accept(SurvivalDevices.CIVILIAN_TABLET);
            buildCreativeModeTabContentsEvent.accept(SurvivalDevices.RADIO);
            buildCreativeModeTabContentsEvent.accept(FieldPacks.FIELD);
            buildCreativeModeTabContentsEvent.accept(FieldPacks.EXPEDITION);
            buildCreativeModeTabContentsEvent.accept(CurrencyItems.BANKNOTE);
        }
    }

    static {
        TABS.register(
            "survival_devices",
            () -> CreativeModeTab.builder()
                .m_257941_(Component.m_237115_("itemGroup.shootermode.devices"))
                .m_257737_(() -> new ItemStack(SurvivalDevices.PDA.get()))
                .m_257652_()
        );
    }
}
