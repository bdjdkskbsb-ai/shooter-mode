package dev.shootermode.client;

import dev.shootermode.survival.lean.LeanSupport;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;

final class ControlGuide {
    private static final Map<SurvivalSetupScreen, Integer> pages = new WeakHashMap<>();
    private static final int TEXT = -1183781;
    private static final int KEY = -19887;
    private static final int MUTED = -4339784;

    private ControlGuide() {
    }

    private static String label(KeyMapping keyMapping) {
        return PhysicalKeys.label(keyMapping);
    }

    private static String[][] rows() {
        Options options = Minecraft.m_91087_().f_91066_;
        boolean bl = LeanSupport.available() && LeanCameraHook.class.isAssignableFrom(Camera.class);
        return new String[][]{
            {"Инвентарь", label(SurvivalControls.BAG)},
            {bl ? "Наклон влево" : "Влево · выкл.", label(SurvivalControls.LEFT)},
            {bl ? "Наклон вправо" : "Вправо · выкл.", label(SurvivalControls.RIGHT)},
            {"Присесть", label(options.f_92090_)},
            {"Лечь / встать", label(FieldMovementKeys.PRONE)},
            {"Подтянуться", label(options.f_92089_) + " × 2"},
            {"Гранаты", label(SurvivalControls.GRENADES)},
            {"Выбросить", label(SurvivalControls.DROP)},
            {"Интерфейс", FieldUiState.prefersField() ? "Полевой" : "Штатный"},
            {"Сменить вид UI", label(ClientBootstrap.FIELD_UI_TOGGLE)},
            {"Наклон · SBW", bl ? "Готов" : "Нет связи"},
            {"Взять / убрать КПК", FieldActions.deviceHint(0)},
            {"Взять / убрать рацию", FieldActions.deviceHint(1)},
            {"Поменять руки", label(options.f_92093_)},
            {"Колесо карманов · удерживать", label(PocketRadial.KEY)},
            {"Карман 1", FieldActions.label(2)},
            {"Карман 2", FieldActions.label(3)},
            {"Карман 3", FieldActions.label(4)},
            {"Карман 4", FieldActions.label(5)},
            {"Карман 5", FieldActions.label(6)},
            {"Карман 6", FieldActions.label(7)},
            {"Оружие 1", FieldActions.label(8)},
            {"Оружие 2", FieldActions.label(9)},
            {"Оружие 3", FieldActions.label(10)},
            {"Атака", label(options.f_92096_)},
            {"Использовать", label(options.f_92095_)},
            {"Открыть КПК / рацию", label(options.f_92095_)},
            {"Масштаб КПК", "Wheel"},
            {"Меню мода", label(ClientBootstrap.OPEN_ADMIN)},
            {"Назначения", "Enter"},
            {"Назад", "Esc"}
        };
    }

    private static int columns(int i) {
        return i >= 394 ? 2 : 1;
    }

    private static int lines(int i) {
        return Math.max(1, (i - 24) / 14);
    }

    private static int count(int i, int j) {
        int k = columns(i) * lines(j);
        return (rows().length + k - 1) / k;
    }

    private static void change(SurvivalSetupScreen survivalSetupScreen, int i, int j, int k) {
        pages.put(survivalSetupScreen, Math.floorMod(pages.getOrDefault(survivalSetupScreen, 0) + k, count(i, j)));
    }

    static boolean key(SurvivalSetupScreen survivalSetupScreen, int l, int m, int i, int j, int k, int n, int o) {
        if (k != 257 && k != 335) {
            byte b = switch (k) {
                case 262, 264, 267 -> 1;
                case 263, 265, 266 -> -1;
                default -> 0;
            };
            if (b == 0) {
                return false;
            } else {
                change(survivalSetupScreen, i, j, b);
                return true;
            }
        } else {
            Minecraft minecraft = Minecraft.m_91087_();
            minecraft.m_91152_(new KeyBindsScreen(survivalSetupScreen, minecraft.f_91066_));
            return true;
        }
    }

    static boolean wheel(SurvivalSetupScreen survivalSetupScreen, int i, int j, int k, int l, double d, double e, double f) {
        if (f != 0.0 && !(d < i) && !(d >= i + k) && !(e < j) && !(e >= j + l)) {
            change(survivalSetupScreen, k, l, f > 0.0 ? -1 : 1);
            return true;
        } else {
            return false;
        }
    }

    static boolean mouse(SurvivalSetupScreen survivalSetupScreen, int i, int j, int k, int l, double d, double e, int m) {
        if (m == 0 && !(d < i + k - 76) && !(d >= i + k - 3) && !(e < j + 3) && !(e >= j + 22) && count(k, l) != 1) {
            change(survivalSetupScreen, k, l, d < i + k - 40 ? -1 : 1);
            return true;
        } else {
            return false;
        }
    }

    static void draw(SurvivalSetupScreen survivalSetupScreen, int i, int j, int k, int l, GuiGraphics guiGraphics, Font font) {
        if (k >= 122 && l >= 38) {
            String[][] strings = rows();
            int m = columns(k);
            int n = lines(l);
            int o = count(k, l);
            int p = Math.min(o - 1, pages.getOrDefault(survivalSetupScreen, 0));
            pages.put(survivalSetupScreen, p);
            int q = (k - 12) / m;
            int r = Math.min(23, (l - 24) / Math.max(1, Math.min(n, (strings.length + m - 1) / m)));
            if (o > 1) {
                MenuInk.panel(guiGraphics, i + k - 76, j + 3, 72, 18, MenuInk.CONTROL, MenuInk.STRONG);
                MenuInk.label(guiGraphics, font, "‹  " + (p + 1) + " / " + o + "  ›", i + k - 72, j + 8, 66, MenuInk.PAPER);
            }

            int s = p * m * n;

            for (int t = 0; t < n * m && t + s < strings.length; t++) {
                String[] strings1 = strings[t + s];
                int u = i + 6 + t % m * q;
                int v = j + 22 + t / m * r;
                int w = Math.max(27, Math.min((q - 13) / 2, font.m_92895_(strings1[1]) + 4));
                int x = u + q - 6 - w;
                MenuInk.panel(guiGraphics, u, v, q - 2, r - 1, MenuInk.CONTROL, MenuInk.LINE);
                int y = v + (r - 9) / 2;
                MenuInk.label(guiGraphics, font, strings1[0], u + 4, y, x - u - 6, MenuInk.PAPER);
                MenuInk.label(guiGraphics, font, strings1[1], x, y, w, t + s >= strings.length - 3 ? MenuInk.QUIET : MenuInk.PAPER);
            }
        }
    }
}
