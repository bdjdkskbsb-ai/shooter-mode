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
            int ink=bl?InventoryInk.GOLD:InventoryInk.QUIET;
            InventoryInk.rect(guiGraphics,i,j,k,20,bl?0xff374135:0xb5101814);
            InventoryInk.rect(guiGraphics,i,j+19,k,1,bl?InventoryInk.GOLD:InventoryInk.LINE);
            InventoryInk.icon(guiGraphics,glyph,i+4,j+4,12,ink);
            InventoryInk.type(guiGraphics,string,i+19,j+6,k-20,6.9f,ink,true);
        } else {
            InventoryInk.action(guiGraphics,i,j,k,20,string,true,false,false,bl);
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
                    InventoryInk.fill(guiGraphics,box1.x(), box1.y(), box1.x() + box1.tileW() * box1.width(), box1.y() + 2, -19887);
                }
            }
        }

        String[] tabs = {"Закупка", "Корзина", "Склад", "Продажа", "Счёт"};
        for (int k=0;k<tabs.length;k++) {
            int tx=226+k*42, width=40;
            boolean selected=survivalShopScreen.section.ordinal()==k;
            InventoryInk.tab(guiGraphics,tx,7,width,20,tabs[k],selected);
        }
        boolean lobby=survivalShopScreen.lobbyEntryVisible();
        BoardPanel.label(guiGraphics, font, "Баланс  " + survivalShopScreen.limit, 226, 33, lobby?70:99, -1447206);
        if(lobby)choice(guiGraphics,298,29,60,16,"Команда",survivalShopScreen.lobbyEntryReady(),false,i,j);
        if (survivalShopScreen.economyTab()) {
            return economy(survivalShopScreen,guiGraphics,font,i,j,bl);
        }
        BoardPanel.label(guiGraphics, font, "К оплате  " + (survivalShopScreen.spent()<0?"—":Long.toString(survivalShopScreen.spent())), lobby?360:329, 33, lobby?74:105, -19887);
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
                var owned = survivalShopScreen.warehouseView.rows().get(string2);
                if (owned != null && !owned.available()) {
                    WarehouseGrid.Pos pos = (WarehouseGrid.Pos)entry.getValue();
                    int x = 235 + 20 * pos.x(), y = 49 + 20 * pos.y();
                    int width = 20 * (pos.rotated() ? owned.height() : owned.width());
                    int height = 20 * (pos.rotated() ? owned.width() : owned.height());
                    BoardPanel.tile(guiGraphics, x, y, width, height,
                        string2.equals(survivalShopScreen.selected) ? InventoryInk.PAPER : AdminInk.STRONG, InventoryInk.LOCKED);
                    BoardPanel.label(guiGraphics,font,"×"+owned.count(),x+2,y+2,width-4,-19887);
                    BoardPanel.label(guiGraphics,font,owned.anchor() == 0 ? "?" : "–",x+2,y+height-11,width-4,-5918561);
                    continue;
                }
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
                        guiGraphics, k,l,m,n,!bl1&&!string2.equals(survivalShopScreen.selected)?AdminInk.STRONG:InventoryInk.PAPER,p==0?InventoryInk.LOCKED:InventoryInk.FILLED
                    );
                    if (p > 0) {
                        InventoryInk.draw(guiGraphics, font, itemStack1.m_255036_(p * (offer2 == null ? 1 : offer2.units())),
                            k, l, m, n, pos.rotated());
                    } else {
                        BoardPanel.label(guiGraphics, font, "✓", k + m / 2 - 4, l + n / 2 - 4, 12, -7549294);
                    }

                    if (owned != null && owned.anchor() == 0) {
                        BoardPanel.label(guiGraphics,font,"?",k+2,l+2,10,-19887);
                    }
                    if (bl1 && p > 0) {
                        itemStack = itemStack1;
                    }
                }
            }

            if (survivalShopScreen.warehouseView.hidden()) {
                BoardPanel.label(guiGraphics, font, survivalShopScreen.warehouseView.warning(), 235, 87, 180, -19887);
                BoardPanel.label(guiGraphics, font, "Данные не показаны", 235, 101, 180, -1447206);
                BoardPanel.label(guiGraphics, font, "Изменения запрещены", 235, 115, 180, -5918561);
            } else if (survivalShopScreen.positions.isEmpty() && survivalShopScreen.drag.isEmpty()) {
                BoardPanel.label(guiGraphics, font, "Склад пуст", 290, 105, 104, -5918561);
            }

            SurvivalShopScreen.Offer offer = survivalShopScreen.offers.get(survivalShopScreen.selected);
            ItemStack itemStack2 = survivalShopScreen.actual(survivalShopScreen.selected);
            var ownedSelected = survivalShopScreen.warehouseView.rows().get(survivalShopScreen.selected);
            if (ownedSelected != null && !ownedSelected.available()) {
                BoardPanel.label(guiGraphics, font, ownedSelected.item(), 226, 177, 208, -1447206);
                BoardPanel.label(guiGraphics, font, "Недоступен · ×" + ownedSelected.count() + " (" + ownedSelected.units() + " шт./ед.)", 226, 191, 208, -19887);
                BoardPanel.label(guiGraphics, font, ownedSelected.anchor() == 0 ? "Позиция предварительная" : "Исходная позиция сохранена", 226, 205, 208, -5918561);
            } else if (survivalShopScreen.locked && survivalShopScreen.positions.containsKey(survivalShopScreen.selected)) {
                BoardPanel.label(guiGraphics,font,offer != null ? offer.name() : (!itemStack2.m_41619_() ? itemStack2.m_41786_().getString() : "Позиция"),226,177,208,-1447206);
                if(survivalShopScreen.selectiveIssueRow(survivalShopScreen.selected)) {
                    button(guiGraphics,font,226,194,24,"−",false);
                    BoardPanel.label(guiGraphics,font,survivalShopScreen.units + "",258,200,26,-1447206);
                    button(guiGraphics,font,282,194,24,"+",false);
                    if(survivalShopScreen.drag.isEmpty()) choice(guiGraphics,309,194,125,20,"Переместить",survivalShopScreen.canBeginSelectiveMove(),true,i,j);
                    else BoardPanel.label(guiGraphics,font,"Выдача в ячейку",309,200,125,-19887);
                } else {
                BoardPanel.label(guiGraphics,font,"Количество: " + survivalShopScreen.quantity(survivalShopScreen.selected),226,191,208,-1447206);
                if(survivalShopScreen.warehouseView.moveRows().contains(survivalShopScreen.selected)) {
                    choice(guiGraphics,226,203,208,16,survivalShopScreen.selectiveMoveActive()?"Отменить":"Переместить",
                        survivalShopScreen.selectiveMoveActive()||survivalShopScreen.canBeginSelectiveMove(),true,i,j);
                } else BoardPanel.label(guiGraphics,font,ownedSelected != null && ownedSelected.anchor() == 0 ? "Позиция предварительная" : "Изменения запрещены",226,205,208,-5918561);
                }
            } else if (offer != null || !itemStack2.m_41619_()) {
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
                    button(guiGraphics, font, 367, 194, 67, (SurvivalShopScreen.nativeId(survivalShopScreen.selected) || SurvivalShopScreen.equipmentId(survivalShopScreen.selected)) ? "На склад" : "Взять", true);
                }
            }

            if(survivalShopScreen.selectiveMoveActive()) {
                WarehouseGrid.Pos target=survivalShopScreen.selectiveMoveTarget(i,j);
                if(target!=null) {
                    WarehouseGrid.Size size=WarehouseGrid.size(survivalShopScreen.selectiveMoveRow,target.rotated());
                    int x=235+20*target.x(),y=49+20*target.y();
                    InventoryInk.fill(guiGraphics,x,y,235+20*Math.min(9,target.x()+size.w()),49+20*Math.min(6,target.y()+size.h()),
                        survivalShopScreen.validSelectiveMoveTarget(target)?-2007972484:-1997578416);
                }
            }
            BoardPanel.label(guiGraphics, font, survivalShopScreen.locked
                ? (survivalShopScreen.selectiveIssueRow(survivalShopScreen.selected)?"ЛКМ: выдача · ПКМ: половина":survivalShopScreen.warehouseView.moveRows().isEmpty()?"Склад защищён от изменений":"Только перемещение разрешённых строк")
                : "ЛКМ  Перенос   ПКМ  ½   R  Поворот", 226, 220, 206, -5918561);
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

            boolean deviceRoute=!survivalShopScreen.drag.isEmpty() && survivalShopScreen.deviceDragRoute(box);
            if (deviceRoute) {
                ItemStack moving=survivalShopScreen.movingDevice(survivalShopScreen.drag);
                if (!moving.m_41619_()) {
                    boolean valid=survivalShopScreen.deviceCanTo(boardPanel,box,i,j);
                    if (box!=null) BoardPanel.highlight(guiGraphics,box,moving,survivalShopScreen.turned,valid);
                    else if (i>=235 && i<415 && j>=49 && j<169) {
                        int x=235+(i-235)/20*20, y=49+(j-49)/20*20;
                        InventoryInk.fill(guiGraphics,x,y,x+20,y+20,valid ? -2007972484 : -1997578416);
                    }
                    InventoryInk.cursor(guiGraphics,font,moving,i,j,survivalShopScreen.turned);
                }
            }
            boolean personalRoute=!deviceRoute && survivalShopScreen.personalDragRoute(box,i,j);
            if(personalRoute && !survivalShopScreen.held.m_41619_()) {
                ItemStack moving=survivalShopScreen.held.m_255036_(survivalShopScreen.units);
                boolean valid=survivalShopScreen.personalCanTo(boardPanel,box,i,j);
                if(box!=null) BoardPanel.highlight(guiGraphics,box,moving,survivalShopScreen.turned,valid);
                else if(i>=235 && i<415 && j>=49 && j<169) {
                    int x=235+(i-235)/20*20,y=49+(j-49)/20*20;
                    InventoryInk.fill(guiGraphics,x,y,x+20,y+20,valid?-2007972484:-1997578416);
                }
                InventoryInk.cursor(guiGraphics,font,moving,i,j,survivalShopScreen.turned);
            }
            if (!deviceRoute && !personalRoute && !survivalShopScreen.drag.isEmpty() && !survivalShopScreen.held.m_41619_()) {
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

                    InventoryInk.fill(guiGraphics,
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
                    InventoryInk.cursor(guiGraphics, font, survivalShopScreen.held.m_255036_(survivalShopScreen.units), i, j, survivalShopScreen.turned);
                }
            }

            if (!deviceRoute && !survivalShopScreen.drag.isEmpty() && survivalShopScreen.offers.containsKey(survivalShopScreen.drag)) {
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

                InventoryInk.cursor(guiGraphics, font, offer1.icon(), i, j, survivalShopScreen.turned);
            }
        } else {
            List list = survivalShopScreen.catalog();
            int rows=survivalShopScreen.catalogRows();
            survivalShopScreen.catalogOffset = Math.min(survivalShopScreen.catalogOffset, Math.max(0, list.size() - rows));
            if (!survivalShopScreen.cart) {
                InventoryInk.panel(guiGraphics,226,49,208,16,0xd5101814,InventoryInk.LINE);
                if (survivalShopScreen.searchInput!=null) {
                    if (survivalShopScreen.search.isEmpty() && !survivalShopScreen.searchInput.m_93696_())
                        InventoryInk.text(guiGraphics,"Поиск по названию",230,54,198,InventoryInk.QUIET);
                    guiGraphics.m_280262_();
                    survivalShopScreen.searchInput.m_88315_(guiGraphics,i,j,0);
                    guiGraphics.m_280262_();
                }
                for (int c=0;c<SurvivalShopScreen.TABS.length;c++) {
                    boolean on=survivalShopScreen.category==c;
                    InventoryInk.tab(guiGraphics,SurvivalShopScreen.categoryX(c),SurvivalShopScreen.categoryY(c),
                        SurvivalShopScreen.categoryWidth(c),16,SurvivalShopScreen.TABS[c],on);
                }
            }
            if (!survivalShopScreen.cart && !survivalShopScreen.protectedPrep) {
                for (int s = 0; s < 4; s++) {
                    BoardPanel.tile(guiGraphics, 226 + s * 52, 238, 51, 16, -12036541, -15459562);
                    BoardPanel.label(guiGraphics, font, SurvivalShopScreen.PRESETS[s], 229 + s * 52, 242, 46, -5918561);
                }
            }

            if (!survivalShopScreen.cart) {
                String page=survivalShopScreen.pageReady ? (survivalShopScreen.pageIndex+1)+" / "+Math.max(1,survivalShopScreen.pageCount)+"   ·   "+survivalShopScreen.filteredTotal : survivalShopScreen.catalogProblem.isEmpty()?"Загрузка…":survivalShopScreen.catalogProblem;
                button(guiGraphics,font,226,213,32,"‹",false);
                BoardPanel.label(guiGraphics,font,page,260,218,140,-5918561);
                button(guiGraphics,font,402,213,32,"›",false);
            }
            if (list.isEmpty()) {
                BoardPanel.label(guiGraphics, font, survivalShopScreen.cart ? "Корзина пуста" : survivalShopScreen.pageReady ? "Нет доступных позиций" : "Обновите каталог",
                    233, survivalShopScreen.cart ? 95 : survivalShopScreen.catalogTop()+7, 190, -5918561);
            }

            for (int t = 0; t < rows && t + survivalShopScreen.catalogOffset < list.size(); t++) {
                int u = t + survivalShopScreen.catalogOffset;
                SurvivalShopScreen.Offer offer3 = (SurvivalShopScreen.Offer)list.get(u);
                int x = survivalShopScreen.catalogTop() + t * 20;
                boolean bl5 = i >= 226 && i < 434 && j >= x && j < x + 20;
                BoardPanel.tile(guiGraphics, 226, x, 208, 20, !bl5 && u != survivalShopScreen.focus ? -12036541 : -19887, -15459562);
                int previewWidth = FieldLoadout.gun(offer3.icon()) ? 49 : 18;
                InventoryInk.draw(guiGraphics, font, offer3.icon(), 227, x + 1, previewWidth, 18, false);
                BoardPanel.label(guiGraphics, font, survivalShopScreen.cart&&survivalShopScreen.cartNeedsReview(offer3.id())?"? "+offer3.name():offer3.name(), 230 + previewWidth, x + 6, 108 - previewWidth, -1447206);
                BoardPanel.label(guiGraphics, font, offer3.price() + "", 340, x + 6, 29, -5918561);
                BoardPanel.label(guiGraphics, font, "−", 377, x + 6, 10, -5918561);
                BoardPanel.label(guiGraphics, font, survivalShopScreen.basket.getOrDefault(offer3.id(), 0) + "", 394, x + 6, 16, -1447206);
                BoardPanel.label(guiGraphics, font, offer3.buy()&&dev.shootermode.survival.StarterShop.knownPurchasable(offer3.id())&&(!survivalShopScreen.cart||!survivalShopScreen.cartNeedsReview(offer3.id()))?"+":"·", 418, x + 6, 12, -19887);
                if (bl5) {
                    itemStack = offer3.icon();
                    if (!offer3.requires().isEmpty()) {
                        List list1 = offer3.requires()
                            .stream()
                            .map(survivalShopScreen::knownOffer)
                            .filter(Objects::nonNull)
                            .map(SurvivalShopScreen.Offer::name)
                            .toList();
                        if (survivalShopScreen.cart && !survivalShopScreen.protectedPrep) {
                            BoardPanel.label(guiGraphics, font, "Для  " + String.join(", ", list1), 226, 244, 205, -19887);
                        }
                    }
                }
            }

            // The BUY page toolbar occupies this band; retain the old footer only in CART.
            if(survivalShopScreen.cart){
            BoardPanel.label(
                guiGraphics,
                font,
                "Позиции  "
                    + (list.isEmpty() ? 0 : survivalShopScreen.catalogOffset + 1)
                    + "–"
                    + Math.min(survivalShopScreen.catalogOffset + rows, list.size())
                    + " / "
                    + list.size(),
                226,
                216,
                108,
                -5918561
            );
            BoardPanel.label(guiGraphics, font, "Остаток  " + (survivalShopScreen.spent()<0?"—":Long.toString(survivalShopScreen.limit-survivalShopScreen.spent())), 336, 216, 97, -1447206);
            if (!survivalShopScreen.protectedPrep) {
                BoardPanel.label(guiGraphics, font, "↑ ↓  Выбор    + −  Количество", 226, 228, 205, -5918561);
            }
            }
        }

        if (survivalShopScreen.protectedPrep) {
            button(guiGraphics, font, 226, 237, 208, "Продолжить без покупок", !bl);
        }

        boolean selective = survivalShopScreen.warehouseView.purchaseWhileLocked();
        String string = bl ? "Ожидаем сервер…" : (survivalShopScreen.locked && !selective ? (survivalShopScreen.warehouseView.warning().isEmpty() ? "Склад защищён" : survivalShopScreen.warehouseView.warning()) : survivalShopScreen.status);
        if (string.isEmpty() && box!=null && box.raw()==2 && FieldLoadout.ordinaryThirdMismatch(box.stack()))
            string=net.minecraft.network.chat.Component.m_237115_("gui.shootermode.reserved.recovery_short").getString();
        if (string.isEmpty() && survivalShopScreen.protectedPrep) {
            string = survivalShopScreen.store ? "Купленное останется на складе" : "Пробел   Выйти с текущими вещами";
        }

        if (string.isEmpty()) {
            string = survivalShopScreen.store ? "Tab   Закупка     Shift   Перенос" : "После покупки вещи идут на склад";
        }

        if (selective) {
            BoardPanel.label(guiGraphics, font, net.minecraft.network.chat.Component.m_237115_(survivalShopScreen.partialWarehouseStatusKey()).getString(), 226, 255, 206, -5918561);
            BoardPanel.label(guiGraphics, font, bl ? "Ожидаем сервер…" : survivalShopScreen.status.isEmpty()
                ? (survivalShopScreen.economy.hasSelective()?"Разрешённые покупки и продажи":"Другие товары можно купить") : survivalShopScreen.status, 226, 265, 206, -19887);
        } else BoardPanel.label(guiGraphics, font, string, 226, 259, 206, bl ? -5918561 : -19887);
        if(survivalShopScreen.selectiveMoveActive()) choice(guiGraphics,226,276,68,20,"Закупка",false,false,i,j);
        else button(guiGraphics, font, 226, 276, 68, survivalShopScreen.store ? "Закупка" : "Склад", false);
        String string1 = survivalShopScreen.store
            ? (survivalShopScreen.armed ? "Подтвердить выход" : "Выйти в мир")
            : (
                survivalShopScreen.basket.isEmpty()
                    ? "К экипировке"
                    : (survivalShopScreen.armed ? "Купить за " + survivalShopScreen.spent() : "Проверить заказ")
            );
        if(survivalShopScreen.selectiveMoveActive()) choice(guiGraphics,298,276,136,20,string1,false,false,i,j);
        else button(guiGraphics, font, 298, 276, 136, string1, true);
        return itemStack;
    }

    private static void choice(GuiGraphics g,int x,int y,int w,int h,String text,boolean enabled,boolean on,int mx,int my) {
        InventoryInk.action(g,x,y,w,h,text,enabled,mx>=x&&mx<x+w&&my>=y&&my<y+h,on,on);
    }

    private static ItemStack economy(SurvivalShopScreen shop,GuiGraphics g,Font font,int mx,int my,boolean busy) {
        PreparationEconomy data=shop.economy;
        boolean ready=shop.economyReady();
        boolean confirm=data.confirmation != null;
        ItemStack hovered=BoardPanel.EMPTY;
        boolean valid;
        if (shop.section==SurvivalShopScreen.Section.SELL) {
            InventoryInk.right(g,"Доступно к продаже",434,33,105,6.4f,InventoryInk.OLIVE,false);
            if (data.sources.isEmpty()) {
                InventoryInk.panel(g,226,49,208,120,0xd5101814,InventoryInk.LINE);
                InventoryInk.center(g,"Нет доступных позиций",330,102,192,7,InventoryInk.QUIET,false);
            }
            for (int row=0; row<PreparationEconomy.SALE_ROWS && row+data.offset<data.sources.size();row++) {
                int index=data.offset+row, y=49+row*20;
                var source=data.sources.get(index);
                boolean on=data.selected==index;
                boolean hover=mx>=226 && mx<434 && my>=y && my<y+20;
                BoardPanel.tile(g,226,y,208,19,on||hover?InventoryInk.GOLD:InventoryInk.LINE,InventoryInk.TILE);
                if (!source.icon().m_41619_()) {
                    // Safe local registry preview; source label and exact unit/count come from server.
                    BoardPanel.item(g,font,source.icon(),228,y+1,16);
                    if (hover) hovered=source.icon();
                }
                BoardPanel.label(g,font,source.label(),249,y+2,112,InventoryInk.PAPER);
                InventoryInk.type(g,source.location(),249,y+11,112,5.6f,InventoryInk.OLIVE,false);
                InventoryInk.right(g,"× "+source.n(),390,y+5,28,6.2f,InventoryInk.QUIET,false);
                InventoryInk.right(g,"+"+source.unit(),431,y+5,39,6.6f,InventoryInk.GOLD,true);
            }
            var item=data.current();
            if (item != null) {
                int max=data.availableSale(shop.limit);
                // Compare single food units only. The sale quote remains authoritative.
                var food = item.icon().m_41619_() ? null : shop.offers.values().stream()
                    .filter(o -> o.buy() && !o.previewOnly() && o.units() == 1
                        && ("bread".equals(o.id()) || "provisions".equals(o.kind()))
                        && o.icon().m_41720_() == item.icon().m_41720_())
                    .findFirst().orElse(null);
                InventoryInk.head(g,item.label(),226,177,food == null ? 150 : 102,InventoryInk.PAPER);
                if (food == null) {
                    InventoryInk.right(g,"+"+item.unit()+" / "+item.denomination(),434,177,72,6.3f,InventoryInk.QUIET,false);
                } else {
                    InventoryInk.right(g,"Продажа +"+item.unit()+" / "+item.denomination(),434,177,102,6.3f,InventoryInk.QUIET,false);
                    InventoryInk.right(g,"Покупка "+food.price()+" / шт.",434,224,98,6.3f,InventoryInk.QUIET,false);
                }
                choice(g,226,194,24,20,"−",ready&&data.amount>1,false,mx,my);
                InventoryInk.center(g,Integer.toString(data.amount),267,200,30,7.5f,InventoryInk.PAPER,true);
                choice(g,282,194,24,20,"+",ready&&data.amount<max,false,mx,my);
                InventoryInk.type(g,"Доступно: "+max,310,200,57,6,InventoryInk.QUIET,false);
                choice(g,367,194,67,20,"Всё",ready&&max>0,false,mx,my);
                long total=(long)data.amount*item.unit();
                BoardPanel.label(g,font,"К зачислению  +"+total,226,224,food == null ? 208 : 108,InventoryInk.GOLD);
                BoardPanel.label(g,font,"После продажи  "+(shop.limit+total),226,237,208,InventoryInk.OLIVE);
                valid=max>=data.amount && data.amount>0;
            } else {
                valid=false;
            }
            BoardPanel.label(g,font,(data.sources.isEmpty()?"0":(data.offset+1)+"–"+Math.min(data.offset+PreparationEconomy.SALE_ROWS,data.sources.size()))+" / "+data.sources.size(),
                226,249,208,InventoryInk.QUIET);
        } else {
            InventoryInk.panel(g,226,49,208,75,0xd5101814,InventoryInk.LINE);
            InventoryInk.head(g,"НАЛИЧНЫЕ",233,57,132,InventoryInk.PAPER);
            InventoryInk.right(g,Integer.toString(data.cashTotal),427,58,62,8,InventoryInk.GOLD,true);
            InventoryInk.text(g,"Сумма доступна в инвентаре",233,74,194,InventoryInk.QUIET);
            InventoryInk.text(g,"Для обмена переложите деньги сюда",233,91,194,InventoryInk.QUIET);
            InventoryInk.text(g,"из рюкзака или со склада",233,103,194,InventoryInk.QUIET);
            boolean deposit=data.cashOp.equals("deposit");
            choice(g,226,130,101,19,"Внести",ready,deposit,mx,my);
            choice(g,332,130,102,19,"Снять",ready,!deposit,mx,my);
            String cashHint = deposit ? "Внести на личный счёт" : "Выдать наличные в инвентарь";
            if (!deposit && data.cashWithdrawCapacity >= 0) {
                cashHint = "Место в инвентаре: "+data.cashWithdrawCapacity+" куп.";
            }
            InventoryInk.text(g,cashHint,226,157,208,InventoryInk.OLIVE);
            InventoryInk.panel(g,226,177,105,18,0xd5101814,InventoryInk.LINE);
            if(shop.cashInput!=null){g.m_280262_();shop.cashInput.m_88315_(g,mx,my,0);g.m_280262_();}
            choice(g,332,177,102,18,"Всё",ready&&shop.cashAvailable()>0,false,mx,my);
            int amount=shop.cashAmount(), max=shop.cashAvailable();
            choice(g,226,199,24,20,"−",ready&&amount>1,false,mx,my);
            InventoryInk.center(g,Integer.toString(amount),267,205,30,7.5f,InventoryInk.PAPER,true);
            choice(g,282,199,24,20,"+",ready&&amount<max,false,mx,my);
            InventoryInk.text(g,"Доступно: "+max,310,205,122,InventoryInk.QUIET);
            valid=amount>0 && amount<=max;
            BoardPanel.label(g,font,"Обмен 1 : 1   ·   "+(deposit?"+":"−")+amount,226,228,208,InventoryInk.GOLD);
            BoardPanel.label(g,font,"После обмена  "+(shop.limit+(deposit?amount:-amount)),226,240,208,InventoryInk.OLIVE);
        }
        String status=busy?"Ожидаем сервер…":!data.enabled?data.problem:shop.hasPlan()?"Сначала снимите план комплекта":shop.status;
        if (status.isEmpty() && shop.locked) status=shop.warehouseView.warning();
        if (status.isEmpty()) status=shop.section==SurvivalShopScreen.Section.SELL
            ? "ЛКМ: выбрать   ·   колесо: список" : "Введите сумму или выберите «Всё»";
        BoardPanel.label(g,font,status,226,259,208,data.enabled?InventoryInk.GOLD:InventoryInk.ALERT);
        String left=confirm?"Отмена":shop.hasPlan()?"Снять план":"Склад";
        choice(g,226,276,68,21,left,!busy,false,mx,my);
        String right=confirm?"Подтвердить":shop.section==SurvivalShopScreen.Section.SELL?"Проверить цену":"Проверить обмен";
        choice(g,298,276,136,21,right,ready&&valid,true,mx,my);
        return hovered;
    }
}
