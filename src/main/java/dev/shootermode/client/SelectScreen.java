package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.KitUtil;
import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.ItemStack;

public class SelectScreen extends Screen {
    private static final int GAP = 8;
    private static final int MIN_TILE = 110;
    private static final int MAX_TILE = 150;
    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    private JsonObject st;
    private int selTeam;
    private String selClass;
    private final List<SelectScreen.ClassView> views = new ArrayList<>();
    private int offset = 0;
    private int areaX;
    private int areaW;
    private int tilesY;
    private int tilesH;
    private int tileW;
    private int startX;
    private int visible;
    private int descY;
    private int descH;
    private boolean overflow;
    private SelectScreen.Arrow left;
    private SelectScreen.Arrow right;
    private ItemStack tooltip = ItemStack.f_41583_;
    private String survivalError = "";
    private final SurvivalSetupScreen rules;
    private static final int CLASS_ROW = 18;
    private static final int KIT_ROW = 20;
    private int classOffset;
    private int kitOffset;
    private int listRows;
    private int kitRows;
    private int listX;
    private int listW;
    private int previewX;
    private int previewW;
    private int kitX;
    private int kitW;
    private int panelY;
    private int panelBottom;
    private boolean noClass;
    private Button confirm;
    private int kitTop;
    private final List<Button> classButtons = new ArrayList<>();
    private List<ItemStack> displayedKit = List.of();

    public SelectScreen(JsonObject jsonObject) {
        this(jsonObject, null);
    }

    SelectScreen(JsonObject jsonObject, SurvivalSetupScreen survivalSetupScreen) {
        super(Component.m_237113_("Выбор класса"));
        this.st = jsonObject;
        this.rules = survivalSetupScreen;
        this.selTeam = jsonObject.get("myTeam").getAsInt();
        this.selClass = jsonObject.get("myClass").getAsString();
        if (this.selClass.isEmpty()) {
            this.selClass = null;
        }

        this.buildViews();
    }

    public void update(JsonObject jsonObject) {
        this.st = jsonObject;
        this.buildViews();
        if (this.survival() && this.selClass != null && this.find(this.selClass) == null) {
            this.selClass = null;
        }

        this.m_232761_();
    }

    private void buildViews() {
        this.views.clear();

        for (JsonElement jsonElement : this.st.getAsJsonArray("classes")) {
            JsonObject jsonObject = jsonElement.getAsJsonObject();
            SelectScreen.ClassView classView = new SelectScreen.ClassView();
            classView.id = jsonObject.get("id").getAsString();
            classView.name = jsonObject.get("n").getAsString();
            classView.desc = jsonObject.get("d").getAsString();
            classView.limit = jsonObject.get("lim").getAsInt();
            classView.rev = jsonObject.get("rev").getAsBoolean();
            classView.t0 = jsonObject.get("t0").getAsInt();
            classView.t1 = jsonObject.get("t1").getAsInt();
            if (jsonObject.has("kit")) {
                ArrayList<JsonObject> arrayList = new ArrayList<>();

                for (JsonElement jsonElement1 : jsonObject.getAsJsonArray("kit")) {
                    arrayList.add(jsonElement1.getAsJsonObject());
                }

                arrayList.sort((jsonObject2, jsonObject3) -> Integer.compare(jsonObject2.get("s").getAsInt(), jsonObject3.get("s").getAsInt()));

                for (JsonObject jsonObject1 : arrayList) {
                    int i = jsonObject1.get("s").getAsInt();
                    ItemStack itemStack = KitUtil.decode(jsonObject1.get("n").getAsString());
                    if (!itemStack.m_41619_()) {
                        if (i >= 36 && i <= 39) {
                            classView.armor[i - 36] = itemStack;
                        } else if (i == 40) {
                            classView.off = itemStack;
                            classView.items.add(itemStack);
                        } else {
                            if (classView.hand.m_41619_() && i <= 8) {
                                classView.hand = itemStack;
                            }

                            classView.items.add(itemStack);
                        }
                    }
                }
            }

            for (int j = 0; j < 4; j++) {
                ItemStack itemStack1 = classView.armor[j];
                if (!itemStack1.m_41619_()) {
                    classView.armorPoints = classView.armorPoints + sum(itemStack1, ARMOR_SLOTS[j], Attributes.f_22284_);
                    classView.toughness = classView.toughness + sum(itemStack1, ARMOR_SLOTS[j], Attributes.f_22285_);
                }
            }

            this.views.add(classView);
        }
    }

