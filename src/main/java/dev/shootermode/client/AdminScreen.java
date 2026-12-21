package dev.shootermode.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.data.SettingDef;
import dev.shootermode.data.Settings;
import dev.shootermode.net.Net;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public class AdminScreen extends Screen {
    private static final String[] TABS = new String[]{"Игра", "Сознание", "Правила", "Битва", "Радар", "Классы", "Карта", "Конфиг"};
    private static final String[] GROUPS = new String[]{"game", "downed", "rules", "br", "radar"};
    private static final int ROW_H = 24;
    private static final int MARGIN = 12;
    private JsonObject snap;
    private static int tab = 0;
    private static int scroll = 0;
    private final List<AdminScreen.Row> rows = new ArrayList<>();
    private final List<AdminScreen.CommitBox> boxes = new ArrayList<>();
    private int top;
    private int bottom;
    private AdminPanelLayout.Header frame;
    private final AdminMapWidget.ViewState mapView = new AdminMapWidget.ViewState();
    private int mapTool = 0;
    private int selectedPoint = -1;
    private String pointNameDraft = "";
    private double pointRadiusDraft = 8.0;
    private int pointColorDraft = 16768290;
    private String configNameDraft = "config";
    private static final int[] PALETTE = new int[]{16733525, 5614335, 5635925, 16768290, 13395711, 16747570, 3331794, 16777215};

    public AdminScreen(JsonObject jsonObject) {
        super(Component.m_237113_("Настройки матча"));
        this.snap = jsonObject;
    }

    public void update(JsonObject jsonObject) {
        this.commitAll();
        this.snap = jsonObject;
        this.m_232761_();
    }

    @Override
    public boolean m_7043_() {
        return false;
    }

    @Override
    public void m_7861_() {
        this.commitAll();
    }

    private void commitAll() {
        for (AdminScreen.CommitBox commitBox : new ArrayList<>(this.boxes)) {
            commitBox.commit();
        }
    }

    @Override
    protected void m_7856_() {
        this.rows.clear();
        this.boxes.clear();
        this.frame = AdminPanelLayout.header(this.f_96543_, this.f_96544_, TABS.length);
        int i = AdminPanelLayout.columnsWidth(this.f_96543_, this.frame.columns());

        for (int j = 0; j < TABS.length; j++) {
            int k = j;
            Button button = TerminalUi.button(
                12 + j % this.frame.columns() * (i + 4), 30 + j / this.frame.columns() * 21, i, 18, TABS[j], j == tab, false, () -> {
                    if (tab != k) {
                        this.commitAll();
                        tab = k;
                        scroll = 0;
                        this.m_232761_();
                    }
                }
            );
            button.m_257544_(Tooltip.m_257550_(Component.m_237113_(TABS[j])));
            this.m_142416_(button);
        }

        this.top = this.frame.top();
        this.bottom = this.frame.bottom();
        if (tab < GROUPS.length) {
            this.buildSettingsTab(GROUPS[tab]);
        } else if (tab == 5) {
            this.buildClassesTab();
        } else if (tab == 6) {
            this.buildMapTab();
        } else {
            this.buildConfigTab();
        }

        for (AdminScreen.Row row : this.rows) {
            this.flow(row);

            for (AdminScreen.Placed placed : row.widgets) {
                this.m_142416_(placed.widget);
            }
        }

        this.layout();
    }

    private int ctlX() {
        return Math.max(this.f_96543_ / 2 + 10, this.f_96543_ - 200);
    }

    private boolean wideMap() {
        return AdminPanelLayout.wideMap(this.f_96543_, this.f_96544_);
    }

    private int mapLeftWidth() {
        if (!this.wideMap()) {
            return Math.max(1, this.f_96543_ - 24 - 7);
        } else {
            int i = this.f_96543_ - 36;
            int j = Math.max(72, this.bottom - this.top - 52);
            return Math.max(96, Math.min(i * 45 / 100, j));
        }
    }

    private int mapRightX() {
        return this.wideMap() ? 24 + this.mapLeftWidth() : 12;
    }

    private int mapRightWidth() {
        return Math.max(1, this.f_96543_ - this.mapRightX() - 12 - 7);
    }

    private AdminScreen.Row row(String string) {
        AdminScreen.Row row = new AdminScreen.Row();
        row.label = string;
        this.rows.add(row);
        return row;
    }

    private AdminScreen.Row header(String string) {
        AdminScreen.Row row = this.row(string);
        row.color = -614066;
        row.heading = true;
        return row;
    }

    private Button btn(String string, int i, Runnable runnable) {
        Button button = TerminalUi.button(0, 0, i, 18, string, false, false, runnable);
        button.m_257544_(Tooltip.m_257550_(Component.m_237113_(string)));
        return button;
    }

    private void palette(AdminScreen.Row row, int i, int j, IntConsumer intConsumer) {
        for (int k = 0; k < PALETTE.length; k++) {
            int l = PALETTE[k];
            row.widgets.add(new AdminScreen.Placed(new AdminScreen.ColorSwatch(l, (j & 16777215) == l, () -> intConsumer.accept(l)), i + k * 18));
        }
    }

    private static String hex(int i) {
        return String.format(Locale.ROOT, "%06X", i & 16777215);
    }

    private static int parseColor(JsonObject jsonObject, String string, int i) {
        if (!jsonObject.has(string)) {
            return i;
        } else {
            try {
                String string1 = jsonObject.get(string).getAsString();
                if (string1.startsWith("#")) {
                    string1 = string1.substring(1);
                }

                return Integer.parseInt(string1, 16) & 16777215;
            } catch (RuntimeException runtimeException) {
                return i;
            }
        }
    }

    private void act(String string, Object... objects) {
        JsonObject jsonObject = new JsonObject();
        jsonObject.addProperty("a", string);

        for (byte b = 0; b + 1 < objects.length; b += 2) {
            Object object = objects[b + 1];
            if (object instanceof Number number) {
                jsonObject.addProperty((String)objects[b], number);
            } else if (object instanceof Boolean boolean_) {
                jsonObject.addProperty((String)objects[b], boolean_);
            } else {
                jsonObject.addProperty((String)objects[b], String.valueOf(object));
            }
        }

        this.act(jsonObject);
    }

    private void act(JsonObject jsonObject) {
        Net.toServer("admin", jsonObject.toString());
    }

    private double val(SettingDef settingDef) {
        JsonObject jsonObject = this.snap.getAsJsonObject("settings").getAsJsonObject("values");
        return jsonObject.has(settingDef.key()) ? jsonObject.get(settingDef.key()).getAsDouble() : settingDef.def();
    }

    private static String fmtNum(SettingDef settingDef, double d) {
        return settingDef.type() == SettingDef.Type.FLOAT ? String.format(Locale.ROOT, "%.1f", d) : String.valueOf(Math.round(d));
    }

    private void buildSettingsTab(String string) {
        int i = this.ctlX();
        if (string.equals("game")) {
            JsonObject jsonObject = this.snap.getAsJsonObject("game");
            this.header("Состояние PvP: " + jsonObject.get("status").getAsString());
            if (jsonObject.has("survivalEnabled")) {
                boolean bl = jsonObject.get("survivalEnabled").getAsBoolean();
                boolean bl1 = !jsonObject.has("survivalHere") || jsonObject.get("survivalHere").getAsBoolean();
                boolean bl2 = bl1 && "IDLE".equals(jsonObject.get("st").getAsString());
                AdminScreen.Row row = this.row("Выживание: " + (bl ? "включено" : "выключено"));
                Button button = TerminalUi.button(
                    0,
                    0,
                    124,
                    18,
                    bl ? "Стоп: Выживание" : "Выживание…",
                    false,
                    !bl,
                    () -> {
                        if (bl) {
                            this.act("survivalStop");
                        } else {
                            Minecraft.m_91087_()
                                .m_91152_(
                                    new SurvivalSetupScreen(
                                        this,
                                        jsonObject.has("breach") && jsonObject.get("breach").getAsBoolean(),
                                        !jsonObject.has("waves") || jsonObject.get("waves").getAsBoolean()
                                    )
                                );
                        }
                    }
                );
                button.f_93623_ = bl || bl2;
                row.widgets.add(new AdminScreen.Placed(button, 12));
                row.widgets
                    .add(
                        new AdminScreen.Placed(
                            this.btn(
                                "Управление",
                                104,
                                () -> Minecraft.m_91087_()
                                    .m_91152_(
                                        new SurvivalSetupScreen(
                                                this,
                                                jsonObject.has("breach") && jsonObject.get("breach").getAsBoolean(),
                                                !jsonObject.has("waves") || jsonObject.get("waves").getAsBoolean()
                                            )
                                            .startOnControls()
                                    )
                            ),
                            140
                        )
                    );
                if (bl && jsonObject.has("survivalPending") && jsonObject.get("survivalPending").getAsBoolean()) {
                    AdminScreen.Row row1 = this.row("");
                    row1.widgets.add(new AdminScreen.Placed(this.btn("Продолжить выбор класса", 160, () -> this.act("survivalResume")), 12));
                }

                if (!bl1) {
                    this.row("Игровые действия выживания доступны только в обычном мире.");
                } else if (!bl && !bl2) {
                    this.row("Для выживания сначала остановите PvP-матч.");
                }
            }

            this.header("РЕЖИМЫ  /  ЗАПУСК МАТЧА");
            AdminScreen.Row row5 = this.row("");
            row5.widgets.add(new AdminScreen.Placed(this.btn("Стенка на стенку", 130, () -> this.act("start", "mode", "tdm")), 12));
            row5.widgets.add(new AdminScreen.Placed(this.btn("Захват точек", 112, () -> this.act("start", "mode", "capture")), 146));
            row5.widgets.add(new AdminScreen.Placed(this.btn("Королевская битва", 80, () -> this.act("start", "mode", "br")), 262));
            row5.widgets.add(new AdminScreen.Placed(this.btn("СТОП", 44, () -> this.act("stop")), 346));
            AdminScreen.Row row6 = this.row("После матча все — наблюдатели:");
            row6.widgets.add(new AdminScreen.Placed(this.btn("Вернуть всех в игру", 130, () -> this.act("release")), i));
        }

        for (SettingDef settingDef : Settings.DEFS) {
            if (settingDef.group().equals(string)) {
                AdminScreen.Row row7 = this.row(settingDef.label());
                double d = this.val(settingDef);
                if (settingDef.type() == SettingDef.Type.BOOL) {
                    boolean bl3 = d >= 0.5;
                    Button button1 = this.btn(bl3 ? "Включено" : "Выключено", 90, () -> this.act("set", "k", settingDef.key(), "v", bl3 ? 0 : 1));
                    row7.widgets.add(new AdminScreen.Placed(button1, i));
                } else {
                    double e = settingDef.type() == SettingDef.Type.FLOAT
                        ? 0.1
                        : (settingDef.max() - settingDef.min() >= 500.0 ? 10 : (settingDef.max() - settingDef.min() >= 100.0 ? 5 : 1));
                    row7.widgets.add(new AdminScreen.Placed(this.btn("−", 18, () -> this.act("set", "k", settingDef.key(), "v", d - e)), i));
                    AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(60, fmtNum(settingDef, d), string3 -> {
                        try {
                            this.act("set", "k", settingDef.key(), "v", Double.parseDouble(string3.replace(',', '.')));
                        } catch (NumberFormatException numberFormatException) {
                        }
                    });
                    commitBox.m_94153_(string3 -> string3.matches("[0-9.,\\-]*"));
                    row7.widgets.add(new AdminScreen.Placed(commitBox, i + 22));
                    row7.widgets.add(new AdminScreen.Placed(this.btn("+", 18, () -> this.act("set", "k", settingDef.key(), "v", d + e)), i + 86));
                }
            }
        }

        if (string.equals("rules")) {
            this.header("Запрещённые предметы (удаляются у игроков)");

            for (JsonElement jsonElement : this.snap.getAsJsonArray("banned")) {
                String string1 = jsonElement.getAsString();
                AdminScreen.Row row9 = this.row(string1);
                row9.widgets.add(new AdminScreen.Placed(this.btn("Убрать", 60, () -> this.act("banRemove", "id", string1)), i));
            }

            AdminScreen.Row row2 = this.row("Добавить предмет (modid:item):");
            AdminScreen.CommitBox commitBox1 = new AdminScreen.CommitBox(150, "", string3 -> {
                if (!string3.isBlank()) {
                    this.act("banAdd", "id", string3.trim());
                }
            });
            row2.widgets.add(new AdminScreen.Placed(commitBox1, i - 40));
            this.header("Блоки, которые можно ставить при запрете строительства");
            if (this.snap.has("placeAllowed")) {
                for (JsonElement jsonElement1 : this.snap.getAsJsonArray("placeAllowed")) {
                    String string2 = jsonElement1.getAsString();
                    AdminScreen.Row row10 = this.row(string2);
                    row10.widgets.add(new AdminScreen.Placed(this.btn("Убрать", 60, () -> this.act("placeRemove", "id", string2)), i));
                }
            }

            AdminScreen.Row row8 = this.row("Добавить блок (modid:block):");
            AdminScreen.CommitBox commitBox2 = new AdminScreen.CommitBox(150, "", string3 -> {
                if (!string3.isBlank()) {
                    this.act("placeAdd", "id", string3.trim());
                }
            });
            row8.widgets.add(new AdminScreen.Placed(commitBox2, i - 40));
        }

        if (string.equals("br")) {
            AdminScreen.Row row3 = this.row("Зона и случайный спавн настраиваются вокруг центра битвы (вкладка «Карта»).");
            row3.color = -5592406;
        }

        if (string.equals("radar")) {
            AdminScreen.Row row4 = this.row("Враги на карту не попадают никогда: сервер шлёт только позиции союзников.");
            row4.color = -5592406;
        }
    }

    private void buildClassesTab() {
        int i = this.ctlX();
        this.header("Набор класса берётся из вашего инвентаря: соберите его и нажмите «Набор ← инвентарь».");
        AdminScreen.Row row = this.row("Новый класс (имя) → из вашего инвентаря:");
        AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(120, "", string1 -> {});
        row.widgets.add(new AdminScreen.Placed(commitBox, i - 60));
        row.widgets.add(new AdminScreen.Placed(this.btn("Создать", 62, () -> this.act("classNew", "name", commitBox.m_94155_())), i + 66));

        for (JsonElement jsonElement : this.snap.getAsJsonArray("classes")) {
            JsonObject jsonObject = jsonElement.getAsJsonObject();
            String string = jsonObject.get("id").getAsString();
            AdminScreen.Row row1 = this.header("── " + jsonObject.get("n").getAsString() + " (" + string + ")");
            AdminScreen.Row row2 = this.row("Название / лимит на команду (0 = без) / медик:");
            row2.widgets
                .add(
                    new AdminScreen.Placed(
                        new AdminScreen.CommitBox(110, jsonObject.get("n").getAsString(), string2 -> this.act("classEdit", "id", string, "name", string2)),
                        i - 60
                    )
                );
            AdminScreen.CommitBox commitBox1 = new AdminScreen.CommitBox(30, String.valueOf(jsonObject.get("lim").getAsInt()), string2 -> {
                try {
                    this.act("classEdit", "id", string, "lim", Integer.parseInt(string2.trim()));
                } catch (NumberFormatException numberFormatException) {
                }
            });
            commitBox1.m_94153_(string1 -> string1.matches("[0-9]*"));
            row2.widgets.add(new AdminScreen.Placed(commitBox1, i + 54));
            boolean bl = jsonObject.get("rev").getAsBoolean();
            row2.widgets
                .add(new AdminScreen.Placed(this.btn(bl ? "Медик: да" : "Медик: нет", 66, () -> this.act("classEdit", "id", string, "rev", !bl)), i + 90));
            AdminScreen.Row row3 = this.row("Описание:");
            row3.widgets
                .add(
                    new AdminScreen.Placed(
                        new AdminScreen.CommitBox(
                            Math.min(250, this.f_96543_ - i - 40 + 100),
                            jsonObject.get("d").getAsString(),
                            string2 -> this.act("classEdit", "id", string, "desc", string2)
                        ),
                        i - 90
                    )
                );
            AdminScreen.Row row4 = this.row("");
            row4.widgets.add(new AdminScreen.Placed(this.btn("Набор ← мой инвентарь", 130, () -> this.act("classCapture", "id", string)), 12));
            row4.widgets.add(new AdminScreen.Placed(this.btn("Выдать мне (заменит инвентарь)", 170, () -> this.act("classGive", "id", string)), 146));
            row4.widgets.add(new AdminScreen.Placed(this.btn("Удалить", 60, () -> this.act("classDelete", "id", string)), 320));
            JsonArray jsonArray = jsonObject.getAsJsonArray("items");
            StringBuilder stringBuilder = new StringBuilder("Набор: ");
            int j = 0;

            for (JsonElement jsonElement1 : jsonArray) {
                if (j++ > 0) {
                    stringBuilder.append(", ");
                }

                stringBuilder.append(jsonElement1.getAsString());
            }

            if (jsonArray.isEmpty()) {
                stringBuilder.append("пусто");
            }

            AdminScreen.Row row5 = this.row(stringBuilder.toString());
            row5.color = -5592406;
        }
    }

    private void buildMapTab() {
        JsonObject jsonObject = this.snap.getAsJsonObject("map");
        if (this.selectedPoint >= jsonObject.getAsJsonArray("points").size()) {
            this.selectedPoint = -1;
        }

        int i = this.mapRightWidth();
        int j = (i - 4) / 2;
        this.header("Настройки карты");
        String[] strings = new String[]{
            "Спавн «" + jsonObject.get("n0").getAsString() + "»", "Спавн «" + jsonObject.get("n1").getAsString() + "»", "Точка захвата"
        };
        this.row("Добавление: " + strings[this.mapTool]);
        AdminScreen.Row row = this.row("");

        for (int k = 0; k < 2; k++) {
            int l = k;
            row.widgets.add(new AdminScreen.Placed(this.btn((this.mapTool == k ? "▶ " : "") + "Спавн " + (k + 1), j, () -> {
                this.mapTool = l;
                this.m_232761_();
            }), k * (j + 4)));
        }

        AdminScreen.Row row8 = this.row("");
        row8.widgets.add(new AdminScreen.Placed(this.btn((this.mapTool == 2 ? "▶ " : "") + "Точка захвата", i - 60, () -> {
            this.mapTool = 2;
            this.m_232761_();
        }), 0));
        row8.widgets.add(new AdminScreen.Placed(this.btn("К себе", 56, this.mapView::centerOnPlayer), i - 56));
        int r = this.wideMap()
            ? Math.max(36, Math.min(this.mapLeftWidth(), this.bottom - this.top - 52))
            : Math.max(36, Math.min(144, this.bottom - this.top - 30));
        AdminScreen.Row row1 = this.row("");
        row1.area = this.wideMap() ? 1 : 3;
        row1.fixedY = this.top;
        row1.height = r + 4;
        AdminMapWidget adminMapWidget = new AdminMapWidget(0, 0, this.mapLeftWidth(), r, jsonObject, this.mapView, () -> this.mapTool, jsonObject2 -> {
            if (jsonObject2.get("a").getAsString().equals("pointAddAt")) {
                jsonObject2.addProperty("name", this.pointNameDraft);
                jsonObject2.addProperty("r", this.pointRadiusDraft);
                jsonObject2.addProperty("color", hex(this.pointColorDraft));
            }

            this.act(jsonObject2);
        }, w -> this.selectedPoint = w);
        row1.widgets.add(new AdminScreen.Placed(adminMapWidget, 0));
        String[] strings1 = new String[]{"ЛКМ — метка · ПКМ — удалить", "Метку можно перетаскивать", "Фон — сдвиг карты", "Колесо — масштаб"};
        int m = this.top + row1.height;

        for (String string : strings1) {
            AdminScreen.Row row2 = this.row(string);
            row2.area = this.wideMap() ? 1 : 2;
            row2.fixedY = m;
            row2.height = 12;
            row2.color = -5592406;
            m += row2.height;
        }

        this.row("Названия команд:");
        AdminScreen.Row row9 = this.row("");
        row9.widgets
            .add(
                new AdminScreen.Placed(
                    new AdminScreen.CommitBox(
                        j, jsonObject.get("n0").getAsString(), string1 -> this.act("names", "n0", string1, "n1", jsonObject.get("n1").getAsString())
                    ),
                    0
                )
            );
        row9.widgets
            .add(
                new AdminScreen.Placed(
                    new AdminScreen.CommitBox(
                        j, jsonObject.get("n1").getAsString(), string1 -> this.act("names", "n0", jsonObject.get("n0").getAsString(), "n1", string1)
                    ),
                    j + 4
                )
            );

        for (int s = 0; s < 2; s++) {
            int v = parseColor(jsonObject, s == 0 ? "c0" : "c1", s == 0 ? PALETTE[0] : PALETTE[1]);
            this.row("Цвет команды «" + jsonObject.get(s == 0 ? "n0" : "n1").getAsString() + "»:");
            AdminScreen.Row row14 = this.row("");
            int teamIndex = s;
            this.palette(row14, 0, v, x -> this.act("teamColor", "team", teamIndex, "color", hex(x)));
        }

        for (int t = 0; t < 2; t++) {
            int u = t;
            this.row("Спавн «" + jsonObject.get(t == 0 ? "n0" : "n1").getAsString() + "»: точек " + jsonObject.get(t == 0 ? "s0" : "s1").getAsInt());
            AdminScreen.Row row12 = this.row("");
            row12.widgets.add(new AdminScreen.Placed(this.btn("+ здесь", 52, () -> this.act("spawnAdd", "team", u)), 0));
            row12.widgets.add(new AdminScreen.Placed(this.btn("Очистить", 56, () -> this.act("spawnClear", "team", u)), 56));
            row12.widgets.add(new AdminScreen.Placed(this.btn("ТП", 26, () -> this.act("tp", "kind", u == 0 ? "s0" : "s1", "i", 0)), 116));
        }

        this.row("Центр битвы: " + jsonObject.get("br").getAsString());
        AdminScreen.Row row10 = this.row("");
        row10.widgets.add(new AdminScreen.Placed(this.btn("Здесь", 44, () -> this.act("brSet")), 0));
        row10.widgets.add(new AdminScreen.Placed(this.btn("Сброс", 44, () -> this.act("brClear")), 48));
        row10.widgets.add(new AdminScreen.Placed(this.btn("ТП", 26, () -> this.act("tp", "kind", "br")), 96));
        this.row("Возврат после матча: " + jsonObject.get("lobby").getAsString());
        AdminScreen.Row row11 = this.row("");
        row11.widgets.add(new AdminScreen.Placed(this.btn("Здесь", 44, () -> this.act("lobbySet")), 0));
        row11.widgets.add(new AdminScreen.Placed(this.btn("Сброс", 44, () -> this.act("lobbyClear")), 48));
        row11.widgets.add(new AdminScreen.Placed(this.btn("ТП", 26, () -> this.act("tp", "kind", "lobby")), 96));
        this.header("Точки захвата");
        this.row("Новая точка: имя / радиус:");
        AdminScreen.Row row13 = this.row("");
        AdminScreen.CommitBox commitBox1 = new AdminScreen.CommitBox(Math.min(90, i - 44), this.pointNameDraft, string1 -> this.pointNameDraft = string1);
        AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(36, String.valueOf((int)this.pointRadiusDraft), string1 -> {
            try {
                this.pointRadiusDraft = Math.max(2.0, Math.min(64.0, Double.parseDouble(string1)));
            } catch (NumberFormatException numberFormatException) {
            }
        });
        commitBox.m_94153_(string1 -> string1.matches("[0-9]*"));
        row13.widgets.add(new AdminScreen.Placed(commitBox1, 0));
        row13.widgets.add(new AdminScreen.Placed(commitBox, Math.min(90, i - 44) + 4));
        AdminScreen.Row row3 = this.row("");
        row3.widgets
            .add(
                new AdminScreen.Placed(
                    this.btn(
                        "Добавить в текущей позиции",
                        Math.min(i, 170),
                        () -> this.act("pointAdd", "name", this.pointNameDraft, "r", this.pointRadiusDraft, "color", hex(this.pointColorDraft))
                    ),
                    0
                )
            );
        int n = this.pointColorDraft;
        if (this.selectedPoint >= 0 && this.selectedPoint < jsonObject.getAsJsonArray("points").size()) {
            n = parseColor(jsonObject.getAsJsonArray("points").get(this.selectedPoint).getAsJsonObject(), "c", this.pointColorDraft);
        }

        this.row(this.selectedPoint >= 0 ? "Цвет выбранной точки:" : "Цвет новой точки:");
        AdminScreen.Row row4 = this.row("");
        this.palette(row4, 0, n, w -> {
            if (this.selectedPoint >= 0 && this.selectedPoint < jsonObject.getAsJsonArray("points").size()) {
                this.act("pointColor", "i", this.selectedPoint, "color", hex(w));
            } else {
                this.pointColorDraft = w;
                this.m_232761_();
            }
        });
        int o = 0;

        for (JsonElement jsonElement : jsonObject.getAsJsonArray("points")) {
            int p = o++;
            JsonObject jsonObject1 = jsonElement.getAsJsonObject();
            double d = jsonObject1.get("r").getAsDouble();
            int q = parseColor(jsonObject1, "c", PALETTE[3]);
            AdminScreen.Row row5 = this.row(
                "Точка "
                    + jsonObject1.get("n").getAsString()
                    + " · X "
                    + jsonObject1.get("x").getAsInt()
                    + " Z "
                    + jsonObject1.get("z").getAsInt()
                    + " · R "
                    + (int)d
            );
            row5.color = 0xFF000000 | q;
            AdminScreen.Row row6 = this.row("");
            row6.widgets.add(new AdminScreen.Placed(this.btn("ТП", 24, () -> this.act("tp", "kind", "point", "i", p)), 0));
            row6.widgets.add(new AdminScreen.Placed(this.btn("−", 16, () -> this.act("pointRadius", "i", p, "r", d - 1.0)), 27));
            row6.widgets.add(new AdminScreen.Placed(this.btn("+", 16, () -> this.act("pointRadius", "i", p, "r", d + 1.0)), 46));
            row6.widgets.add(new AdminScreen.Placed(this.btn("Сюда", 34, () -> this.act("pointMove", "i", p)), 65));
            row6.widgets.add(new AdminScreen.Placed(this.btn("Удалить", 48, () -> this.act("pointDelete", "i", p)), 102));
            AdminScreen.Row row7 = this.row("");
            this.palette(row7, 0, q, x -> this.act("pointColor", "i", p, "color", hex(x)));
        }

        for (AdminScreen.Row row15 : this.rows) {
            if (row15.area == 0) {
                row15.area = 2;
            }
        }
    }

    private void buildConfigTab() {
        int i = this.ctlX();
        this.header("Один файл содержит настройки всех разделов, классы с наборами и все метки карты.");
        AdminScreen.Row row = this.row("Файлы хранятся на сервере. Экспорт можно перенести в configs другого мира/сервера и импортировать.");
        row.color = -5592406;
        AdminScreen.Row row1 = this.row("config/shootermode/configs — сохранения · config/shootermode/exports — экспорт");
        row1.color = -5592406;
        AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(150, this.configNameDraft, string2 -> this.configNameDraft = string2);
        AdminScreen.Row row2 = this.row("Имя конфигурации (без .json):");
        row2.widgets.add(new AdminScreen.Placed(commitBox, i - 40));
        AdminScreen.Row row3 = this.row("");
        row3.widgets.add(new AdminScreen.Placed(this.btn("Сохранить", 90, () -> this.act("configSave", "name", commitBox.m_94155_())), 12));
        row3.widgets.add(new AdminScreen.Placed(this.btn("Экспортировать", 110, () -> this.act("configExport", "name", commitBox.m_94155_())), 106));
        row3.widgets.add(new AdminScreen.Placed(this.btn("Импорт из файла…", 160, this::importConfigFromFile), 220));
        this.header("Доступные файлы");
        if (this.snap.has("configs") && !this.snap.getAsJsonArray("configs").isEmpty()) {
            for (JsonElement jsonElement : this.snap.getAsJsonArray("configs")) {
                JsonObject jsonObject = jsonElement.getAsJsonObject();
                String string = jsonObject.get("n").getAsString();
                String string1 = jsonObject.get("src").getAsString();
                AdminScreen.Row row5 = this.row((string1.equals("export") ? "[Экспорт] " : "[Сохранение] ") + string);
                row5.widgets.add(new AdminScreen.Placed(this.btn("Имя в поле", 78, () -> {
                    this.configNameDraft = string;
                    commitBox.m_94144_(string);
                }), i - 62));
                row5.widgets.add(new AdminScreen.Placed(this.btn("Импорт", 66, () -> this.act("configImport", "name", string, "source", string1)), i + 22));
                row5.widgets.add(new AdminScreen.Placed(this.btn("Удалить", 60, () -> this.act("configDelete", "name", string, "source", string1)), i + 92));
            }
        } else {
            AdminScreen.Row row4 = this.row("Пока нет сохранённых или экспортированных конфигураций.");
            row4.color = -5592406;
        }
    }

    private void importConfigFromFile() {
        String string;
        try (MemoryStack memoryStack = MemoryStack.stackPush()) {
            PointerBuffer pointerBuffer = memoryStack.mallocPointer(1);
            pointerBuffer.put(memoryStack.UTF8("*.json")).flip();
            string = TinyFileDialogs.tinyfd_openFileDialog("Импорт конфигурации Shooter Mode", "", pointerBuffer, "JSON-файлы (*.json)", false);
        } catch (UnsatisfiedLinkError | RuntimeException runtimeException) {
            configFileError("Не удалось открыть файловый менеджер: " + runtimeException.getMessage());
            return;
        }

        if (string != null && !string.isBlank()) {
            try {
                Path path = Path.of(string);
                if (Files.size(path) > 524288L) {
                    configFileError("Файл слишком большой (максимум 512 КБ).");
                    return;
                }

                String string1 = Files.readString(path);
                int i = Math.max(1, (string1.length() + 4000 - 1) / 4000);
                this.act("configUploadBegin", "chunks", i);

                for (short s = 0; s < string1.length(); s += 4000) {
                    this.act("configUploadChunk", "data", string1.substring(s, Math.min(string1.length(), s + 4000)));
                }

                this.act("configUploadFinish");
            } catch (Exception exception) {
                configFileError("Не удалось прочитать файл: " + exception.getMessage());
            }
        }
    }

    private static void configFileError(String string) {
        LocalPlayer localPlayer = Minecraft.m_91087_().f_91074_;
        if (localPlayer != null) {
            localPlayer.m_5661_(Component.m_237113_(string), false);
        }
    }

    private int contentHeight() {
        int i = 0;

        for (AdminScreen.Row row : this.rows) {
            if (row.area != 1) {
                i += row.height;
            }
        }

        return i;
    }

    private void flow(AdminScreen.Row row) {
        row.drawX = tab == 6 && this.wideMap() && row.area != 1 ? this.mapRightX() : 12;
        row.drawW = tab == 6 && this.wideMap() ? (row.area == 1 ? this.mapLeftWidth() : this.mapRightWidth()) : Math.max(1, this.f_96543_ - 24 - 7);
        if (row.area != 1 && row.area != 3) {
            int[] i = new int[row.widgets.size()];

            for (int j = 0; j < i.length; j++) {
                i[j] = row.widgets.get(j).widget.m_5711_() + (row.widgets.get(j).widget instanceof AdminScreen.CommitBox ? 3 : 0);
            }

            row.flow = AdminPanelLayout.controls(row.drawW, !row.label.isEmpty(), row.heading, i);
            row.height = row.flow.height();
        }
    }

    private void layout() {
        int i = Math.max(1, this.bottom - this.top);
        scroll = Math.max(0, Math.min(Math.max(0, this.contentHeight() - i), scroll));
        int j = this.top - scroll;

        for (AdminScreen.Row row : this.rows) {
            boolean bl = row.area == 1;
            row.drawY = bl ? row.fixedY : j;
            row.inView = row.drawY >= this.top && row.drawY + row.height <= this.bottom;

            for (int k = 0; k < row.widgets.size(); k++) {
                AdminScreen.Placed placed = row.widgets.get(k);
                boolean bl1 = placed.widget instanceof AdminScreen.CommitBox;
                int l = row.flow == null ? placed.x : row.flow.xs()[k] + (bl1 ? 3 : 0);
                int m = row.flow == null ? 2 : row.flow.ys()[k] + (bl1 ? 4 : 0);
                if (row.flow != null) {
                    placed.widget.m_93674_(Math.max(1, row.flow.widths()[k] - (bl1 ? 3 : 0)));
                }

                placed.widget.m_252865_(row.drawX + l);
                placed.widget.m_253211_(row.drawY + m);
                if (!row.inView && placed.widget.m_93696_()) {
                    placed.widget.m_93692_(false);
                    if (this.m_7222_() == placed.widget) {
                        this.m_7522_(null);
                    }
                }

                placed.widget.f_93624_ = row.inView;
            }

            if (!bl) {
                j += row.height;
            }
        }
    }

    @Override
    public boolean m_7933_(int i, int j, int k) {
        if (i != 266 && i != 267) {
            return super.m_7933_(i, j, k);
        } else {
            scroll = scroll + (i == 266 ? -1 : 1) * Math.max(24, this.bottom - this.top - 24);
            this.layout();
            return true;
        }
    }

    @Override
    public boolean m_6050_(double d, double e, double f) {
        if (super.m_6050_(d, e, f)) {
            return true;
        } else {
            scroll -= (int)(f * 24.0);
            this.layout();
            return true;
        }
    }

    @Override
    public void m_88315_(GuiGraphics guiGraphics, int i, int j, float f) {
        FieldInk.dim(guiGraphics);
        FieldInk.column(guiGraphics,6,6,this.f_96543_-12,this.f_96544_-12,true);
        FieldInk.icon(guiGraphics,FieldAtlas.MARK,13,11,15,FieldInk.GOLD);
        FieldInk.head(guiGraphics,"SHOOTER MODE   /   ТЕРМИНАЛ",31,15,this.f_96543_-69,FieldInk.PAPER);
        TerminalUi.label(guiGraphics, this.f_96547_, "K", this.f_96543_ - 25, 15, 12, -4274505);
        TerminalUi.panel(guiGraphics, 8, this.top - 5, this.f_96543_ - 24 + 8, Math.max(1, this.bottom - this.top + 7), -15196389, -11050922);
        String string = null;

        for (AdminScreen.Row row : this.rows) {
            if (row.inView) {
                if (row.area != 1 && row.area != 3) {
                    int k = row.heading ? -13352392 : -14472668;
                    if (row.heading || !row.widgets.isEmpty()) {
                        TerminalUi.panel(guiGraphics, row.drawX - 2, row.drawY, row.drawW + 3, row.height - 2, k, -11050922);
                    }

                    if (row.heading) {
                        guiGraphics.m_280509_(row.drawX - 2, row.drawY + 2, row.drawX, row.drawY + row.height - 4, -614066);
                    }
                }

                if (!row.label.isEmpty()) {
                    int p = Math.max(1, (row.flow == null ? row.drawW : row.flow.labelWidth()) - 10);
                    int l = row.drawX + 4;
                    int m = row.drawY + (row.flow == null ? 2 : row.flow.labelY());
                    TerminalUi.label(guiGraphics, this.f_96547_, row.label, l, m, p, row.color);
                    if (i >= l && i < l + p && j >= m && j < m + 10 && this.f_96547_.m_92895_(row.label) > p) {
                        string = row.label;
                    }
                }
            }
        }

        if (tab == 6 && this.wideMap()) {
            guiGraphics.m_280509_(this.mapRightX() - 6, this.top, this.mapRightX() - 5, this.bottom, 872415231);
        }

        int n = this.contentHeight();
        int o = this.bottom - this.top;
        if (n > o && o > 0) {
            int q = Math.min(o, Math.max(12, o * o / n));
            int r = this.top + (int)((long)(o - q) * scroll / Math.max(1, n - o));
            guiGraphics.m_280509_(this.f_96543_ - 12 - 4, this.top, this.f_96543_ - 12 - 2, this.bottom, -13616590);
            guiGraphics.m_280509_(this.f_96543_ - 12 - 4, r, this.f_96543_ - 12 - 2, r + q, -614066);
        }

        TerminalUi.label(guiGraphics, this.f_96547_, "Esc  Закрыть  ·  PgUp / PgDn  Прокрутка", 14, this.f_96544_ - 15, this.f_96543_ - 24 - 5, -4274505);
        super.m_88315_(guiGraphics, i, j, f);
        if (string != null) {
            guiGraphics.m_280557_(this.f_96547_, Component.m_237113_(string), i, j);
        }
    }

    private final class ColorSwatch extends Button {
        private final int color;
        private final boolean selected;

        ColorSwatch(int i, boolean bl, Runnable runnable) {
            super(0, 0, 16, 18, Component.m_237119_(), button -> runnable.run(), f_252438_);
            this.color = i;
            this.selected = bl;
        }

        @Override
        protected void m_87963_(GuiGraphics guiGraphics, int j, int k, float f) {
            int i = this.selected ? -1 : (this.m_198029_() ? -3355444 : -11184811);
            guiGraphics.m_280509_(this.m_252754_(), this.m_252907_(), this.m_252754_() + this.f_93618_, this.m_252907_() + this.f_93619_, i);
            guiGraphics.m_280509_(
                this.m_252754_() + 2, this.m_252907_() + 2, this.m_252754_() + this.f_93618_ - 2, this.m_252907_() + this.f_93619_ - 2, 0xFF000000 | this.color
            );
        }
    }

    private final class CommitBox extends EditBox {
        private final Consumer<String> onCommit;
        private String committed;

        CommitBox(int i, String string, Consumer<String> consumer) {
            super(AdminScreen.this.f_96547_, 0, 0, i, 18, Component.m_237119_());
            this.onCommit = consumer;
            this.m_94199_(120);
            this.m_94182_(false);
            this.m_94202_(-987416);
            this.m_94205_(-4274505);
            this.m_94144_(string);
            this.committed = string;
            AdminScreen.this.boxes.add(this);
        }

        @Override
        public void m_87963_(GuiGraphics guiGraphics, int i, int j, float f) {
            TerminalUi.panel(guiGraphics, this.m_252754_() - 3, this.m_252907_() - 4, this.m_5711_() + 3, 18, -15196389, this.m_93696_() ? -614066 : -11050922);
            super.m_87963_(guiGraphics, i, j, f);
        }

        void commit() {
            String string = this.m_94155_();
            if (!string.equals(this.committed)) {
                this.committed = string;
                this.onCommit.accept(string);
            }
        }

        @Override
        public void m_93692_(boolean bl) {
            boolean bl1 = this.m_93696_();
            super.m_93692_(bl);
            if (bl1 && !bl) {
                this.commit();
            }
        }

        @Override
        public boolean m_7933_(int i, int j, int k) {
            if (!this.m_93696_() || i != 257 && i != 335) {
                return super.m_7933_(i, j, k);
            } else {
                this.commit();
                this.m_93692_(false);
                return true;
            }
        }
    }

    private record Placed(AbstractWidget widget, int x) {
    }

    private static final class Row {
        String label = "";
        int color = -987416;
        boolean heading;
        AdminPanelLayout.Controls flow;
        int drawX;
        int drawY;
        int drawW;
        boolean inView;
        final List<AdminScreen.Placed> widgets = new ArrayList<>();
        int height = 24;
        int area;
        int fixedY;
    }
}
