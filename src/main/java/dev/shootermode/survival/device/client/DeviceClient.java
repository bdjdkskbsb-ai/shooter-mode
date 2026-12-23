package dev.shootermode.survival.device.client;

import com.google.gson.JsonObject;
import dev.shootermode.survival.device.SurvivalDevices;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT, bus = Bus.FORGE)
public final class DeviceClient {
    private static int requestToken;

    private DeviceClient() {
    }

    static int nextRadioToken() {
        requestToken = requestToken + 1 & 2147483647;
        return requestToken;
    }

    public static void receiveRadio(JsonObject jsonObject) {
        if (Minecraft.m_91087_().f_91080_ instanceof DeviceScreen.Radio radio) {
            radio.receive(jsonObject);
        }
    }

    public static void receiveReturn(JsonObject reply) {
        if(Minecraft.m_91087_().f_91080_ instanceof PdaReturnScreen screen) screen.receive(reply);
    }

    public static void receiveAccount(JsonObject reply) {
        Minecraft mc = Minecraft.m_91087_();
        if (mc.f_91080_ instanceof PdaMapScreen screen) screen.account.receive(mc, reply);
    }

    public static void receiveJournal(JsonObject jsonObject) {
        if (!PdaChatPanel.receiveJournal(jsonObject)) {
            PdaHandRenderer.receiveJournal(jsonObject);
            if (Minecraft.m_91087_().f_91080_ instanceof PdaMapScreen pdaMapScreen) {
                pdaMapScreen.receive(jsonObject);
            }
        }
    }

    @SubscribeEvent
    public static void onUse(RightClickItem rightClickItem) {
        if (open(rightClickItem)) {
            rightClickItem.setCancellationResult(InteractionResult.SUCCESS);
            rightClickItem.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseBlock(RightClickBlock rightClickBlock) {
        if (open(rightClickBlock)) {
            rightClickBlock.setCancellationResult(InteractionResult.SUCCESS);
            rightClickBlock.setCanceled(true);
        }
    }

    private static boolean open(PlayerInteractEvent playerInteractEvent) {
        if (!playerInteractEvent.getLevel().f_46443_) {
            return false;
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            if (playerInteractEvent.getEntity() == minecraft.f_91074_ && minecraft.f_91080_ == null) {
                ItemStack itemStack = playerInteractEvent.getItemStack();
                if (SurvivalDevices.isAtlas(itemStack)) {
                    List list = SurvivalDevices.readPda(itemStack);
                    PdaHandRenderer.raiseThenOpen(() -> minecraft.m_91152_(new PdaMapScreen(list)));
                    return true;
                } else if (itemStack.m_150930_(SurvivalDevices.RADIO.get())) {
                    minecraft.m_91152_(new DeviceScreen.Radio());
                    return true;
                } else {
                    return false;
                }
            } else {
                return false;
            }
        }
    }
}
