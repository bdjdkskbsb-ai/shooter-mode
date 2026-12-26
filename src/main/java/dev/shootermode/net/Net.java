package dev.shootermode.net;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.shootermode.ShooterMod;
import dev.shootermode.client.ClientHandler;
import dev.shootermode.game.AdminActions;
import dev.shootermode.game.GameManager;
import dev.shootermode.survival.FieldMovement;
import dev.shootermode.survival.RecoveryLoot;
import dev.shootermode.survival.Reentry;
import dev.shootermode.survival.SurvivalLaunch;
import dev.shootermode.survival.VoluntaryReturn;
import dev.shootermode.survival.device.FieldDeviceSlots;
import dev.shootermode.survival.device.RadioBroadcasts;
import dev.shootermode.survival.journal.ExplorationJournal;
import dev.shootermode.survival.journal.PdaAccountServer;
import dev.shootermode.survival.lean.LeanServer;
import dev.shootermode.survival.npc.SurvivorDialogue;
import dev.shootermode.survival.pack.BoardTransfer;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldPacks;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String VERSION = "47";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("shootermode", "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Net() {
    }

    public static void init() {
        Reentry.register();
        VoluntaryReturn.register();
        BoardTransfer.register();
        FieldMovement.register();
        LeanServer.register();
        FieldDeviceSlots.register();
        RecoveryLoot.register();
        CH.registerMessage(0, Net.S2C.class, Net.S2C::encode, Net.S2C::decode, Net.S2C::handle);
        CH.registerMessage(1, Net.C2S.class, Net.C2S::encode, Net.C2S::decode, Net.C2S::handle);
    }

    public static void toPlayer(ServerPlayer serverPlayer, String string, String string1) {
        CH.send(PacketDistributor.PLAYER.with(() -> serverPlayer), new Net.S2C(string, string1));
    }

    public static void toServer(String string, String string1) {
        CH.sendToServer(new Net.C2S(string, string1));
    }

    public record C2S(String type, String json) {
        static void encode(Net.C2S c2S, FriendlyByteBuf friendlyByteBuf) {
            friendlyByteBuf.m_130072_(c2S.type, 64);
            friendlyByteBuf.m_130072_(c2S.json, 30000);
        }

        static Net.C2S decode(FriendlyByteBuf friendlyByteBuf) {
            return new Net.C2S(friendlyByteBuf.m_130136_(64), friendlyByteBuf.m_130136_(30000));
        }

        static void handle(Net.C2S c2S, Supplier<Context> supplier) {
            ServerPlayer serverPlayer = ((Context)supplier.get()).getSender();
            ((Context)supplier.get()).enqueueWork(() -> {
                // The independent preparation-lobby channel never reaches unrelated gameplay handlers.
                if ("survivalLobbyReset".equals(c2S.type)) {
                    if (serverPlayer!=null && !Reentry.receive(serverPlayer,c2S.type,c2S.json))
                        dev.shootermode.survival.PrepLobby.receiveReset(serverPlayer,c2S.json);
                    return;
                }
                if ("survivalLobby".equals(c2S.type)) {
                    if (serverPlayer!=null && !Reentry.receive(serverPlayer,c2S.type,c2S.json))
                        dev.shootermode.survival.PrepLobby.receive(serverPlayer,c2S.json);
                    return;
                }
                if ("recoveryDeploy".equals(c2S.type)) {
                    if (serverPlayer != null && c2S.json.length() <= 120 && !Reentry.receive(serverPlayer,c2S.type,c2S.json)) {
                        try { dev.shootermode.survival.RecoveryLoot.receiveDeploy(serverPlayer, JsonParser.parseString(c2S.json).getAsJsonObject()); }
                        catch (RuntimeException ignored) { }
                    }
                    return;
                }
                if ("recoveryLoot".equals(c2S.type)) {
                    if (serverPlayer != null && c2S.json.length() <= 256 && !Reentry.receive(serverPlayer,c2S.type,c2S.json)) {
                        try { dev.shootermode.survival.RecoveryMenu.receive(serverPlayer, JsonParser.parseString(c2S.json).getAsJsonObject()); }
                        catch (RuntimeException ignored) { }
                    }
                    return;
                }
                if (!Reentry.receive(serverPlayer, c2S.type, c2S.json)
                    && !VoluntaryReturn.receive(serverPlayer,c2S.type,c2S.json)) {
                    if (!BoardTransfer.receive(serverPlayer, c2S.type, c2S.json)) {
                        if (!FieldMovement.receive(serverPlayer, c2S.type, c2S.json)) {
                            if (!LeanServer.receive(serverPlayer, c2S.type, c2S.json)) {
                                if (!FieldDeviceSlots.receive(serverPlayer, c2S.type, c2S.json)) {
                                    if (serverPlayer != null) {
                                        try {
                                            JsonObject jsonObject = c2S.json.isEmpty() ? new JsonObject() : JsonParser.parseString(c2S.json).getAsJsonObject();
                                            if ("fieldGrid".equals(c2S.type)) {
                                                FieldGrid.receive(serverPlayer, jsonObject);
                                                return;
                                            }

                                            String string = c2S.type;
                                            switch (string) {
                                                case "choose":
                                                    GameManager.onChoose(serverPlayer, jsonObject);
                                                    break;
                                                case "npcDialogue":
                                                    SurvivorDialogue.receive(serverPlayer, jsonObject);
                                                    break;
                                                case "survivalCatalogRead":
                                                    dev.shootermode.survival.CatalogBrowse.receive(serverPlayer,jsonObject);
                                                    break;
                                                case "survivalChoose":
                                                    SurvivalLaunch.choose(serverPlayer, jsonObject);
                                                    break;
                                                case "survivalPack":
                                                    FieldPacks.receive(serverPlayer, jsonObject);
                                                    break;
                                                case "survivalRadio":
                                                    RadioBroadcasts.receive(serverPlayer, jsonObject);
                                                    break;
                                                case "journal":
                                                    ExplorationJournal.receive(serverPlayer, jsonObject);
                                                    break;
                                                case "pdaAccount":
                                                    PdaAccountServer.receive(serverPlayer, jsonObject);
                                                    break;
                                                case "revive":
                                                    GameManager.onReviveHold(serverPlayer, jsonObject);
                                                    break;
                                                case "admin":
                                                    AdminActions.handle(serverPlayer, jsonObject);
                                                    break;
                                                default:
                                                    ShooterMod.LOGGER.warn("Неизвестный пакет C2S: {}", c2S.type);
                                            }
                                        } catch (RuntimeException runtimeException) {
                                            ShooterMod.LOGGER.error("Ошибка обработки пакета " + c2S.type, (Throwable)runtimeException);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            });
            ((Context)supplier.get()).setPacketHandled(true);
        }
    }

    public record S2C(String type, String json) {
        static void encode(Net.S2C s2C, FriendlyByteBuf friendlyByteBuf) {
            friendlyByteBuf.m_130072_(s2C.type, 64);
            friendlyByteBuf.m_130072_(s2C.json, 524288);
        }

        static Net.S2C decode(FriendlyByteBuf friendlyByteBuf) {
            return new Net.S2C(friendlyByteBuf.m_130136_(64), friendlyByteBuf.m_130136_(524288));
        }

        static void handle(Net.S2C s2C, Supplier<Context> supplier) {
            ((Context)supplier.get()).enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHandler.handle(s2C.type, s2C.json)));
            ((Context)supplier.get()).setPacketHandled(true);
        }
    }
}