    private static double sum(ItemStack itemStack, EquipmentSlot equipmentSlot, Attribute attribute) {
        double d = 0.0;

        for (AttributeModifier attributeModifier : itemStack.m_41638_(equipmentSlot).get(attribute)) {
            if (attributeModifier.m_22217_() == Operation.ADDITION) {
                d += attributeModifier.m_22218_();
            }
        }

        return d;
    }

    private RemotePlayer dummy(SelectScreen.ClassView classView) {
        if (classView.dummy == null) {
            Minecraft minecraft = Minecraft.m_91087_();
            if (minecraft.f_91073_ == null || minecraft.f_91074_ == null) {
                return null;
            }

            RemotePlayer remotePlayer = new RemotePlayer(minecraft.f_91073_, minecraft.f_91074_.m_36316_());

            for (int i = 0; i < 4; i++) {
                remotePlayer.m_8061_(ARMOR_SLOTS[i], classView.armor[i].m_41777_());
            }

            remotePlayer.m_8061_(EquipmentSlot.MAINHAND, classView.hand.m_41777_());
            remotePlayer.m_8061_(EquipmentSlot.OFFHAND, classView.off.m_41777_());
            classView.dummy = remotePlayer;
        }

        return classView.dummy;
    }

    private String phase() {
        return this.st.get("phase").getAsString();
    }

    private boolean respawn() {
        return this.phase().equals("respawn");
    }

    public boolean survival() {
        return this.phase().equals("survival");
    }

    void launchError(String string) {
        this.survivalError = string;
    }

    private boolean teamMode() {
        return !this.survival() && !this.st.get("mode").getAsString().equals("br");
    }

    @Override
    public boolean m_6913_() {
        return this.respawn() || this.survival();
    }

