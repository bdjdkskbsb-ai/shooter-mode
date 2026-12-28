package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.shootermode.net.Net;
import dev.shootermode.survival.RestingRecoveryBody;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;

public final class RecoveryClient {
    private static final Set<Interaction> targets = Collections.newSetFromMap(new WeakHashMap<>());
    private static LocalPlayer deceased;
    private static int remaining;

    private RecoveryClient() {
    }

    public static void register() {
        RecoveryBodySettling.registerConfig();
        IEventBus iEventBus = MinecraftForge.EVENT_BUS;
        iEventBus.addListener(RecoveryClient::tick);
        iEventBus.addListener(RecoveryClient::logout);
        iEventBus.addListener(RecoveryClient::joined);
        iEventBus.addListener(RecoveryClient::left);
        iEventBus.addListener(RecoveryClient::render);
    }

    public static boolean receive(String string, String string1) {
        if ("recoverySettle".equals(string)) {
            RecoveryBodySettling.receive(Minecraft.m_91087_(),string1,targets);
            return true;
        }
        if (!"recovery".equals(string)) {
            return false;
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            if ("dead".equals(string1)) {
                deceased = minecraft.f_91074_;
                remaining = 80;
            } else if ("prompt".equals(string1)
                && minecraft.f_91074_ != null
                && !ClientState.inMatch()
                && !(minecraft.f_91080_ instanceof PrepPauseScreen)
                && !PrepPauseScreen.settingsActive(minecraft)
                && !(minecraft.f_91080_ instanceof SurvivalSetupScreen.Transition)
                && !(minecraft.f_91080_ instanceof SurvivalShopScreen survivalShopScreen && survivalShopScreen.protectedPrep)) {
                Net.toServer("recovery", "resume");
            }

            return true;
        }
    }

    static void step(Minecraft minecraft) {
        if (remaining > 0) {
            LocalPlayer localPlayer = minecraft.f_91074_;
            if (--remaining > 0 && localPlayer != null && localPlayer == deceased && !ClientState.inMatch()) {
                if (localPlayer.m_21224_() && minecraft.f_91080_ != null && minecraft.f_91080_.getClass() == DeathScreen.class) {
                    remaining = 0;
                    deceased = null;
                    localPlayer.m_7583_();
                    minecraft.m_91152_(null);
                }
            } else {
                remaining = 0;
                deceased = null;
            }
        }
    }

    private static void tick(ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == Phase.END) {
            Minecraft mc=Minecraft.m_91087_();
            step(mc);
            PrepPauseScreen.maintainSettings(mc);
            RecoveryBodySettling.maintain(mc,System.nanoTime());
        }
    }

    private static void logout(LoggingOut loggingOut) {
        PrepPauseScreen.clearSettings();
        targets.clear();
        RecoveryBodySettling.reset();
        deceased = null;
        remaining = 0;
    }

    private static void joined(EntityJoinLevelEvent entityJoinLevelEvent) {
        if (entityJoinLevelEvent.getLevel() instanceof ClientLevel && entityJoinLevelEvent.getEntity() instanceof Interaction interaction) {
            targets.add(interaction);
        }
    }

    private static void left(EntityLeaveLevelEvent entityLeaveLevelEvent) {
        if (entityLeaveLevelEvent.getLevel() instanceof ClientLevel && entityLeaveLevelEvent.getEntity() instanceof Interaction interaction) {
            targets.remove(interaction);
            RecoveryBodySettling.left(interaction);
        }
    }

    private static void render(RenderLevelStageEvent renderLevelStageEvent) {
        if (renderLevelStageEvent.getStage() == Stage.AFTER_ENTITIES && !targets.isEmpty()) {
            Minecraft minecraft = Minecraft.m_91087_();
            if (minecraft.f_91073_ != null && minecraft.f_91074_ != null && !ClientState.inMatch() && FieldUiState.activeGame(minecraft)) {
                PoseStack poseStack = renderLevelStageEvent.getPoseStack();
                Camera camera = renderLevelStageEvent.getCamera();
                Vec3 vec3 = camera.m_90583_();
                long now=System.nanoTime();
                RecoveryBodySettling.maintain(minecraft,now);

                for (Interaction interaction : targets) {
                    if (!interaction.m_213877_()
                        && interaction.m_9236_() == minecraft.f_91073_
                        && !(minecraft.f_91074_.m_20280_(interaction) > 2304.0)
                        && interaction.m_7770_() != null) {
                        var axis=RestingRecoveryBody.visualAxis(interaction);
                        if(axis!=null) {
                            if(renderLevelStageEvent.getFrustum().m_113029_(interaction.m_20191_()))
                                RecoveryBodyVisual.render(minecraft,interaction,axis,poseStack,camera,vec3,
                                    RecoveryBodySettling.fraction(interaction,now));
                        } else if("Рюкзак · ПКМ".equals(interaction.m_7770_().getString()))
                            RecoveryPackVisual.render(minecraft, interaction, poseStack, camera, vec3);
                    }
                }
            }
        }
    }
}
