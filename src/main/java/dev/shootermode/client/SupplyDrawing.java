package dev.shootermode.client;

import dev.shootermode.survival.WarehouseGrid;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

final class SupplyDrawing {
    private SupplyDrawing() {
    }

    static String at(Map<String, WarehouseGrid.Pos> map, int i, int j) {
        for (Entry entry : map.entrySet()) {
            WarehouseGrid.Pos pos = (WarehouseGrid.Pos)entry.getValue();
            WarehouseGrid.Size size = WarehouseGrid.size((String)entry.getKey(), pos.rotated());
            int k = 235 + pos.x() * 20;
            int l = 49 + pos.y() * 20;
            if (i >= k && i < k + size.w() * 20 && j >= l && j < l + size.h() * 20) {
                return (String)entry.getKey();
            }
        }

        return "";
    }

    private static void button(GuiGraphics guiGraphics, Font font, int i, int j, int k, String string, boolean bl) {
        if (j==7) {
            int glyph=i==226?FieldAtlas.TRADE:i==296?FieldAtlas.CART:FieldAtlas.CHEST;
            int ink=bl?FieldInk.GOLD:FieldInk.QUIET;
            FieldInk.rect(guiGraphics,i,j,k,20,bl?0xff374135:0xb5101814);
            FieldInk.rect(guiGraphics,i,j+19,k,1,bl?FieldInk.GOLD:FieldInk.LINE);
            FieldInk.icon(guiGraphics,glyph,i+4,j+4,12,ink);
            FieldInk.type(guiGraphics,string,i+19,j+6,k-20,6.9f,ink,true);
        } else {
            FieldInk.action(guiGraphics,i,j,k,20,string,true,false,false,bl);
        }
}

