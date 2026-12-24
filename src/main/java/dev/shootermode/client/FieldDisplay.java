package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RenderGuiEvent.Post;

final class FieldDisplay {
    private static final FieldDisplay.Box NONE = new FieldDisplay.Box(-10000, -10000, 0, 0);
    private FieldDisplay() {
    }

    static int panelWidth(int i, int j) {
        return i >= 192 && j >= 120 ? Math.min(164, i / 2 - 10) : 0;
    }

    static FieldDisplay.Layout plan(int i, int j, boolean bl, int k, int l, boolean bl1) {
        FieldDisplay.Box box = bl ? new FieldDisplay.Box(i + k - 158, j + l - 66, 130, 68) : NONE;
        int m = panelWidth(i, j);
        if (m <= 0) {
            return new FieldDisplay.Layout(box, NONE, NONE, false);
        } else {
            FieldDisplay.Box box1 = new FieldDisplay.Box(7, j - 41, m, 35);
            boolean bl2 = false;
            if (box.overlaps(box1)) {
                int n = box.x - 10;
                if (n >= 84) {
                    box1 = new FieldDisplay.Box(7, j - 41, Math.min(n, m), 35);
                } else if (n >= 42) {
                    box1 = new FieldDisplay.Box(7, j - 60, Math.min(n, m), 54);
                    bl2 = true;
                } else {
                    int o = box.y - 39;
                    if (o >= 2) {
                        box1 = new FieldDisplay.Box(7, o, m, 35);
                    } else if (j - box.bottom() >= 39) {
                        box1 = new FieldDisplay.Box(7, box.bottom() + 2, m, 35);
                    } else if (box.y >= j - box.bottom()) {
                        box1 = new FieldDisplay.Box(7, 1, m, Math.min(35, box.y - 2));
                    } else {
                        box1 = new FieldDisplay.Box(7, box.bottom() + 1, m, Math.min(35, j - box.bottom() - 2));
                    }
                }
            }

            FieldDisplay.Box box2 = new FieldDisplay.Box(7, box1.y - 21, 126, 17);
            if (!bl1 || box2.y < 32 || i < 274 || box.overlaps(box2)) {
                box2 = NONE;
            }

            return new FieldDisplay.Layout(box, box1, box2, bl2);
        }
    }

    static FieldDisplay.Layout plan(Minecraft minecraft, int i, int j) {
        LocalPlayer localPlayer = minecraft.f_91074_;
        boolean bl = localPlayer != null && FieldHud.equipped(localPlayer.m_150109_(), localPlayer.m_21206_()).reservesAmmoHud();
        return plan(i, j, bl, SideEquipmentRail.dx(), SideEquipmentRail.dy(), !ClientState.inMatch());
    }

    static FieldDisplay.Box wheel(Minecraft minecraft, int i, int j) {
        int k = Math.min(i - 20, 210);
        FieldDisplay.Layout layout = plan(minecraft, i, j);
        int l = (i - k) / 2;

        for (int m = j - 52; m >= 3; m -= 3) {
            FieldDisplay.Box box = new FieldDisplay.Box(l, m, k, 46);
            if (!box.overlaps(layout.nativePanel) && !box.overlaps(layout.status)) {
                return box;
            }
        }

        for (int p = j - 52; p >= 3; p -= 3) {
            FieldDisplay.Box box2 = new FieldDisplay.Box(l, p, k, 46);
            if (!box2.overlaps(layout.nativePanel)) {
                return box2;
            }
        }

        FieldDisplay.Box box1 = layout.nativePanel();
        boolean bl = box1.y > j - box1.bottom();
        int n = Math.min(46, Math.max(1, (bl ? box1.y : j - box1.bottom()) - 4));
        int o = (int)Math.floor(k * n / 46.0F);
        return new FieldDisplay.Box((i - o) / 2, bl ? 2 : j - n - 2, o, n);
    }

    static void render(Post post) {
        Minecraft minecraft = Minecraft.m_91087_();
        draw(minecraft, post.getGuiGraphics());
    }

    static void draw(Minecraft minecraft, GuiGraphics guiGraphics) {
        LocalPlayer localPlayer = minecraft.f_91074_;
        int i = guiGraphics.m_280182_();
        int j = guiGraphics.m_280206_();
        if (localPlayer != null
            && minecraft.f_91080_ == null
            && !minecraft.f_91066_.f_92062_
            && minecraft.m_91288_() == localPlayer
            && FieldUiState.enabled(minecraft)
            && panelWidth(i, j) != 0) {
            boolean bl = ClientState.inMatch();
            if (!bl || !"ENDING".equals(ClientState.str("st"))) {
                boolean bl1 = QuickField.visible(minecraft);
                FieldHud.Equipment equipment = FieldHud.equipped(localPlayer.m_150109_(), localPlayer.m_21206_());
                FieldDisplay.Layout layout = plan(i, j, equipment.reservesAmmoHud(), SideEquipmentRail.dx(), SideEquipmentRail.dy(), !bl);
                if (!bl1) {
                    SideEquipmentRail.draw(guiGraphics, minecraft.f_91062_, equipment, i, j);
                    if (layout.devices.w > 0) {
                        FieldDeviceHud.render(minecraft, guiGraphics, minecraft.f_91062_, i, layout.devices.y + 93);
                    }
                }

                if (bl1 && !bl) {
                    QuickField.render(minecraft, guiGraphics, minecraft.f_91062_, i, j);
                }

                FieldVitals.draw(minecraft,guiGraphics,layout,bl1);
                if (!bl && !bl1) FieldCompass.draw(minecraft,guiGraphics,localPlayer);
                else if (bl && !bl1 && FieldCompass.matchVisible(minecraft,i,j))
                    FieldCompass.drawMatch(minecraft,guiGraphics,localPlayer);
                guiGraphics.m_280262_();
            }
        }
    }

    record Box(int x, int y, int w, int h) {
        int right() {
            return this.x + this.w;
        }

        int bottom() {
            return this.y + this.h;
        }

        boolean overlaps(FieldDisplay.Box box1) {
            return this.w > 0 && box1.w > 0 && this.x < box1.right() && this.right() > box1.x && this.y < box1.bottom() && this.bottom() > box1.y;
        }
    }

    record Layout(FieldDisplay.Box nativePanel, FieldDisplay.Box status, FieldDisplay.Box devices, boolean stacked) {
    }
}
