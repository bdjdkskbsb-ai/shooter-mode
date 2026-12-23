package dev.shootermode.survival.npc;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** A small one-way snapshot. Joining clients get the original start tick, never a new flight. */
@Mod.EventBusSubscriber(modid = "shootermode", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SupplyDropSync {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        ResourceLocation.m_135820_("shootermode:supply_drop"), () -> VERSION, VERSION::equals, VERSION::equals);

    private SupplyDropSync() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent event) {
        CHANNEL.registerMessage(0, Flight.class, Flight::encode, Flight::decode, Flight::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(ServerLevel level, BlockPos site, long start) {
        for (ServerPlayer player : level.m_6907_()) {
            if (start < 0 || site.m_203195_(player.m_20182_(), 112)) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Flight(site, start));
            }
        }
    }

    record Flight(BlockPos site, long start) {
        static void encode(Flight flight, FriendlyByteBuf out) {
            out.m_130064_(flight.site);
            out.writeLong(flight.start);
        }

        static Flight decode(FriendlyByteBuf in) {
            return new Flight(in.m_130135_(), in.readLong());
        }

        static void handle(Flight flight, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SupplyDropView.receive(flight)));
            context.setPacketHandled(true);
        }
    }
}
