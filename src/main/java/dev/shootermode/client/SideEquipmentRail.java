package dev.shootermode.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

final class SideEquipmentRail {
    private static final int COL = 22;
    private static final int ROW = 20;
    private static final int RIGHT_PAD = 4;
    private static final int BOTTOM_PAD = 7;
    static final int SBW_LEFT = 158;
    static final int SBW_RIGHT = 28;
    static final int SBW_TOP = 66;
    private static final int ACCENT = -614066;
    private static final int TEXT = -987416;
    private static final int MUTED = -4274505;

    static void draw(GuiGraphics guiGraphics, Font font, FieldHud.Equipment equipment, int i, int j) {
        draw(
            guiGraphics,
            font,
            equipment,
            i,
            j,
            new SideEquipmentRail.Offset(SideEquipmentRail.Config.value(SideEquipmentRail.Config.X), SideEquipmentRail.Config.value(SideEquipmentRail.Config.Y))
        );
    }

    static void drawForFixture(GuiGraphics guiGraphics, Font font, FieldHud.Equipment equipment, int i, int j, int k, int l) {
        draw(guiGraphics, font, equipment, i, j, new SideEquipmentRail.Offset(k, l));
    }

    static int dx() {
        return SideEquipmentRail.Config.value(SideEquipmentRail.Config.X);
    }

    static int dy() {
        return SideEquipmentRail.Config.value(SideEquipmentRail.Config.Y);
    }

    static List<FieldHud.EquipmentEntry> visible(List<FieldHud.EquipmentEntry> list, int i) {
        return list.stream()
            .filter(equipmentEntry -> equipmentEntry.index() >= 0 && equipmentEntry.index() < 9 && !equipmentEntry.stack().m_41619_())
            .limit(i)
            .toList();
    }

    private static void draw(GuiGraphics guiGraphics, Font font, FieldHud.Equipment equipment, int i, int j, SideEquipmentRail.Offset offset) {
        int k = i - 4;
        int l = j - 7;
        int m = i + offset.x - 158;
        int n = i + offset.x - 28;
        int o = j + offset.y - 66;
        int p = j + offset.y + 2;
        ArrayList arrayList = new ArrayList<>(visible(equipment.weapons(), 1));
        arrayList.addAll(visible(equipment.blades(), 1));
        HashSet hashSet = new HashSet();
        if (!equipment.reservesAmmoHud()) {
            p = -64;
            o = -64;
            n = -64;
            m = -64;
        }

        int q = k - 22 < n && m >= i / 2 + 44 ? Math.min(k, m - 3) : k;
        int r = place(guiGraphics, font, arrayList, q, l, -614066, hashSet, m, n, o, p, i);
        place(guiGraphics, font, visible(equipment.grenades(), 3), q, arrayList.isEmpty() ? l : Math.max(r - 2, 26), -987416, hashSet, m, n, o, p, i);
    }

    private static int place(
        GuiGraphics guiGraphics,
        Font font,
        List<FieldHud.EquipmentEntry> list,
        int i,
        int j,
        int k,
        Set<SideEquipmentRail.Cell> set,
        int l,
        int m,
        int n,
        int o,
        int p
    ) {
        int q = 0;
        int r = j;

        for (int s = j - 20; s >= 3 && q < list.size(); s -= 20) {
            for (int t = 0; t < Math.min(5, i / 22) && q < list.size(); t++) {
                int u = i - 22 * (1 + t);
                if (u >= Math.max(3, p / 2 + 2)) {
                    if (clear(u, s, l, m, n, o, set)) {
                        set.add(new SideEquipmentRail.Cell(u, s));
                        paint(guiGraphics, font, (FieldHud.EquipmentEntry)list.get(q++), u, s, k);
                        r = Math.min(r, s);
                    }
                    continue;
                }
            }
        }

        if (q < list.size()) {
            for (int v = j - 20; v >= 3 && q < list.size(); v -= 20) {
                for (int w = i - 22; w >= Math.max(3, p / 2 + 2) && q < list.size(); w -= 22) {
                    if (clear(w, v, l, m, n, o, set)) {
                        set.add(new SideEquipmentRail.Cell(w, v));
                        paint(guiGraphics, font, (FieldHud.EquipmentEntry)list.get(q++), w, v, k);
                        r = Math.min(r, v);
                    }
                }
            }
        }

        return r;
    }

    private static boolean clear(int i, int j, int k, int l, int m, int n, Set<SideEquipmentRail.Cell> set) {
        if (i < l && i + 22 > k && j < n && j + 20 > m) {
            return false;
        } else {
            for (SideEquipmentRail.Cell cell : set) {
                if (Math.abs(i - cell.x) < 22 && Math.abs(j - cell.y) < 20) {
                    return false;
                }
            }

            return true;
        }
    }

    private static void paint(GuiGraphics guiGraphics, Font font, FieldHud.EquipmentEntry equipmentEntry, int i, int j, int k) {
        FieldInk.rect(guiGraphics,i,j,21,19,0xb4111b14);
        FieldInk.rect(guiGraphics,i,j,1,19,equipmentEntry.weapon()?FieldInk.OLIVE:FieldInk.SOFT);
        guiGraphics.m_280480_(equipmentEntry.stack(), i+1, j+2);
        if (!equipmentEntry.weapon()) guiGraphics.m_280370_(font,equipmentEntry.stack(),i+1,j+2);
        String label=equipmentEntry.index()<0?"Д":PocketActions.label(equipmentEntry.index());
        FieldInk.right(guiGraphics,label,i+21,j+1,12,5.6f,FieldInk.GOLD,true);
}

    private record Cell(int x, int y) {
    }

    private static class Config {
        static final Field X;
        static final Field Y;

        static int value(Field field) {
            if (field == null) {
                return 0;
            } else {
                try {
                    if (field.get(null) instanceof IntValue intValue) {
                        return Math.max(-1000, Math.min(1000, intValue.get()));
                    }
                } catch (RuntimeException | LinkageError | IllegalAccessException illegalAccessException) {
                }

                return 0;
            }
        }

        static {
            Field field = null;
            Field field1 = null;

            try {
                Class class_ = Class.forName("com.atsuishio.superbwarfare.config.client.DisplayConfig");
                field = class_.getField("WEAPON_HUD_X_OFFSET");
                field1 = class_.getField("WEAPON_HUD_Y_OFFSET");
            } catch (LinkageError | SecurityException | ReflectiveOperationException reflectiveOperationException) {
            }

            X = field;
            Y = field1;
        }
    }

    private record Offset(int x, int y) {
    }
}