    @Override
    public void m_7379_() {
        if (this.survival() && this.rules != null) {
            Minecraft.m_91087_().m_91152_(this.rules);
        } else {
            super.m_7379_();
        }
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    private int team() {
        return this.respawn() ? this.st.get("myTeam").getAsInt() : this.selTeam;
    }

    private boolean isFull(SelectScreen.ClassView classView) {
        int i = this.team() == 1 ? classView.t1 : classView.t0;
        boolean bl = classView.id.equals(this.st.get("myClass").getAsString()) && this.team() == this.st.get("myTeam").getAsInt();
        return classView.limit > 0 && this.teamMode() && i >= classView.limit && !bl;
    }

    @Override
    protected void m_7856_() {
        if (this.survival()) {
            this.initSurvival();
        } else {
            boolean bl = this.respawn();
            int i = this.f_96543_ / 2;
            byte b = 22;
            if (this.teamMode() && !bl) {
                JsonArray jsonArray = this.st.getAsJsonArray("teams");

                for (int j = 0; j < 2; j++) {
                    int k = j;
                    String string = jsonArray.get(j).getAsJsonObject().get("n").getAsString();
                    int l = jsonArray.get(j).getAsJsonObject().get("c").getAsInt();
                    String string1 = (this.selTeam == j ? "▶ " : "") + string + "  (" + l + ")";
                    boolean selected=string1.startsWith("▶ ");
                    this.m_142416_(MenuInk.button(i-150+j*152,b,148,20,selected?string1.substring(2):string1,
                        selected,false,()->{
                            this.selTeam=k;
                            this.m_232761_();
                        }));
                }

                b += 26;
            }

            int m = this.f_96544_ - 28;
            this.descH = Math.min(100, Math.max(66, this.f_96544_ / 4));
            this.descY = m - 6 - this.descH;
            this.tilesY = b + 4;
            this.tilesH = Math.max(50, this.descY - 6 - this.tilesY);
            this.areaX = 36;
            this.areaW = this.f_96543_ - 72;
            int n = this.views.size();
            int o = Math.max(1, (this.areaW + 8) / 118);
            this.overflow = n > o;
            this.visible = Math.max(1, Math.min(n, o));
            this.tileW = Math.min(150, (this.areaW - 8 * (this.visible - 1)) / this.visible);
            int p = this.visible * this.tileW + (this.visible - 1) * 8;
            this.startX = this.areaX + (this.areaW - p) / 2;
            this.offset = Math.max(0, Math.min(this.offset, Math.max(0, n - this.visible)));
            this.left = null;
            this.right = null;
            if (this.overflow) {
                int q = this.tilesY + this.tilesH / 2 - 22;
                this.left = this.m_142416_(new SelectScreen.Arrow(6, q, 26, 44, "←", () -> this.scroll(-1)));
                this.right = this.m_142416_(new SelectScreen.Arrow(this.f_96543_ - 32, q, 26, 44, "→", () -> this.scroll(1)));
                this.updateArrows();
            }

            if (!bl) {
                this.m_142416_(
                    MenuInk.button(i-50,m,100,22,this.st.get("chosen").getAsBoolean()?"Изменить выбор":"Готов",
                        false,true,()->this.sendChoose(false))
                );
                this.m_142416_(MenuInk.button(i-160,m,100,22,"Наблюдать",false,false,()->this.sendChoose(true)));
            }
        }
    }

    private int classCount() {
        return this.views.size() + 1;
    }

    private void initSurvival() {
        byte b = 5;
        int i = this.f_96543_ < 360 ? 5 : 10;
        int j = this.f_96543_ - 2 * i - 2 * b;
        int k = Math.min(150, j * 27 / 100);
        int l = Math.min(250, j * 37 / 100);
        this.listX = i;
        this.listW = k;
        this.previewX = this.listX + this.listW + b;
        this.previewW = j - k - l;
        this.kitX = this.previewX + this.previewW + b;
        this.kitW = l;
        this.panelY = 37;
        this.panelBottom = this.f_96544_ - 33;
        this.listRows = Math.max(1, (this.panelBottom - this.panelY - 43) / 18);
        this.kitTop = this.panelY + (this.kitClaimed() ? 30 : 18);
        this.kitRows = Math.max(1, (this.panelBottom - this.kitTop - 25) / 20);
        this.updateDisplayedKit();
        this.classOffset = Math.max(0, Math.min(this.classOffset, this.classCount() - this.listRows));
        this.kitOffset = Math.max(0, Math.min(this.kitOffset, this.displayedKit.size() - this.kitRows));
        this.classButtons.clear();

        for (int m = 0; m < Math.min(this.listRows, this.classCount() - this.classOffset); m++) {
            int n = this.classOffset + m;
            SelectScreen.ClassView classView = n < this.views.size() ? this.views.get(n) : null;
            boolean bl = classView == null ? this.noClass : classView.id.equals(this.selClass);
            String string = classView == null ? "Без класса" : classView.name;
            this.classButtons
                .add(
                    this.m_142416_(
                        TerminalUi.button(this.listX + 4, this.panelY + 18 + m * 18, this.listW - 8, 16, string, bl, false, () -> this.choosePreview(n))
                    )
                );
        }

        this.addPager(this.listX, this.listW, this.classOffset, this.listRows, this.classCount(), this::pageClasses);
        this.addPager(this.kitX, this.kitW, this.kitOffset, this.kitRows, this.displayedKit.size(), this::pageKit);
        int o = this.panelBottom + 6;
        this.m_142416_(
            TerminalUi.button(this.listX, o, Math.min(105, j / 2), 20, this.rules == null ? "Закрыть" : "Назад к правилам", false, false, this::m_7379_)
        );
        int p = Math.min(117, j / 2);
        this.confirm = this.m_142416_(
            TerminalUi.button(this.kitX + this.kitW - p, o, p, 20, "Подтвердить класс", false, true, () -> this.sendChoose(this.noClass))
        );
        this.confirm.f_93623_ = this.noClass || this.selClass != null;
    }

    private void choosePreview(int i) {
        this.noClass = i == this.views.size();
        this.selClass = this.noClass ? null : this.views.get(i).id;
        this.survivalError = "";
        this.kitOffset = 0;
        this.m_232761_();
        int j = i - this.classOffset;
        if (j >= 0 && j < this.classButtons.size()) {
            this.m_7522_(this.classButtons.get(j));
        }
    }

    private boolean kitClaimed() {
        return this.st.has("kitClaimed") && this.st.get("kitClaimed").getAsBoolean();
    }

    private void updateDisplayedKit() {
        SelectScreen.ClassView classView = this.selClass == null ? null : this.find(this.selClass);
        if (classView == null) {
            this.displayedKit = List.of();
        } else {
            ArrayList arrayList = new ArrayList();

            for (int i = 3; i >= 0; i--) {
                if (!classView.armor[i].m_41619_()) {
                    arrayList.add(classView.armor[i]);
                }
            }

            arrayList.addAll(classView.items);
            this.displayedKit = arrayList;
        }
    }

    private void addPager(int i, int j, int k, int l, int m, IntConsumer intConsumer) {
        if (m > l) {
            int n = this.panelBottom - 20;
            Button button = this.m_142416_(TerminalUi.button(i + 4, n, 24, 15, "‹", false, false, () -> intConsumer.accept(-l)));
            Button button1 = this.m_142416_(TerminalUi.button(i + j - 28, n, 24, 15, "›", false, false, () -> intConsumer.accept(l)));
            button.f_93623_ = k > 0;
            button1.f_93623_ = k + l < m;
        }
    }

    private void pageClasses(int i) {
        int j = Math.max(0, Math.min(this.classCount() - this.listRows, this.classOffset + i));
        if (j != this.classOffset) {
            this.classOffset = j;
            this.m_232761_();
        }
    }

    private void pageKit(int i) {
        int j = Math.max(0, Math.min(this.displayedKit.size() - this.kitRows, this.kitOffset + i));
        if (j != this.kitOffset) {
            this.kitOffset = j;
            this.m_232761_();
        }
    }

    private void renderSurvival(GuiGraphics guiGraphics, int i, int j, float f) {
        FieldInk.dim(guiGraphics);
        guiGraphics.m_280509_(0, 0, this.f_96543_, this.f_96544_, -652994283);
        TerminalUi.panel(guiGraphics, this.listX, 7, this.kitX + this.kitW - this.listX, 25, -14472668, -11050922);
        TerminalUi.label(guiGraphics, this.f_96547_, "SHOOTER MODE  /  ВЫБОР КЛАССА", this.listX + 6, 15, this.kitX + this.kitW - this.listX - 12, -987416);
        int k = this.panelBottom - this.panelY;
        TerminalUi.panel(guiGraphics, this.listX, this.panelY, this.listW, k, -15196389, -11050922);
        TerminalUi.panel(guiGraphics, this.previewX, this.panelY, this.previewW, k, -15196389, -11050922);
        TerminalUi.panel(guiGraphics, this.kitX, this.panelY, this.kitW, k, -15196389, -11050922);
        TerminalUi.label(guiGraphics, this.f_96547_, "КЛАССЫ", this.listX + 5, this.panelY + 6, this.listW - 10, -4274505);
        TerminalUi.label(guiGraphics, this.f_96547_, "ПРЕДПРОСМОТР", this.previewX + 5, this.panelY + 6, this.previewW - 10, -4274505);
        TerminalUi.label(guiGraphics, this.f_96547_, "СТАРТОВЫЙ НАБОР", this.kitX + 5, this.panelY + 6, this.kitW - 10, -4274505);
        if (this.kitClaimed()) {
            TerminalUi.label(guiGraphics, this.f_96547_, "Комплект уже получен", this.kitX + 5, this.panelY + 18, this.kitW - 10, -614066);
        }

        SelectScreen.ClassView classView = this.selClass == null ? null : this.find(this.selClass);
        if (classView != null) {
            int l = this.panelBottom - (classView.desc.isBlank() ? 16 : 27);
            int m = l - 6;
            int n = this.previewX + this.previewW / 2;
            int o = Math.max(6, Math.min(64, Math.min((m - this.panelY - 19) / 2, (this.previewW - 10) / 2)));
            RemotePlayer remotePlayer = this.dummy(classView);
            if (remotePlayer != null) {
                guiGraphics.m_280588_(this.previewX + 2, this.panelY + 17, this.previewX + this.previewW - 2, l - 1);

                try {
                    InventoryScreen.m_274545_(guiGraphics, n, m, o, n - i, m - o * 1.6F - j, remotePlayer);
                } finally {
                    guiGraphics.m_280618_();
                }
            }

            TerminalUi.label(guiGraphics, this.f_96547_, classView.name, this.previewX + 5, l, this.previewW - 10, -614066);
            if (!classView.desc.isBlank()) {
                TerminalUi.label(guiGraphics, this.f_96547_, classView.desc, this.previewX + 5, l + 12, this.previewW - 10, -4274505);
            }
        } else {
            TerminalUi.label(
                guiGraphics,
                this.f_96547_,
                this.noClass ? "Без набора класса" : "Выбери класс слева",
                this.previewX + 5,
                this.panelY + k / 2,
                this.previewW - 10,
                -4274505
            );
        }

        this.tooltip = ItemStack.f_41583_;
        if (this.displayedKit.isEmpty()) {
            TerminalUi.label(
                guiGraphics,
                this.f_96547_,
                classView == null && !this.noClass ? "Класс не выбран" : "Нет предметов",
                this.kitX + 5,
                this.panelY + k / 2,
                this.kitW - 10,
                -4274505
            );
        }

        for (int q = 0; q < Math.min(this.kitRows, this.displayedKit.size() - this.kitOffset); q++) {
            ItemStack itemStack = this.displayedKit.get(this.kitOffset + q);
            int t = this.kitX + 4;
            int v = this.kitTop + q * 20;
            int w = this.kitW - 8;
            boolean bl = i >= t && i < t + w && j >= v && j < v + 18;
            TerminalUi.panel(guiGraphics, t, v, w, 18, -14472668, bl ? -614066 : -11050922);
            String string = "×" + itemStack.m_41613_();
            int p = this.f_96547_.m_92895_(string);
            int preview = FieldLoadout.gun(itemStack) ? Math.max(16, Math.min(48, w - p - 48)) : 16;
            // Count is already aligned in its own column.
            FieldItemPreview.draw(guiGraphics, this.f_96547_, itemStack.m_255036_(1), t + 1, v + 1, preview, 16, false);
            TerminalUi.label(guiGraphics, this.f_96547_, itemStack.m_41786_().getString(), t + preview + 4, v + 5,
                w - p - preview - 10, -987416);
            lineText(guiGraphics, string, t + w - p - 4, v + 5, -4274505, false);
            if (bl) {
                this.tooltip = itemStack;
            }
        }

        if (this.classCount() > this.listRows) {
            this.drawPosition(guiGraphics, this.listX, this.listW, this.classOffset, this.listRows, this.classCount());
        }

        if (this.displayedKit.size() > this.kitRows) {
            this.drawPosition(guiGraphics, this.kitX, this.kitW, this.kitOffset, this.kitRows, this.displayedKit.size());
        }

        super.m_88315_(guiGraphics, i, j, f);
        if (!this.survivalError.isBlank()) {
            int r = this.listX + Math.min(105, (this.f_96543_ - 2 * this.listX - 10) / 2) + 4;
            int s = this.kitX + this.kitW - this.confirm.m_5711_() - r - 4;
            if (s >= 70) {
                TerminalUi.label(guiGraphics, this.f_96547_, this.survivalError, r, this.panelBottom + 12, s, -24179);
            } else {
                int u = Math.max(this.panelY + 18, this.panelBottom - 34);
                guiGraphics.m_280509_(this.listX + 2, u - 3, this.kitX + this.kitW - 2, u + 12, -182771685);
                TerminalUi.label(guiGraphics, this.f_96547_, this.survivalError, this.listX + 6, u, this.kitX + this.kitW - this.listX - 12, -24179);
            }
        }

        if (!this.tooltip.m_41619_()) {
            guiGraphics.m_280153_(this.f_96547_, this.tooltip, i, j);
        }
    }

    private void drawPosition(GuiGraphics guiGraphics, int i, int j, int k, int l, int m) {
        String string = k + 1 + "–" + Math.min(m, k + l) + "/" + m;
        if (this.f_96547_.m_92895_(string) <= j - 58) {
            centerText(guiGraphics, string, i + j / 2, this.panelBottom - 16, -4274505);
        }
    }

    private void scroll(int i) {
        this.offset = Math.max(0, Math.min(this.views.size() - this.visible, this.offset + i));
        this.updateArrows();
    }

    private void updateArrows() {
        if (this.left != null) {
            this.left.f_93623_ = this.offset > 0;
        }

        if (this.right != null) {
            this.right.f_93623_ = this.offset < this.views.size() - this.visible;
        }
    }

    private void sendChoose(boolean bl) {
        JsonObject jsonObject = new JsonObject();
        if (this.survival()) {
            if (!bl && this.selClass == null) {
                this.survivalError = "Выберите одну из карточек.";
            } else if (this.rules != null) {
                this.rules.confirmClass(this, bl ? "" : this.selClass);
            } else {
                jsonObject.addProperty("id", bl ? "" : this.selClass);
                Minecraft.m_91087_().m_91152_(new SurvivalSetupScreen.Transition(this, "class", "survivalChoose", jsonObject));
            }
        } else {
            jsonObject.addProperty("team", this.teamMode() ? this.selTeam : -1);
            if (this.selClass != null) {
                jsonObject.addProperty("class", this.selClass);
            }

            jsonObject.addProperty("spec", bl);
            if (bl || this.selClass != null) {
                if (bl || !this.teamMode() || this.selTeam >= 0 || this.respawn()) {
                    Net.toServer("choose", jsonObject.toString());
                }
            }
        }
    }

    private SelectScreen.ClassView tileAt(double d, double e) {
        if (!(e < this.tilesY) && !(e >= this.tilesY + this.tilesH)) {
            for (int i = 0; i < this.visible; i++) {
                int j = this.offset + i;
                if (j >= this.views.size()) {
                    break;
                }

                int k = this.startX + i * (this.tileW + 8);
                if (d >= k && d < k + this.tileW) {
                    return this.views.get(j);
                }
            }

            return null;
        } else {
            return null;
        }
    }

    @Override
    public boolean m_6375_(double d, double e, int i) {
        if (super.m_6375_(d, e, i)) {
            return true;
        } else if (this.survival()) {
            return false;
        } else {
            SelectScreen.ClassView classView = this.tileAt(d, e);
            if (classView != null && i == 0 && !this.isFull(classView)) {
                this.selClass = classView.id;
                this.survivalError = "";
                if (this.respawn()) {
                    this.sendChoose(false);
                }

                return true;
            } else {
                return false;
            }
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (this.survival()) {
            int i = f < 0.0 ? 1 : -1;
            if (e < this.panelY || e >= this.panelBottom || f == 0.0) {
                return super.m_6050_(d, e, f);
            } else if (d >= this.listX && d < this.listX + this.listW) {
                this.pageClasses(i);
                return true;
            } else if (d >= this.kitX && d < this.kitX + this.kitW) {
                this.pageKit(i);
                return true;
            } else {
                return super.m_6050_(d, e, f);
            }
        } else if (this.overflow) {
            this.scroll(f < 0.0 ? 1 : -1);
            return true;
        } else {
            return super.m_6050_(d, e, f);
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        if (this.survival()) {
            this.renderSurvival(guiGraphics, i, j, f);
        } else {
            MenuInk.dim(guiGraphics);
            this.lobbyHeader(guiGraphics);
            boolean bl = this.respawn();
            MatchUi.ignoreCentered(
                guiGraphics,
                this.f_96547_,
                this.survival() ? "Выберите класс выжившего" : (bl ? "Смена класса при возрождении" : "Выберите команду и класс"),
                this.f_96543_ / 2,
                8,
                -1
            );
            if (this.survival() && !this.survivalError.isEmpty()) {
                centerText(guiGraphics, this.f_96547_.m_92834_(this.survivalError, this.f_96543_ - 12), this.f_96543_ / 2, 17, -26232);
            }

            int k = this.st.get("left").getAsInt();
            if (k > 0) {
                MatchUi.ignoreLeft(guiGraphics, this.f_96547_, (bl ? "Возрождение: " : "До старта: ") + k + " с", this.f_96543_ - 120, 8, -22016, true);
            }

            this.tooltip = ItemStack.f_41583_;
            SelectScreen.ClassView classView = this.tileAt(i, j);
            MenuInk.panel(guiGraphics,this.areaX-4,this.tilesY-3,this.areaW+8,this.tilesH+6,MenuInk.PANEL,MenuInk.LINE);

            for (int l = 0; l < this.visible; l++) {
                int m = this.offset + l;
                if (m >= this.views.size()) {
                    break;
                }

                this.drawTile(guiGraphics, this.views.get(m), this.startX + l * (this.tileW + 8), i, j, this.views.get(m) == classView);
            }

            SelectScreen.ClassView classView1 = classView != null ? classView : (this.selClass == null ? null : this.find(this.selClass));
            this.drawDescription(guiGraphics, classView1, i, j);
            super.m_88315_(guiGraphics, i, j, f);
            if (!bl && this.teamMode() && this.selTeam < 0) {
                selectionStatus(guiGraphics,"Сначала выберите команду",MenuInk.PAPER);
            } else if (!bl && this.st.get("chosen").getAsBoolean()) {
                selectionStatus(guiGraphics,"Выбор принят. Можно изменить до старта.",MenuInk.QUIET);
            }

            if (!this.tooltip.m_41619_()) {
                guiGraphics.m_280153_(this.f_96547_, this.tooltip, i, j);
            }
        }
    }

    private void lobbyHeader(GuiGraphics g) {
        int w=this.f_96543_, h=this.f_96544_;
        MenuInk.panel(g,4,3,w-8,17,MenuInk.PANEL,MenuInk.LINE);
        FieldInk.icon(g,FieldAtlas.MARK,8,5,13,MenuInk.PAPER);
        int left=this.st.get("left").getAsInt();
        String timer=left>0?(this.respawn()?"До выхода ":"До старта ")+left+" с":"";
        int tw=timer.isEmpty()?0:this.f_96547_.m_92895_(timer)+8;
        String title=this.respawn()?"Смена класса":this.teamMode()?"Команда и класс":"Выбор класса";
        MenuInk.label(g,this.f_96547_,MatchUi.mode(this.st.get("mode").getAsString())+"  /  "+title,
            26,8,w-37-tw,MenuInk.PAPER);
        if(!timer.isEmpty())MenuInk.label(g,this.f_96547_,timer,w-tw-7,8,tw,MenuInk.PAPER);
        if(h>=80)MenuInk.panel(g,4,h-46,w-8,43,MenuInk.PANEL,MenuInk.LINE);
    }

    private SelectScreen.ClassView find(String string) {
        for (SelectScreen.ClassView classView : this.views) {
            if (classView.id.equals(string)) {
                return classView;
            }
        }

        return null;
    }

    private void drawTile(GuiGraphics guiGraphics, SelectScreen.ClassView classView, int i, int j, int k, boolean bl) {
        boolean bl1 = classView.id.equals(this.selClass);
        boolean bl2 = this.isFull(classView);
        int l = this.tilesY;
        MenuInk.panel(guiGraphics,i,l,this.tileW,this.tilesH,bl1?MenuInk.SELECTED:bl?AdminInk.HOVER:MenuInk.CONTROL,
            bl1?MenuInk.PAPER:bl?MenuInk.STRONG:MenuInk.LINE);
        RemotePlayer remotePlayer = this.dummy(classView);
        if (remotePlayer != null) {
            int m = Math.max(18, Math.min(75, (int)((this.tilesH - 44) / 1.95)));
            int n = l + this.tilesH - 30;
            guiGraphics.m_280588_(i + 1, l + 1, i + this.tileW - 1, l + this.tilesH - 1);
            InventoryScreen.m_274545_(guiGraphics, i + this.tileW / 2, n, m, i + this.tileW / 2.0F - j, n - m * 1.6F - k, remotePlayer);
            guiGraphics.m_280618_();
        }

        String string = this.f_96547_.m_92834_(classView.name, this.tileW - 8);
        centerText(guiGraphics,string,i+this.tileW/2,l+this.tilesH-25,MenuInk.PAPER);
        String string1 = "";
        if (classView.limit > 0 && this.teamMode()) {
            string1 = (this.team() == 1 ? classView.t1 : classView.t0) + "/" + classView.limit;
        }

        if (classView.rev) {
            string1 = string1 + (string1.isEmpty() ? "" : "  ") + "✚ медик";
        }

        if (!string1.isEmpty()) {
            centerText(guiGraphics,string1,i+this.tileW/2,l+this.tilesH-13,MenuInk.QUIET);
        }

        if (bl2) {
            guiGraphics.m_280509_(i + 1, l + 1, i + this.tileW - 1, l + this.tilesH - 1, -1610612736);
            centerText(guiGraphics, "ЗАНЯТ", i + this.tileW / 2, l + this.tilesH / 2 - 4, -39322);
        }
    }

    private void drawDescription(GuiGraphics guiGraphics, SelectScreen.ClassView classView, int i, int j) {
        int k = this.areaX;
        int l = this.descY;
        int m = this.areaW;
        MenuInk.panel(guiGraphics,k,l,m,this.descH,MenuInk.PANEL,MenuInk.LINE);
        if (classView == null) {
            centerText(guiGraphics, "Наведите курсор на класс, чтобы увидеть его снаряжение", k + m / 2, l + this.descH / 2 - 4, MenuInk.QUIET);
        } else {
            int n = l + 5;
            String string = classView.name + (classView.desc.isEmpty() ? "" : " — " + classView.desc);
            lineText(guiGraphics, this.f_96547_.m_92834_(string, m - 12), k + 6, n, -11649, true);
            n += 12;
            StringBuilder stringBuilder = new StringBuilder();
            stringBuilder.append("Броня: ").append(fmt(classView.armorPoints));
            if (classView.toughness > 0.0) {
                stringBuilder.append(" (прочность ").append(fmt(classView.toughness)).append(")");
            }

            stringBuilder.append("   Предметов: ").append(classView.items.size());
            if (!this.survival()) {
                stringBuilder.append("   Лимит в команде: ").append(classView.limit > 0 ? classView.limit : "нет");
            }

            if (classView.rev) {
                stringBuilder.append("   ✚ поднимает союзников");
            }

            lineText(guiGraphics, this.f_96547_.m_92834_(stringBuilder.toString(), m - 12), k + 6, n, -3355444, false);
            n += 13;
            ArrayList arrayList = new ArrayList();

            for (int o = 3; o >= 0; o--) {
                if (!classView.armor[o].m_41619_()) {
                    arrayList.add(classView.armor[o]);
                }
            }

            arrayList.addAll(classView.items);
            byte b = 120;
            int p = Math.max(1, (m - 12) / b);
            int q = Math.max(1, (l + this.descH - 3 - n) / 18);
            int r = p * q;

            for (int s = 0; s < arrayList.size() && s < r; s++) {
                if (s == r - 1 && arrayList.size() > r) {
                    lineText(guiGraphics, "… и ещё " + (arrayList.size() - s), k + 6 + s % p * b, n + s / p * 18 + 5, -4274505, false);
                    break;
                }

                ItemStack itemStack = (ItemStack)arrayList.get(s);
                int t = k + 6 + s % p * b;
                int u = n + s / p * 18;
                int preview = FieldLoadout.gun(itemStack) ? 46 : 16;
                FieldItemPreview.draw(guiGraphics, this.f_96547_, itemStack, t, u, preview, 16, false);
                String string1 = this.f_96547_.m_92834_(itemStack.m_41786_().getString(), b - preview - 6);
                lineText(guiGraphics, string1, t + preview + 3, u + 5, -1, false);
                if (i >= t && i < t + b - 2 && j >= u && j < u + 17) {
                    this.tooltip = itemStack;
                }
            }
        }
    }

    private static String fmt(double d) {
        return d == Math.rint(d) ? String.valueOf((int)d) : String.format(Locale.ROOT, "%.1f", d);
    }

    private void selectionStatus(GuiGraphics g,String title,int color) {
        int y=this.f_96544_-43;
        int w=Math.min(this.f_96543_-8,(int)FieldInk.width(title,6.6f,true)+20);
        MenuInk.panel(g,(this.f_96543_-w)/2,y,w,12,MenuInk.PANEL,MenuInk.LINE);
        FieldInk.center(g,title,this.f_96543_/2f,y+2.1f,w-6,6.6f,color,true);
    }

    private static void centerText(GuiGraphics g, String s, int x, int y, int c) {
        FieldInk.center(g,s,x,y+.3f,Math.max(1,2*Math.min(x,g.m_280182_()-x)-4),7.1f,c,true);
    }

    private static void lineText(GuiGraphics g, String s, int x, int y, int c, boolean bold) {
        FieldInk.type(g,s,x,y+.3f,g.m_280182_()-x-2,6.9f,c,bold);
    }

    private static final class Arrow extends Button {
        Arrow(int i, int j, int k, int l, String string, Runnable runnable) {
            super(i, j, k, l, Component.m_237113_(string), button -> runnable.run(), f_252438_);
        }

        @Override
        public void m_87963_(GuiGraphics guiGraphics, int k, int l, float f) {
            int x=this.m_252754_(), y=this.m_252907_(), w=this.m_5711_(), h=this.m_93694_();
            boolean hot=this.f_93623_ && this.m_198029_();
            MenuInk.panel(guiGraphics,x,y,w,h,hot?AdminInk.HOVER:MenuInk.CONTROL,hot?MenuInk.STRONG:MenuInk.LINE);
            FieldInk.icon(guiGraphics,"←".equals(this.m_6035_().getString())?FieldAtlas.BACK:FieldAtlas.NEXT,
                x+(w-15)/2f,y+(h-15)/2f,15,!this.f_93623_?AdminInk.SOFT:MenuInk.PAPER);
}
    }

    private static final class ClassView {
        String id;
        String name;
        String desc;
        int limit;
        boolean rev;
        int t0;
        int t1;
        final ItemStack[] armor = new ItemStack[]{ItemStack.f_41583_, ItemStack.f_41583_, ItemStack.f_41583_, ItemStack.f_41583_};
        ItemStack hand = ItemStack.f_41583_;
        ItemStack off = ItemStack.f_41583_;
        final List<ItemStack> items = new ArrayList<>();
        double armorPoints;
        double toughness;
        RemotePlayer dummy;
    }
}
