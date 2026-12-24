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
    private static final String[] TITLES={"Управление игрой","Сознание игрока","Правила мира","Королевская битва",
        "Настройки радара","Классы и наборы","Редактор карты","Конфигурации"};
    private static final String[] SUBTITLES={"Режимы, запуск матча и параметры мира.","Параметры состояния и восстановления игрока.",
        "Разрешения и ограничения в мире.","Параметры зоны и режима битвы.","Отображение союзников и параметры карты.",
        "Создание классов, описания и управление наборами.","Разметка спавнов, зон и команд.","Сохранение, загрузка и обмен настройками."};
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
        int navWidth=AdminPanelLayout.columnsWidth(this.frame.navW(),this.frame.columns());
        for(int j=0;j<TABS.length;j++){
            final int selected=j;
            Runnable select=()->{
                if(tab!=selected){
                    this.commitAll();
                    tab=selected;
                    scroll=0;
                    this.m_232761_();
                }
            };
            Button button=this.frame.side()
                ?AdminInk.nav(this.frame.navX()+5,this.frame.navY()+11+j*this.frame.navStep(),this.frame.navW()-10,
                    this.frame.navStep()-2,TABS[j],j==tab,j,select)
                :AdminInk.button(this.frame.navX()+j%this.frame.columns()*(navWidth+4),
                    this.frame.navY()+j/this.frame.columns()*this.frame.navStep(),navWidth,this.frame.navStep()-2,
                    TABS[j],j==tab,false,select);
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

        this.prepareRows();
        for (AdminScreen.Row row : this.rows) {
            for (AdminScreen.Placed placed : row.widgets) {
                this.m_142416_(placed.widget);
            }
        }

        this.layout();
    }

    private int ctlX() {
        return this.frame.contentX()+Math.max(this.frame.contentW()/2,this.frame.contentW()-160);
    }

    private boolean wideMap() {
        return AdminPanelLayout.wideMap(this.frame);
    }

    private int mapLeftWidth() {
        return AdminPanelLayout.mapWidth(this.frame);
    }

    private int mapRightX() {
        return this.wideMap()?this.frame.contentX()+this.mapLeftWidth()+AdminPanelLayout.GAP:this.frame.contentX();
    }

    private int mapRightWidth() {
        return Math.max(1,this.frame.contentX()+this.frame.contentW()-this.mapRightX());
    }

    private AdminScreen.Row row(String string) {
        AdminScreen.Row row = new AdminScreen.Row();
        row.label = string;
        this.rows.add(row);
        return row;
    }

    private AdminScreen.Row header(String string) {
        AdminScreen.Row row = this.row(string);
        row.color = AdminInk.PAPER;
        row.heading = true;
        return row;
    }

    private Button btn(String string, int i, Runnable runnable) {
        Button button = AdminInk.button(0,0,i,18,string,false,false,runnable);
        button.m_257544_(Tooltip.m_257550_(Component.m_237113_(string)));
        return button;
    }

    private AdminScreen.Row card(int band,String label,String eyebrow,String title,String subtitle) {
        AdminScreen.Row row=this.row(label);
        row.band=band;row.eyebrow=eyebrow;row.cardTitle=title;row.subtitle=subtitle;
        return row;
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
            List<AdminScreen.Row> notes=new ArrayList<>();
            if (jsonObject.has("survivalEnabled")) {
                boolean bl = jsonObject.get("survivalEnabled").getAsBoolean();
                boolean bl1 = !jsonObject.has("survivalHere") || jsonObject.get("survivalHere").getAsBoolean();
                boolean bl2 = bl1 && "IDLE".equals(jsonObject.get("st").getAsString());
                AdminScreen.Row row=this.card(1,"Выживание: "+(bl?"включено":"выключено"),"ВЫЖИВАНИЕ",bl?"Включено":"Выключено","");
                Button button = AdminInk.button(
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
                    notes.add(row1); this.rows.remove(row1);
                }

                if (!bl1) {
                    AdminScreen.Row note=this.row("Игровые действия выживания доступны только в обычном мире.");
                    notes.add(note);this.rows.remove(note);
                } else if (!bl && !bl2) {
                    AdminScreen.Row note=this.row("Для выживания сначала остановите PvP-матч.");
                    notes.add(note);this.rows.remove(note);
                }
            }

            String status=jsonObject.get("status").getAsString();
            AdminScreen.Row pvp=this.card(1,"Состояние PvP: "+status,"PVP",status,"");
            pvp.widgets.add(new AdminScreen.Placed(this.btn("СТОП",44,()->this.act("stop")),0));
            AdminScreen.Row release=this.card(1,"После матча все — наблюдатели:","ИГРОКИ","После матча","Наблюдатели");
            release.widgets.add(new AdminScreen.Placed(this.btn("Вернуть всех в игру",130,()->this.act("release")),0));
            this.rows.addAll(notes);

            this.header("Режимы матча");
            String[] modes={"Стенка на стенку","Захват точек","Королевская битва"};
            String[] ids={"tdm","capture","br"};
            String[] details={"Две команды","Контроль зон","Последний выживший"};
            for(int mode=0;mode<modes.length;mode++){
                final String id=ids[mode];
                AdminScreen.Row card=this.card(2,modes[mode],"MODE  0"+(mode+1),modes[mode],details[mode]);
                Button action=AdminInk.cardButton(modes[mode],"Запустить",92,mode==0,()->this.act("start","mode",id));
                action.m_257544_(Tooltip.m_257550_(Component.m_237113_(modes[mode])));
                card.widgets.add(new AdminScreen.Placed(action,0));
            }
            this.header("Параметры");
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
            row3.color = AdminInk.MUTED;
        }

        if (string.equals("radar")) {
            AdminScreen.Row row4 = this.row("Враги на карту не попадают никогда: сервер шлёт только позиции союзников.");
            row4.color = AdminInk.MUTED;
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
            row5.color = AdminInk.MUTED;
        }
    }

    private void buildMapTab() {
        JsonObject jsonObject = this.snap.getAsJsonObject("map");
        if (this.selectedPoint >= jsonObject.getAsJsonArray("points").size()) {
            this.selectedPoint = -1;
        }

        int i=this.mapRightWidth();
        this.header("Настройки карты");
        String[] strings={
            "Спавн «"+jsonObject.get("n0").getAsString()+"»","Спавн «"+jsonObject.get("n1").getAsString()+"»","Точка захвата"
        };
        this.row("Добавление: "+strings[this.mapTool]);
        for(int k=0;k<3;k++){
            final int tool=k;
            String name=k==2?"Точка захвата":"Спавн "+(k+1);
            AdminScreen.Row control=this.row("");
            Button button=AdminInk.button(0,0,Math.max(1,i-16),18,(this.mapTool==k?"▶ ":"")+name,
                this.mapTool==k,this.mapTool==k,()->{this.mapTool=tool;this.m_232761_();});
            button.m_257544_(Tooltip.m_257550_(Component.m_237113_(name)));
            control.widgets.add(new AdminScreen.Placed(button,0));
        }

        int areaHeight=Math.max(1,this.bottom-this.top);
        int r=this.wideMap()?Math.max(16,areaHeight-44):Math.max(16,Math.min(144,areaHeight-44));
        AdminScreen.Row row1=this.row("");
        row1.area=this.wideMap()?1:3;
        row1.fixedY=this.top;
        row1.height=r+44;
        row1.mapCanvas=true;
        int mapWidth=Math.max(1,this.mapLeftWidth()-12);
        AdminMapWidget adminMapWidget=new AdminMapWidget(0,0,mapWidth,r,jsonObject,this.mapView,()->this.mapTool,jsonObject2->{
            if(jsonObject2.get("a").getAsString().equals("pointAddAt")){
                jsonObject2.addProperty("name",this.pointNameDraft);
                jsonObject2.addProperty("r",this.pointRadiusDraft);
                jsonObject2.addProperty("color",hex(this.pointColorDraft));
            }
            this.act(jsonObject2);
        },w->this.selectedPoint=w);
        row1.widgets.add(new AdminScreen.Placed(adminMapWidget,6,22));
        int right=this.mapLeftWidth()-6;
        row1.widgets.add(new AdminScreen.Placed(this.btn("К себе",40,this.mapView::centerOnPlayer),right-40,2));
        row1.widgets.add(new AdminScreen.Placed(this.btn("+",16,()->this.mapView.zoomBy(-1)),right-58,2));
        row1.widgets.add(new AdminScreen.Placed(this.btn("−",16,()->this.mapView.zoomBy(1)),right-76,2));
        // At compact scale the map must come first in the stacked scroll region.
        if(!this.wideMap()){this.rows.remove(row1);this.rows.add(0,row1);}

        this.row("Названия команд:");
        AdminScreen.Row name0=this.row("Команда 1");
        name0.widgets.add(new AdminScreen.Placed(new AdminScreen.CommitBox(Math.max(24,i-19),jsonObject.get("n0").getAsString(),
            value->this.act("names","n0",value,"n1",jsonObject.get("n1").getAsString())),0));
        AdminScreen.Row name1=this.row("Команда 2");
        name1.widgets.add(new AdminScreen.Placed(new AdminScreen.CommitBox(Math.max(24,i-19),jsonObject.get("n1").getAsString(),
            value->this.act("names","n0",jsonObject.get("n0").getAsString(),"n1",value)),0));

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
        AdminScreen.CommitBox commitBox1 = new AdminScreen.CommitBox(Math.max(24,Math.min(90,i-44)), this.pointNameDraft, string1 -> this.pointNameDraft = string1);
        AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(36, String.valueOf((int)this.pointRadiusDraft), string1 -> {
            try {
                this.pointRadiusDraft = Math.max(2.0, Math.min(64.0, Double.parseDouble(string1)));
            } catch (NumberFormatException numberFormatException) {
            }
        });
        commitBox.m_94153_(string1 -> string1.matches("[0-9]*"));
        row13.widgets.add(new AdminScreen.Placed(commitBox1, 0));
        row13.widgets.add(new AdminScreen.Placed(commitBox, Math.max(24,Math.min(90,i-44)) + 4));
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
        row.color = AdminInk.MUTED;
        AdminScreen.Row row1 = this.row("config/shootermode/configs — сохранения · config/shootermode/exports — экспорт");
        row1.color = AdminInk.MUTED;
        AdminScreen.CommitBox commitBox = new AdminScreen.CommitBox(150, this.configNameDraft, string2 -> this.configNameDraft = string2);
        AdminScreen.Row row2 = this.row("Имя конфигурации (без .json):");
        row2.widgets.add(new AdminScreen.Placed(commitBox, i - 40));
        AdminScreen.Row row3 = this.row("");
        row3.configButtons=true;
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
                row5.configButtons=true;
                row5.widgets.add(new AdminScreen.Placed(this.btn("Имя в поле", 78, () -> {
                    this.configNameDraft = string;
                    commitBox.m_94144_(string);
                }), i - 62));
                row5.widgets.add(new AdminScreen.Placed(this.btn("Импорт", 66, () -> this.act("configImport", "name", string, "source", string1)), i + 22));
                row5.widgets.add(new AdminScreen.Placed(this.btn("Удалить", 60, () -> this.act("configDelete", "name", string, "source", string1)), i + 92));
            }
        } else {
            AdminScreen.Row row4 = this.row("Пока нет сохранённых или экспортированных конфигураций.");
            row4.color = AdminInk.MUTED;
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
        int total=0;
        for(AdminScreen.Row row:this.rows)if(row.area!=1)total+=row.advance;
        return total;
    }

    private void prepareRows() {
        // All ordinary Game dashboard cards share one width. The accessible text
        // is conservative for cards with a shorter displayed action caption.
        int cardMinimum=104;
        for(AdminScreen.Row card:this.rows)if(card.band>0){
            for(AdminScreen.Placed action:card.widgets){
                cardMinimum=Math.max(cardMinimum,(int)Math.ceil(
                    FieldInk.width(action.widget.m_6035_().getString(),7.5f,true))+7);
            }
        }
        for(int index=0;index<this.rows.size();){
            AdminScreen.Row row=this.rows.get(index);
            if(row.band>0){
                int end=index+1;
                while(end<this.rows.size()&&this.rows.get(end).band==row.band)end++;
                int columns=AdminPanelLayout.cardColumns(this.frame.contentW());
                int cardWidth=Math.max(1,(this.frame.contentW()-(columns-1)*AdminPanelLayout.GAP)/columns);
                for(int line=index;line<end;line+=columns){
                    int last=Math.min(end,line+columns),height=0;
                    for(int j=line;j<last;j++){
                        AdminScreen.Row card=this.rows.get(j);
                        card.drawX=this.frame.contentX()+(j-line)*(cardWidth+AdminPanelLayout.GAP);
                        card.drawW=cardWidth;
                        int inside=Math.max(1,cardWidth-16);
                        int size=AdminPanelLayout.cardActionWidth(inside,cardMinimum,Math.max(130,cardMinimum));
                        int start=card.subtitle.isEmpty()?31:42;
                        card.flow=AdminPanelLayout.cardActions(inside,start,card.widgets.size(),size);
                        card.height=card.flow.height()+5;
                        height=Math.max(height,card.height);
                    }
                    for(int j=line;j<last;j++){
                        AdminScreen.Row card=this.rows.get(j);
                        // Align bottom-most buttons across siblings without touching text.
                        AdminPanelLayout.Controls flow=card.flow;
                        int dy=height-card.height;
                        int[] ys=flow.ys().clone();
                        for(int k=0;k<ys.length;k++)ys[k]+=dy;
                        card.flow=new AdminPanelLayout.Controls(flow.labelWidth(),flow.labelY(),
                            flow.height()+dy,flow.xs(),ys,flow.widths());
                        card.height=height;
                        card.advance=j==last-1?height+AdminPanelLayout.GAP:0;
                    }
                }
                index=end;
            }else{
                row.drawX=tab==6&&this.wideMap()&&row.area!=1?this.mapRightX():this.frame.contentX();
                row.drawW=tab==6&&this.wideMap()?(row.area==1?this.mapLeftWidth():this.mapRightWidth()):this.frame.contentW();
                this.flow(row);
                row.advance=row.area==1?0:row.height+3;
                index++;
            }
        }
    }

    private void flow(AdminScreen.Row row) {
        if(row.area==1||row.area==3)return;
        int[] widths=new int[row.widgets.size()];
        for(int j=0;j<widths.length;j++)widths[j]=row.widgets.get(j).widget.m_5711_()+
            (row.widgets.get(j).widget instanceof AdminScreen.CommitBox?3:0);
        int inside=Math.max(1,row.drawW-16);
        if(row.configButtons){
            boolean label=!row.label.isEmpty();
            row.flow=AdminPanelLayout.centeredButtons(inside,label,widths.length,label?100:120,label?72:88);
            row.height=row.flow.height();
            return;
        }
        row.flow=AdminPanelLayout.controls(inside,!row.label.isEmpty(),row.heading,widths);
        row.height=row.flow.height();
    }

    private void layout() {
        int viewport=Math.max(1,this.bottom-this.top);
        scroll=Math.max(0,Math.min(Math.max(0,this.contentHeight()-viewport),scroll));
        int y=this.top-scroll;
        for(AdminScreen.Row row:this.rows){
            boolean fixed=row.area==1;
            row.drawY=fixed?row.fixedY:y;
            row.inView=row.drawY<this.bottom&&row.drawY+row.height>this.top;
            for(int k=0;k<row.widgets.size();k++){
                AdminScreen.Placed placed=row.widgets.get(k);
                boolean edit=placed.widget instanceof AdminScreen.CommitBox;
                int dx=row.flow==null?placed.x:8+row.flow.xs()[k]+(edit?3:0);
                int dy=row.flow==null?placed.y:row.flow.ys()[k]+(edit?4:0);
                if(row.flow!=null)placed.widget.m_93674_(Math.max(1,row.flow.widths()[k]-(edit?3:0)));
                placed.widget.m_252865_(row.drawX+dx);
                placed.widget.m_253211_(row.drawY+dy);
                // Entire clickable widget must fit clip. Tall rows may still render
                // partially and can reveal their controls one at a time while scrolling.
                boolean visible=row.inView && placed.widget.m_252907_()>=this.top
                    && placed.widget.m_252907_()+placed.widget.m_93694_()<=this.bottom;
                if(!visible && placed.widget.m_93696_()){
                    placed.widget.m_93692_(false);
                    if(this.m_7222_()==placed.widget)this.m_7522_(null);
                }
                placed.widget.f_93624_=visible;
                if(placed.widget instanceof AdminMapWidget map)map.layoutGeometry(visible);
            }
            if(!fixed)y+=row.advance;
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
    public void m_88315_(GuiGraphics g,int mx,int my,float delta) {
        AdminInk.background(g,this.f_96543_,this.f_96544_);
        AdminInk.mark(g,13,12,AdminInk.PAPER);
        AdminInk.head(g,"SHOOTER MODE",33,11,this.f_96543_-100,10.5f,AdminInk.PAPER);
        AdminInk.label(g,"FIELD SYSTEM  /  ADMIN",33,23,this.f_96543_-85,AdminInk.QUIET);
        AdminInk.right(g,"ТЕРМИНАЛ  /  "+TABS[tab].toUpperCase(Locale.ROOT),this.f_96543_-13,12,100,AdminInk.MUTED);
        AdminInk.right(g,"ESC",this.f_96543_-13,23,45,AdminInk.PAPER);
        AdminInk.rect(g,10,this.frame.side()?37:29,this.f_96543_-20,1,AdminInk.LINE);
        if(this.frame.side()){
            AdminInk.panel(g,this.frame.navX(),this.frame.navY(),this.frame.navW(),
                Math.max(1,this.bottom-this.frame.navY()+2),AdminInk.PANEL,AdminInk.LINE);
            AdminInk.label(g,"НАВИГАЦИЯ",this.frame.navX()+8,this.frame.navY()+4,this.frame.navW()-16,AdminInk.QUIET);
            int navEnd=this.frame.navY()+11+TABS.length*this.frame.navStep();
            if(this.bottom-navEnd>=29){
                AdminInk.rect(g,this.frame.navX()+8,this.bottom-24,this.frame.navW()-16,1,AdminInk.LINE);
                AdminInk.label(g,"СИСТЕМА",this.frame.navX()+8,this.bottom-19,this.frame.navW()-16,AdminInk.QUIET);
                AdminInk.head(g,"Оператор",this.frame.navX()+8,this.bottom-10,this.frame.navW()-16,7f,AdminInk.PAPER);
            }
        }
        AdminInk.head(g,TITLES[tab],this.frame.contentX(),this.frame.titleY(),this.frame.contentW(),11f,AdminInk.PAPER);
        AdminInk.label(g,SUBTITLES[tab],this.frame.contentX(),this.frame.titleY()+13,this.frame.contentW(),AdminInk.MUTED);

        // FieldInk writes batched custom vertices: flush the header before changing scissor.
        g.m_280262_();
        String tooltip=null;
        g.m_280588_(this.frame.contentX()-1,this.top,
            this.frame.contentX()+this.frame.contentW()+3,this.bottom);
        try{
            for(AdminScreen.Row row:this.rows){
                if(!row.inView)continue;
                int x=row.drawX,y=row.drawY,w=row.drawW,h=row.height;
                if(row.mapCanvas){
                    AdminInk.panel(g,x,y,w,h,AdminInk.PANEL,AdminInk.LINE);
                    JsonObject snapshot=this.snap.getAsJsonObject("map");
                    String dimension=snapshot.has("dim")?snapshot.get("dim").getAsString():"";
                    if(dimension.startsWith("minecraft:"))dimension=dimension.substring(10);
                    AdminInk.label(g,"КАРТА"+(dimension.isEmpty()?"":"  /  "+dimension.toUpperCase(Locale.ROOT)),
                        x+8,y+5,Math.max(1,w-87),AdminInk.QUIET);
                    AdminInk.fitted(g,"ЛКМ метка · ПКМ удалить · Колесо масштаб",x+8,y+h-18,w-16,6.1f,AdminInk.MUTED,false);
                    AdminInk.fitted(g,"Фон — сдвиг · Метку можно перетаскивать",x+8,y+h-9,w-16,6.1f,AdminInk.MUTED,false);
                }else if(row.band>0){
                    AdminInk.panel(g,x,y,w,h,AdminInk.PANEL,AdminInk.LINE);
                    AdminInk.label(g,row.eyebrow,x+8,y+5,w-16,AdminInk.QUIET);
                    AdminInk.fitted(g,row.cardTitle,x+8,y+15,w-16,9.3f,AdminInk.PAPER,true);
                    if(!row.subtitle.isEmpty())AdminInk.label(g,row.subtitle,x+8,y+28,w-16,AdminInk.MUTED);
                    if(mx>=x&&mx<x+w&&my>=y&&my<y+h&&FieldInk.width(row.cardTitle,9.3f,true)>w-16)tooltip=row.label;
                }else if(row.heading){
                    AdminInk.head(g,row.label,x+5,y+5,w-10,8.5f,AdminInk.PAPER);
                    AdminInk.rect(g,x+5,y+h-3,w-10,1,AdminInk.LINE);
                }else{
                    // One restrained neutral row panel, not nested thick frames.
                    if(!row.widgets.isEmpty())AdminInk.panel(g,x,y,w,h,AdminInk.PANEL,AdminInk.LINE);
                    if(!row.label.isEmpty()){
                        int max=Math.max(1,(row.flow==null?w:row.flow.labelWidth())-9);
                        int ly=y+(row.flow==null?4:row.flow.labelY());
                        AdminInk.label(g,row.label,x+8,ly,max,row.color);
                        if(mx>=x+8&&mx<x+8+max&&my>=ly&&my<ly+10&&FieldInk.width(row.label,6.8f,false)>max)tooltip=row.label;
                    }
                }
                if(row.heading&&mx>=x&&mx<x+w&&my>=y&&my<y+h&&FieldInk.width(row.label,8.5f,true)>w-10)tooltip=row.label;
            }
        }finally{g.m_280262_();g.m_280618_();}
        if(tab==6&&this.wideMap())AdminInk.rect(g,this.mapRightX()-3,this.top,1,Math.max(1,this.bottom-this.top),AdminInk.LINE);
        int n=this.contentHeight(),o=this.bottom-this.top;
        if(n>o&&o>0){
            int thumb=Math.min(o,Math.max(12,o*o/n)),offset=this.top+(int)((long)(o-thumb)*scroll/Math.max(1,n-o));
            int x=this.frame.contentX()+this.frame.contentW()+3;
            AdminInk.round(g,x,this.top,2,o,1,AdminInk.LINE);
            AdminInk.round(g,x,offset,2,thumb,1,AdminInk.STRONG);
        }
        AdminInk.rect(g,10,this.bottom+5,this.f_96543_-20,1,AdminInk.LINE);
        AdminInk.label(g,"Esc  Закрыть  ·  PgUp / PgDn  Прокрутка",12,this.f_96544_-10,this.f_96543_-24,AdminInk.QUIET);
        g.m_280262_();
        super.m_88315_(g,mx,my,delta);
        g.m_280262_();
        if(tooltip!=null&&my>=this.top&&my<this.bottom)g.m_280557_(this.f_96547_,Component.m_237113_(tooltip),mx,my);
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
            int border=this.selected?AdminInk.PAPER:this.m_198029_()?AdminInk.STRONG:AdminInk.LINE;
            AdminInk.panel(guiGraphics,this.m_252754_(),this.m_252907_(),this.f_93618_,this.f_93619_,AdminInk.CONTROL,border);
            AdminInk.round(guiGraphics,this.m_252754_()+2,this.m_252907_()+2,this.f_93618_-4,this.f_93619_-4,3,0xFF000000|this.color);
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
            this.m_94202_(AdminInk.PAPER);
            this.m_94205_(AdminInk.MUTED);
            this.m_94144_(string);
            this.committed = string;
            AdminScreen.this.boxes.add(this);
        }

        @Override
        public void m_87963_(GuiGraphics guiGraphics, int i, int j, float f) {
            AdminInk.panel(guiGraphics,this.m_252754_()-3,this.m_252907_()-4,this.m_5711_()+3,18,
                AdminInk.CONTROL,this.m_93696_()?AdminInk.PAPER:AdminInk.LINE);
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

    private record Placed(AbstractWidget widget,int x,int y) {
        Placed(AbstractWidget widget,int x){this(widget,x,2);}
    }

    private static final class Row {
        String label = "";
        int color = AdminInk.PAPER;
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
        int advance;
        int band;
        boolean mapCanvas;
        boolean configButtons;
        String eyebrow="",cardTitle="",subtitle="";
    }
}
