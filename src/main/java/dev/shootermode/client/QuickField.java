package dev.shootermode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.InputEvent.Key;
import net.minecraftforge.client.event.InputEvent.MouseScrollingEvent;
import net.minecraftforge.client.event.RenderGuiEvent.Post;
import net.minecraftforge.client.event.ScreenEvent.Opening;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

final class QuickField {
    static final KeyMapping KEY = new KeyMapping("key.shootermode.quick_field", 71, "key.categories.shootermode");
    private static LocalPlayer owner;
    private static QuickField.Choice candidate;
    private static boolean heldBefore;
    private static boolean blocked;
    private static float scroll;
    private static final int PANEL = -350806760;
    private static final int EDGE = -10984363;
    private static final int ACCENT = -614066;
    private static final int TEXT = -987416;
    private static final int MUTED = -4274505;

    private QuickField() {
    }

    private static String text(String string) {
        return Component.m_237115_("gui.shootermode.grenades." + string).getString();
    }

    static void keys(RegisterKeyMappingsEvent registerKeyMappingsEvent) {
        registerKeyMappingsEvent.register(KEY);
        SurvivalControls.keys(registerKeyMappingsEvent);
    }

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(QuickField::tick);
        MinecraftForge.EVENT_BUS.addListener(QuickField::wheel);
        MinecraftForge.EVENT_BUS.addListener(QuickField::key);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, QuickField::opening);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, QuickField::pvpRender);
    }

    private static boolean active(Minecraft minecraft) {
        return minecraft.f_91080_ == null
            && !minecraft.f_91066_.f_92062_
            && minecraft.m_91294_()
            && minecraft.f_91074_ != null
            && minecraft.m_91288_() == minecraft.f_91074_
            && minecraft.m_91268_().m_85445_() >= 218
            && minecraft.m_91268_().m_85446_() >= 124
            && FieldHud.visuals(minecraft)
            && FieldUiState.enabled(minecraft)
            && (!"ENDING".equals(ClientState.str("st")) || !ClientState.inMatch());
    }

    private static KeyMapping trigger(Minecraft minecraft) {
        return SurvivalControls.scheme(minecraft) ? SurvivalControls.GRENADES : KEY;
    }

    private static boolean down(Minecraft minecraft) {
        KeyMapping keyMapping = trigger(minecraft);
        return (!SurvivalControls.scheme(minecraft) || !SurvivalControls.occupied(keyMapping)) && keyMapping.m_90857_();
    }

    static int group(ItemStack itemStack) {
        if (!itemStack.m_41619_() && FieldHud.kind(itemStack) == 2) {
            ResourceLocation resourceLocation = ForgeRegistries.ITEMS.getKey(itemStack.m_41720_());
            return resourceLocation == null || !resourceLocation.m_135815_().contains("40mm") && !resourceLocation.m_135815_().contains("shell") ? 0 : -1;
        } else {
            return -1;
        }
    }

    private static List<QuickField.Choice> choices(LocalPlayer localPlayer) {
        Inventory inventory = localPlayer.m_150109_();
        ArrayList arrayList = new ArrayList(9);

        for (int i = 0; i < 9; i++) {
            ItemStack itemStack = inventory.m_8020_(i);
            if (group(itemStack) >= 0) {
                arrayList.add(new QuickField.Choice(i, itemStack));
            }
        }

        return arrayList;
    }

    private static void clear() {
        owner = null;
        candidate = null;
        scroll = 0.0F;
    }

    private static void key(Key key) {
        Minecraft minecraft = Minecraft.m_91087_();
        KeyMapping keyMapping = trigger(minecraft);
        if (keyMapping.m_90832_(key.getKey(), key.getScanCode())) {
            if (key.getAction() == 0) {
                step(minecraft, false, active(minecraft));
            } else if (key.getAction() == 1 && active(minecraft) && keyMapping.isConflictContextAndModifierActive()) {
                if (!SurvivalControls.scheme(minecraft) || !SurvivalControls.occupied(keyMapping)) {
                    if (!SurvivalControls.scheme(minecraft) && SurvivalControls.same(keyMapping, minecraft.f_91066_.f_92092_)) {
                        while (minecraft.f_91066_.f_92092_.m_90859_()) {
                        }
                    }

                    step(minecraft, true, true);
                }
            }
        }
    }

    private static void opening(Opening opening) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (opening.getNewScreen() != null && (owner != null || down(minecraft))) {
            clear();
            blocked = true;
        }
    }

    private static void tick(ClientTickEvent clientTickEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (clientTickEvent.phase == Phase.START) {
            if (!SurvivalControls.scheme(minecraft) && active(minecraft) && SurvivalControls.same(KEY, minecraft.f_91066_.f_92092_)) {
                while (minecraft.f_91066_.f_92092_.m_90859_()) {
                }
            }
        } else {
            step(minecraft, down(minecraft), active(minecraft));

            while (KEY.m_90859_()) {
            }

            while (SurvivalControls.GRENADES.m_90859_()) {
            }
        }
    }

    static void update(Minecraft minecraft, boolean bl) {
        step(minecraft, bl, active(minecraft));
    }

    static void step(Minecraft minecraft, boolean bl, boolean bl1) {
        LocalPlayer localPlayer = minecraft.f_91074_;
        if (bl1 && localPlayer != null && (owner == null || owner == localPlayer)) {
            if (!bl) {
                if (heldBefore
                    && !blocked
                    && owner == localPlayer
                    && candidate != null
                    && !localPlayer.m_6117_()
                    && !minecraft.f_91066_.f_92095_.m_90857_()
                    && !minecraft.f_91066_.f_92096_.m_90857_()) {
                    Inventory inventory = localPlayer.m_150109_();
                    if (inventory.m_8020_(candidate.slot) == candidate.stack && group(candidate.stack) >= 0) {
                        inventory.f_35977_ = candidate.slot;
                    }
                }

                clear();
                blocked = false;
            } else if (!blocked && !heldBefore) {
                owner = localPlayer;
                var list = choices(localPlayer);
                int i = localPlayer.m_150109_().f_35977_;
                if (!list.isEmpty()) {
                    candidate = list.stream().filter(choice -> choice.slot() == i).findFirst().orElse((QuickField.Choice)list.get(0));
                }
            }

            heldBefore = bl;
        } else {
            clear();
            blocked = bl;
            heldBefore = bl;
        }
    }

    static boolean cycle(Minecraft minecraft, double d) {
        if (owner != null && owner == minecraft.f_91074_ && !blocked && Double.isFinite(d) && d != 0.0) {
            var list = choices(owner);
            if (list.isEmpty()) {
                return false;
            } else {
                scroll = (float)Math.max(-9.0, Math.min(9.0, scroll + d));
                int i = (int)scroll;
                if (i != 0) {
                    scroll -= i;
                    int j = list.indexOf(candidate);
                    if (j < 0) {
                        j = i > 0 ? 0 : -1;
                    }

                    candidate = (QuickField.Choice)list.get(Math.floorMod(j - i, list.size()));
                }

                return true;
            }
        } else {
            return false;
        }
    }

    private static void wheel(MouseScrollingEvent mouseScrollingEvent) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (active(minecraft) && down(minecraft)) {
            step(minecraft, true, true);
            if (cycle(minecraft, mouseScrollingEvent.getScrollDelta())) {
                mouseScrollingEvent.setCanceled(true);
            }
        }
    }

    static boolean visible(Minecraft minecraft) {
        return owner != null && minecraft.f_91074_ == owner && !blocked && down(minecraft) && active(minecraft);
    }

    private static void pvpRender(Post post) {
        Minecraft minecraft = Minecraft.m_91087_();
        if (ClientState.inMatch()) {
            GuiGraphics guiGraphics = post.getGuiGraphics();
            render(minecraft, guiGraphics, minecraft.f_91062_, guiGraphics.m_280182_(), guiGraphics.m_280206_());
        }
    }

    static void render(Minecraft minecraft, GuiGraphics guiGraphics, Font font, int i, int j) {
        if (visible(minecraft)) {
            var list = choices(owner);
            int k = Math.min(210, i - 20);
            byte b = 0;
            byte c = 0;
            FieldDisplay.Box box = FieldDisplay.wheel(minecraft, i, j);
            PoseStack poseStack = guiGraphics.m_280168_();
            poseStack.m_85836_();

            try {
                poseStack.m_85837_(box.x(), box.y(), 0.0);
                poseStack.m_85841_((float)box.w() / k, box.h() / 46.0F, 1.0F);
                TerminalUi.panel(guiGraphics, b, c, k, 46, -350806760, -10984363);
                TerminalUi.label(guiGraphics, font, text("title"), b + 7, c + 4, k - 14, -614066);
                int l = b + 7;

                for (QuickField.Choice choice : list) {
                    if (choice.equals(candidate)) {
                        guiGraphics.m_280509_(l, c + 31, l + 15, c + 32, -614066);
                    }

                    guiGraphics.m_280480_(choice.stack, l, c + 14);
                    guiGraphics.m_280370_(font, choice.stack, l, c + 14);
                    l += Math.min(20, (k - 14) / Math.max(1, list.size()));
                }

                String string = text(list.isEmpty() ? "empty" : (list.size() == 1 ? "release" : "cycle"));
                TerminalUi.label(guiGraphics, font, string, b + 7, c + 34, k - 14, list.isEmpty() ? -4274505 : -987416);
            } finally {
                poseStack.m_85849_();
            }
        }
    }

    private record Choice(int slot, ItemStack stack) {
    }
}
