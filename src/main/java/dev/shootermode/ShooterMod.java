package dev.shootermode;

import com.mojang.logging.LogUtils;
import dev.shootermode.client.ClientBootstrap;
import dev.shootermode.data.ClassStore;
import dev.shootermode.data.MapData;
import dev.shootermode.data.Settings;
import dev.shootermode.game.GameEvents;
import dev.shootermode.game.MapRestore;
import dev.shootermode.net.Net;
import dev.shootermode.survival.CurrencyItems;
import dev.shootermode.survival.device.DeviceCreativeTab;
import dev.shootermode.survival.device.SurvivalDevices;
import dev.shootermode.survival.npc.SurvivorNpcTypes;
import dev.shootermode.survival.pack.FieldPacks;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod("shootermode")
public class ShooterMod {
    public static final String MODID = "shootermode";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ShooterMod() {
        IEventBus iEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        iEventBus.addListener(this::commonSetup);
        SurvivalDevices.register(iEventBus);
        CurrencyItems.register(iEventBus);
        FieldPacks.register(iEventBus);
        dev.shootermode.survival.SealedRecoveryBackpack.register(iEventBus);
        dev.shootermode.survival.RecoveryMenu.register(iEventBus);
        DeviceCreativeTab.register(iEventBus);
        SurvivorNpcTypes.register(iEventBus);
        MinecraftForge.EVENT_BUS.register(GameEvents.class);
        MinecraftForge.EVENT_BUS.register(MapRestore.class);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientBootstrap.init(iEventBus));
    }

    private void commonSetup(FMLCommonSetupEvent fMLCommonSetupEvent) {
        Settings.load();
        Net.init();
    }

    public static void loadServerData(MinecraftServer minecraftServer) {
        Settings.load();
        ClassStore.load();
        MapData.load(minecraftServer);
    }
}