    static ItemStack draw(SurvivalShopScreen survivalShopScreen, BoardPanel boardPanel, GuiGraphics guiGraphics, Font font, int i, int j, boolean bl) {
        BoardPanel.Box box = boardPanel.hit(i, j);
        boardPanel.left(guiGraphics, font, i, j);
        boardPanel.draw(guiGraphics, font, box, null, false);
        ItemStack itemStack = box == null ? BoardPanel.EMPTY : box.stack();

        for (SurvivalShopScreen.Pick pick : survivalShopScreen.plan.values()) {
            for (BoardPanel.Box box1 : boardPanel.cells) {
                if (SurvivalShopScreen.destination(box1) == pick.slot()) {
                    guiGraphics.m_280509_(box1.x(), box1.y(), box1.x() + box1.tileW() * box1.width(), box1.y() + 2, -19887);
                }
            }
        }

        button(guiGraphics, font, 226, 7, 68, "Закупка", !survivalShopScreen.cart && !survivalShopScreen.store);
        button(guiGraphics, font, 296, 7, 67, "Корзина", survivalShopScreen.cart && !survivalShopScreen.store);
        button(guiGraphics, font, 365, 7, 69, "Склад", survivalShopScreen.store);
        BoardPanel.label(guiGraphics, font, "Баланс  " + survivalShopScreen.limit, 226, 33, 97, -1447206);
        BoardPanel.label(guiGraphics, font, "К оплате  " + survivalShopScreen.spent(), 329, 33, 105, -19887);
        if (survivalShopScreen.store) {
            for (int q = 0; q < 6; q++) {
                for (int r = 0; r < 9; r++) {
                    BoardPanel.tile(guiGraphics, 235 + 20 * r, 49 + 20 * q, 20, 20, -12036541, -15459562);
                }
            }

            for (Entry entry : survivalShopScreen.positions.entrySet()) {
                String string2 = (String)entry.getKey();
                SurvivalShopScreen.Offer offer2 = survivalShopScreen.offers.get(string2);
                ItemStack itemStack1 = offer2 == null ? survivalShopScreen.actual(string2) : offer2.icon();
                if (!itemStack1.m_41619_()) {
                    WarehouseGrid.Pos pos = (WarehouseGrid.Pos)entry.getValue();
                    WarehouseGrid.Size size = WarehouseGrid.size(string2, pos.rotated());
                    int k = 235 + pos.x() * 20;
                    int l = 49 + pos.y() * 20;
                    int m = 20 * size.w();
                    int n = 20 * size.h();
                    SurvivalShopScreen.Pick pick1 = survivalShopScreen.plan.get(string2);
                    int o = pick1 == null ? 0 : pick1.n();
                    int p = survivalShopScreen.quantity(string2) - o;
                    boolean bl1 = i >= k && i < k + m && j >= l && j < l + n;
                    BoardPanel.tile(
                        guiGraphics, k, l, m, n, !bl1 && !string2.equals(survivalShopScreen.selected) ? -12036541 : -19887, p == 0 ? -14605279 : -13352659
                    );
                    if (p > 0) {
                        FieldItemPreview.draw(guiGraphics, font, itemStack1.m_255036_(p * (offer2 == null ? 1 : offer2.units())),
                            k, l, m, n, pos.rotated());
                    } else {
                        BoardPanel.label(guiGraphics, font, "✓", k + m / 2 - 4, l + n / 2 - 4, 12, -7549294);
                    }

                    if (bl1 && p > 0) {
                        itemStack = itemStack1;
                    }
                }
            }

            if (survivalShopScreen.positions.isEmpty() && survivalShopScreen.drag.isEmpty()) {
                BoardPanel.label(guiGraphics, font, "Склад пуст", 290, 105, 104, -5918561);
            }

            SurvivalShopScreen.Offer offer = survivalShopScreen.offers.get(survivalShopScreen.selected);
            ItemStack itemStack2 = survivalShopScreen.actual(survivalShopScreen.selected);
            if (offer != null || !itemStack2.m_41619_()) {
                BoardPanel.label(guiGraphics, font, offer != null ? offer.name() : itemStack2.m_41786_().getString(), 226, 177, 151, -1447206);
                BoardPanel.label(guiGraphics, font, "× " + survivalShopScreen.quantity(survivalShopScreen.selected), 385, 177, 48, -5918561);
                button(guiGraphics, font, 226, 194, 24, "−", false);
                BoardPanel.label(guiGraphics, font, survivalShopScreen.units + "", 258, 200, 26, -1447206);
                button(guiGraphics, font, 282, 194, 24, "+", false);
                if (offer != null && survivalShopScreen.drag.isEmpty()) {
                    button(guiGraphics, font, 309, 194, 55, "Вернуть", false);
                }

                if (!survivalShopScreen.drag.isEmpty()) {
                    BoardPanel.label(guiGraphics, font, "В руке", 312, 200, 48, -19887);
                } else {
                    button(guiGraphics, font, 367, 194, 67, SurvivalShopScreen.nativeId(survivalShopScreen.selected) ? "На склад" : "Взять", true);
                }
            }

            BoardPanel.label(guiGraphics, font, "ЛКМ  Перенос   ПКМ  ½   R  Поворот", 226, 220, 206, -5918561);
            if (!survivalShopScreen.protectedPrep) {
                BoardPanel.label(
                    guiGraphics,
                    font,
                    "На выход  " + survivalShopScreen.plan.size() + "   ·   " + (survivalShopScreen.medical ? "Есть медицина" : "Медицина не выбрана"),
                    226,
                    232,
                    206,
                    -1447206
                );
            }

            if (!survivalShopScreen.protectedPrep && survivalShopScreen.missing >= 0) {
                BoardPanel.label(
                    guiGraphics,
                    font,
                    survivalShopScreen.missing > 0 ? "Проверьте боезапас  ·  " + survivalShopScreen.missing : "Боезапас доступен",
                    226,
                    244,
                    208,
                    survivalShopScreen.missing > 0 ? -19887 : -7549294
                );
            }

            if (!survivalShopScreen.drag.isEmpty() && !survivalShopScreen.held.m_41619_()) {
                boolean bl2 = SurvivalShopScreen.nativeId(survivalShopScreen.drag);
                if (bl2 && i >= 235 && i < 415 && j >= 49 && j < 169) {
                    String string3 = at(survivalShopScreen.positions, i, j);
                    ItemStack itemStack5 = survivalShopScreen.actual(string3);
                    int y = FieldGrid.width(survivalShopScreen.held, survivalShopScreen.turned);
                    int z = FieldGrid.height(survivalShopScreen.held, survivalShopScreen.turned);
                    int ba = (i - 235) / 20;
                    int bc = (j - 49) / 20;
                    boolean bl6 = ba + y <= 9 && bc + z <= 6;
                    if (!string3.isEmpty()) {
                        bl6 = !itemStack5.m_41619_()
                            && ItemStack.m_150942_(itemStack5, survivalShopScreen.held)
                            && itemStack5.m_41613_() < itemStack5.m_41741_();
                    } else {
                        for (int be = 0; be < z; be++) {
                            for (int bf = 0; bf < y; bf++) {
                                bl6 &= at(survivalShopScreen.positions, 236 + (ba + bf) * 20, 50 + (bc + be) * 20).isEmpty();
                            }
                        }
                    }

                    guiGraphics.m_280509_(
                        235 + ba * 20, 49 + bc * 20, 235 + Math.min(9, ba + y) * 20, 49 + Math.min(6, bc + z) * 20, bl6 ? -2007972484 : -1997578416
                    );
                } else if (!bl2 && box != null) {
                    ItemStack itemStack3 = box.stack();
                    int v = box.raw();
                    boolean bl3 = box.editable() && v >= 0 && v < 40 && FieldLoadout.accepts(v, survivalShopScreen.held);
                    if (bl3 && itemStack3.m_41619_() && BoardMenu.grid(v)) {
                        bl3 = FieldGrid.fits(boardPanel.view, survivalShopScreen.held, v, survivalShopScreen.turned, -1);
                    }

                    if (bl3 && !itemStack3.m_41619_()) {
                        bl3 = ItemStack.m_150942_(itemStack3, survivalShopScreen.held) && itemStack3.m_41613_() < itemStack3.m_41741_();
                    }

                    if (bl3 && v >= 36) {
                        bl3 = boardPanel.p.f_36095_.m_38853_(box.id()).m_5857_(survivalShopScreen.held);
                    }

                    BoardPanel.highlight(guiGraphics, box, survivalShopScreen.held, survivalShopScreen.turned, bl3);
                }

                if (!survivalShopScreen.offers.containsKey(survivalShopScreen.drag)) {
                    FieldItemPreview.cursor(guiGraphics, font, survivalShopScreen.held.m_255036_(survivalShopScreen.units), i, j, survivalShopScreen.turned);
                }
            }

            if (!survivalShopScreen.drag.isEmpty() && survivalShopScreen.offers.containsKey(survivalShopScreen.drag)) {
                SurvivalShopScreen.Offer offer1 = survivalShopScreen.offers.get(survivalShopScreen.drag);
                if (box != null) {
                    ItemStack itemStack4 = offer1.icon();
                    int w = SurvivalShopScreen.destination(box);
                    boolean bl4 = survivalShopScreen.acceptable(offer1, box);
                    SurvivalShopScreen.Pick pick2 = survivalShopScreen.plan.get(survivalShopScreen.drag);
                    int bb = pick2 == null ? -1 : pick2.slot();
                    if (bl4 && BoardMenu.grid(w)) {
                        bl4 = FieldGrid.fits(boardPanel.view, itemStack4, w, survivalShopScreen.turned, bb);
                    } else if (bl4 && BoardMenu.pack(w)) {
                        int bd = survivalShopScreen.state.cells.getOrDefault(bb, -1);
                        bl4 = BoardMenu.nestable(itemStack4)
                            && survivalShopScreen.state
                                .fits(w, BoardMenu.width(itemStack4, survivalShopScreen.turned), BoardMenu.height(itemStack4, survivalShopScreen.turned), bd);
                    } else if (bl4 && w != bb && !box.stack().m_41619_()) {
                        bl4 = false;
                    }

                    BoardPanel.highlight(guiGraphics, box, itemStack4, survivalShopScreen.turned, bl4);
                }

                FieldItemPreview.cursor(guiGraphics, font, offer1.icon(), i, j, survivalShopScreen.turned);
            }
        } else {
            List list = survivalShopScreen.catalog();
            survivalShopScreen.catalogOffset = Math.min(survivalShopScreen.catalogOffset, Math.max(0, list.size() - 8));
            if (!survivalShopScreen.cart && !survivalShopScreen.protectedPrep) {
                for (int s = 0; s < 4; s++) {
                    BoardPanel.tile(guiGraphics, 226 + s * 52, 238, 51, 16, -12036541, -15459562);
                    BoardPanel.label(guiGraphics, font, SurvivalShopScreen.PRESETS[s], 229 + s * 52, 242, 46, -5918561);
                }
            }

            if (list.isEmpty()) {
                BoardPanel.label(guiGraphics, font, survivalShopScreen.cart ? "Корзина пуста" : "Нет доступных позиций", 233, 95, 190, -5918561);
            }

            for (int t = 0; t < 8 && t + survivalShopScreen.catalogOffset < list.size(); t++) {
                int u = t + survivalShopScreen.catalogOffset;
                SurvivalShopScreen.Offer offer3 = (SurvivalShopScreen.Offer)list.get(u);
                int x = 50 + t * 20;
                boolean bl5 = i >= 226 && i < 434 && j >= x && j < x + 20;
                BoardPanel.tile(guiGraphics, 226, x, 208, 20, !bl5 && u != survivalShopScreen.focus ? -12036541 : -19887, -15459562);
                int previewWidth = FieldLoadout.gun(offer3.icon()) ? 49 : 18;
                FieldItemPreview.draw(guiGraphics, font, offer3.icon(), 227, x + 1, previewWidth, 18, false);
                BoardPanel.label(guiGraphics, font, offer3.name(), 230 + previewWidth, x + 6, 108 - previewWidth, -1447206);
                BoardPanel.label(guiGraphics, font, offer3.price() + "", 340, x + 6, 29, -5918561);
                BoardPanel.label(guiGraphics, font, "−", 377, x + 6, 10, -5918561);
                BoardPanel.label(guiGraphics, font, survivalShopScreen.basket.getOrDefault(offer3.id(), 0) + "", 394, x + 6, 16, -1447206);
                BoardPanel.label(guiGraphics, font, "+", 418, x + 6, 12, -19887);
                if (bl5) {
                    itemStack = offer3.icon();
                    if (!offer3.requires().isEmpty()) {
                        List list1 = offer3.requires()
                            .stream()
                            .map(survivalShopScreen.offers::get)
                            .filter(Objects::nonNull)
                            .map(SurvivalShopScreen.Offer::name)
                            .toList();
                        if (survivalShopScreen.cart && !survivalShopScreen.protectedPrep) {
                            BoardPanel.label(guiGraphics, font, "Для  " + String.join(", ", list1), 226, 244, 205, -19887);
                        }
                    }
                }
            }

            BoardPanel.label(
                guiGraphics,
                font,
                "Позиции  "
                    + (list.isEmpty() ? 0 : survivalShopScreen.catalogOffset + 1)
                    + "–"
                    + Math.min(survivalShopScreen.catalogOffset + 8, list.size())
                    + " / "
                    + list.size(),
                226,
                216,
                108,
                -5918561
            );
            BoardPanel.label(guiGraphics, font, "Остаток  " + (survivalShopScreen.limit - survivalShopScreen.spent()), 336, 216, 97, -1447206);
            if (!survivalShopScreen.protectedPrep) {
                BoardPanel.label(guiGraphics, font, "↑ ↓  Выбор    + −  Количество", 226, 228, 205, -5918561);
            }
        }

        if (survivalShopScreen.protectedPrep) {
            button(guiGraphics, font, 226, 237, 208, "Продолжить без покупок", !bl);
        }

        String string = bl ? "Ожидаем сервер…" : (survivalShopScreen.locked ? "Предмет недоступен · склад сохранён" : survivalShopScreen.status);
        if (string.isEmpty() && survivalShopScreen.protectedPrep) {
            string = survivalShopScreen.store ? "Купленное останется на складе" : "Пробел   Выйти с текущими вещами";
        }

        if (string.isEmpty()) {
            string = survivalShopScreen.store ? "Tab   Закупка     Shift   Перенос" : "После покупки вещи идут на склад";
        }

        BoardPanel.label(guiGraphics, font, string, 226, 259, 206, bl ? -5918561 : -19887);
        button(guiGraphics, font, 226, 276, 68, survivalShopScreen.store ? "Закупка" : "Склад", false);
        String string1 = survivalShopScreen.store
            ? (survivalShopScreen.armed ? "Подтвердить выход" : "Выйти в мир")
            : (
                survivalShopScreen.basket.isEmpty()
                    ? "К экипировке"
                    : (survivalShopScreen.armed ? "Купить за " + survivalShopScreen.spent() : "Проверить заказ")
            );
        button(guiGraphics, font, 298, 276, 136, string1, true);
        return itemStack;
    }
}
