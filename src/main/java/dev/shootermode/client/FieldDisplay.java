package dev.shootermode.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.RenderGuiEvent.Post;

final class FieldDisplay {
    private static final FieldDisplay.Box NONE = new FieldDisplay.Box(-10000, -10000, 0, 0);
    private static final int DARK = -702996197;
    private static final int EDGE = -11444915;
    private static final int TRACK = -13287369;
    private static final int TEXT = -987418;
    private static final int HEALTH = -1149594;
    private static final int FOOD = -4077208;
    private static final int ARMOR = -8342068;
    private static final int GOLD = -17317;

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

    private static void bar(GuiGraphics guiGraphics, int i, int j, int k, float f, int l) {
        guiGraphics.m_280509_(i, j, i + k, j + 3, -13287369);
        if (Float.isFinite(f) && f > 0.0F) {
            guiGraphics.m_280509_(i, j, i + Math.round(Math.min(1.0F, f) * k), j + 3, l);
        }
    }

    private static void text(GuiGraphics guiGraphics, Font font, String string, int i, int j, int k, int l) {
        guiGraphics.m_280056_(font, font.m_92834_(string, Math.max(1, k)), i, j, l, false);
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

                FieldDisplay.Box box = layout.status;
                if (!bl1 || !box.overlaps(wheel(minecraft, i, j))) {
                    TerminalUi.panel(guiGraphics, box.x, box.y, box.w, box.h, -702996197, -11444915);
                    float f = localPlayer.m_21223_();
                    float g = localPlayer.m_21233_();
                    float h = localPlayer.m_6103_();
                    int k = localPlayer.m_21230_();
                    int l = localPlayer.m_36324_().m_38702_();
                    int[] m = new int[]{-1149594, -8342068, -4077208};
                    String string = Math.round(f) + (h > 0.0F ? "+" + Math.round(h) : "");
                    String[] strings = new String[]{string, k + "", l + ""};
                    String[] strings1 = new String[]{"ЗДР", "БРН", "ЕДА"};
                    float[] n = new float[]{f / Math.max(1.0F, g), k / 20.0F, l / 20.0F};

                    for (int o = 0; o < 3; o++) {
                        int p = layout.stacked ? box.w - 8 : (box.w - 8) / 3 - 2;
                        int q = box.x + 4 + (layout.stacked ? 0 : o * (p + 2));
                        int r = box.y + 4 + (layout.stacked ? o * 15 : 0);
                        if (box.h < 35) {
                            text(guiGraphics, minecraft.f_91062_, strings[o], q, r, p, m[o]);
                            bar(guiGraphics, q, r + 9, p, n[o], m[o]);
                        } else if (layout.stacked) {
                            text(guiGraphics, minecraft.f_91062_, strings1[o].substring(0, 1) + " " + strings[o], q, r, p, m[o]);
                            bar(guiGraphics, q, r + 10, p, n[o], m[o]);
                        } else {
                            text(guiGraphics, minecraft.f_91062_, strings1[o], q, r, p, m[o]);
                            text(guiGraphics, minecraft.f_91062_, strings[o], q, r + 10, p, -987418);
                            bar(guiGraphics, q, r + 20, p, n[o], m[o]);
                        }
                    }

                    if (box.h >= 24) {
                        bar(guiGraphics, box.x + 4, box.bottom() - 5, box.w - 8, localPlayer.f_36080_, -17317);
                    }
                }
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
