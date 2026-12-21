package dev.shootermode.survival.device.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(modid = "shootermode", value = Dist.CLIENT, bus = Bus.FORGE)
public final class FieldRadioAudio {
    private static Screen owner;
    private static SimpleSoundInstance playing;
    private static String queued;
    private static int delay;

    private FieldRadioAudio() {
    }

    static boolean known(String string) {
        return "cache".equals(string) || "post".equals(string);
    }

    static void replay(String string) {
        playRadio(string, false);
    }

    static void playRadio(String string, boolean bl) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91080_ != null && minecraft.f_91074_ != null) {
            stopAll(minecraft);
            owner = minecraft.f_91080_;
            if (!known(string)) {
                play(minecraft, "radio_noise", SoundSource.AMBIENT, 0.55F, 1.0F);
            } else if (bl) {
                play(minecraft, "radio_capture", SoundSource.AMBIENT, 0.66F, 1.0F);
                delay = 8;
                queued = string;
            } else {
                play(minecraft, "radio_" + string, SoundSource.VOICE, 0.85F, 1.0F);
            }
        }
    }

    public static void murmur(Screen screen, UUID uUID) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (minecraft.f_91074_ != null && screen == minecraft.f_91080_ && uUID != null) {
            stopAll(minecraft);
            owner = screen;
            int i = uUID.hashCode();
            play(minecraft, "npc_murmur_" + (Math.floorMod(i, 3) + 1), SoundSource.VOICE, 0.25F, 0.87F + Math.floorMod(i >>> 3, 21) / 100.0F);
        }
    }

    public static void stop(Screen screen) {
        if (owner == screen) {
            stopAll(Minecraft.m_91087_());
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent clientTickEvent) {
        if (clientTickEvent.phase == Phase.END && owner != null) {
            Minecraft minecraft = Minecraft.m_91087_();
            if (minecraft.f_91080_ == owner && minecraft.f_91074_ != null) {
                if (queued != null && --delay <= 0) {
                    String string = queued;
                    queued = null;
                    if (playing != null) {
                        minecraft.m_91106_().m_120399_(playing);
                    }

                    play(minecraft, "radio_" + string, SoundSource.VOICE, 0.85F, 1.0F);
                }
            } else {
                stopAll(minecraft);
            }
        }
    }

    private static void play(Minecraft minecraft, String string, SoundSource soundSource, float f, float g) {
        playing = new SimpleSoundInstance(
            new ResourceLocation("shootermode", string), soundSource, f, g, RandomSource.m_216327_(), false, 0, Attenuation.NONE, 0.0, 0.0, 0.0, true
        );
        minecraft.m_91106_().m_120367_(playing);
    }

    private static void stopAll(Minecraft minecraft) {
        if (playing != null) {
            minecraft.m_91106_().m_120399_(playing);
        }

        playing = null;
        queued = null;
        delay = 0;
        owner = null;
    }
}
