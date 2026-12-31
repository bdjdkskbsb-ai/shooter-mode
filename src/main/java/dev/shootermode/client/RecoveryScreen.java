package dev.shootermode.client;

import dev.shootermode.net.Net;
import dev.shootermode.survival.pack.BoardMenu;
import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import dev.shootermode.survival.pack.SearchSheets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import dev.shootermode.survival.RecoveryMenu;
import dev.shootermode.survival.RestingRecoveryBody;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Two panels; select one actual bag row, choose full stack or one item. No vanilla slot/cursor mutation. */
final class RecoveryScreen extends AbstractContainerScreen<RecoveryMenu> {
    private static final int CELL=22, BAG_X=13, INV_X=235, TOP=55, PERSONAL_CELL=18;
    private long pending, metadataTicket;
    private int metadataPage=-1;
    private final RowMeta[] labels=new RowMeta[RecoveryMenu.PAGE_SIZE];
    private record RowMeta(String name,String item,String damage,String ref,boolean limited) {}
    private int noticeTicks;
    private int sheet, sheets, searched, lastPage=-1;
    private long dragTicket;
    private BoardPanel.Box drag;
    private boolean picked,turn;
    private static final BoardMenu GROUND=new BoardMenu(9,3,false);

    private BoardSurvey survey(){
        return new BoardSurvey(GROUND,f_97732_,ready()?searched:0,ready()?1:0,m_96636_(),f_96547_,drag,BoardMenu.BAG);
    }

    private BoardPanel groundBoard(){
        if(!ready() || dragTicket!=f_97732_.ticket())drag=null;
        Inventory view=new Inventory(f_96541_.f_91074_);
        view.f_35977_=f_96541_.f_91074_.m_150109_().f_35977_;
        for(int i=0;i<41;i++)view.m_6836_(i,i<36?f_97732_.inPersonal(i):f_96541_.f_91074_.m_150109_().m_8020_(i));
        BoardPanel board=new BoardPanel(view.f_35978_,GROUND,new BoardPanel.State(),view);
        SearchSheets layout=new SearchSheets();
        for(int i=0;i<RecoveryMenu.PAGE_SIZE;i++){
            if(f_97732_.rowState(i)==0)continue;
            ItemStack stack=f_97732_.inBag(i);
            layout.add(i,FieldGrid.width(stack,false),FieldGrid.height(stack,false),FieldGrid.turned(stack));
        }
        sheets=layout.count();
        sheet=Math.min(sheet,sheets-1);
        BoardPanel.State cargo=new BoardPanel.State();
        cargo.rows=3;
        cargo.blocked=!ready();
        for(var tile:layout.page(sheet)){
            int i=tile.source(),cell=BoardMenu.BAG+tile.anchor();
            if(f_97732_.rowState(i)<0 || labels[i]==null)cargo.locked.add(cell);
            cargo.add(new BoardPanel.Icon(BoardMenu.BAG+i,cell,f_97732_.inBag(i),tile.width(),tile.height(),tile.turned()));
        }
        board.groundCells(cargo);
        survey().veil(board);
        return board;
    }

    private boolean canDrop(BoardPanel board,BoardPanel.Box cell){
        if(!ready() || drag==null || cell==null || cell.raw()<0 || cell.raw()>=36 || !cell.stack().m_41619_())return false;
        return FieldLoadout.accepts(cell.raw(),drag.stack()) && (!BoardMenu.grid(cell.raw())
            || FieldGrid.fits(board.view,drag.stack(),cell.raw(),turn,-1));
    }

    private void take(BoardPanel.Box from,int dst,boolean single){
        int row=from.id()-BoardMenu.BAG;
        send(1,",\"row\":"+row+",\"qty\":"+(single?1:f_97732_.rowState(row))
            +(dst<0?"":",\"dst\":"+dst+",\"turn\":"+(turn?1:0)));
    }

    private boolean groundClick(double x,double y,int button){
        if(!ready())return true;
        if(drag!=null){
            if(button==0 && picked)return m_6348_(x,y,button);
            drag=null;
            return true;
        }
        int u=fit().x(x),v=fit().y(y);
        BoardPanel board=groundBoard();
        if(button==0 && (within(u,v,226,151,35,16) || within(u,v,399,151,35,16))){
            int dir=u<300?-1:1;
            int page=f_97732_.page()+dir;
            if(sheet+dir>=0 && sheet+dir<sheets){sheet+=dir;searched=0;}
            else if(page>=0 && page<f_97732_.pages())send(0,",\"target\":"+page);
            return true;
        }
        var box=board.hit(u,v);
        if(box==null || !BoardMenu.pack(box.id()) || !box.editable() || box.stack().m_41619_())return true;
        if(button==1 || button==0 && m_96638_())take(box,-1,button==1);
        else if(button==0){
            drag=box;
            dragTicket=f_97732_.ticket();
            turn=box.rotated();
            picked=false;
        }
        return true;
    }

    private void drawGround(GuiGraphics g,int x,int y){
        BoardPanel board=groundBoard();
        BoardPanel.Fit fit=fit();
        int u=fit.x(x),v=fit.y(y);
        var hover=board.hit(u,v);
        var search=survey();
        InventoryInk.dim(g);
        fit.start(g);
        try{
            board.left(g,f_96547_,u,v);
            search.header(g,board);
            board.draw(g,f_96547_,hover,drag,canDrop(board,hover),turn);
            search.progress(g,board);
            search.inspect(g,drag==null?hover:drag);
            if(sheets>1 || f_97732_.pages()>1){
                InventoryInk.action(g,226,151,35,16,"←",sheet>0 || f_97732_.page()>0,within(u,v,226,151,35,16),false,false);
                InventoryInk.action(g,399,151,35,16,"→",sheet+1<sheets || f_97732_.page()+1<f_97732_.pages(),within(u,v,399,151,35,16),false,false);
                InventoryInk.center(g,(f_97732_.page()+1)+"/"+f_97732_.pages()+" · "+(sheet+1)+"/"+sheets,330,155,124,7,InventoryInk.PAPER,true);
            }
            String status=noticeTicks>0?"Нет подходящего места":!ready()?"Синхронизация…":
                search.revealed()<GROUND.cargo()?"Можно брать из открытых рядов":
                switch(f_97732_.status()){
                    case 2 -> "Нет подходящего места";
                    case 3,4 -> "Проверьте запись и инвентарь";
                    default -> "Перетащите в снаряжение";
                };
            if(hover!=null && BoardMenu.pack(hover.id()) && labels[hover.id()-BoardMenu.BAG]!=null){
                RowMeta meta=labels[hover.id()-BoardMenu.BAG];
                status=meta.name()+" "+meta.damage()+" · "+meta.ref();
            }
            BoardPanel.label(g,f_96547_,status,226,264,208,BoardPanel.DIM);
            if(drag!=null)InventoryInk.cursor(g,f_96547_,drag.stack(),u,v,turn);
        }finally{fit.end(g);}
    }

    private final boolean body;
    RecoveryScreen(RecoveryMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);
        body=RestingRecoveryBody.MENU.equals(RestingRecoveryBody.translationKey(title));
    }
    private static String label(String key) { return Component.m_237115_(key).getString(); }
    private BoardPanel.Fit fit() { return BoardPanel.Fit.at(f_96543_,f_96544_); }

    private boolean ready() {
        long current=f_97732_.ticket();
        return current>0 && current!=pending && current==metadataTicket && metadataPage==f_97732_.page();
    }

    static void receive(String payload) {
        Minecraft mc=Minecraft.m_91087_();
        if (!(mc.f_91080_ instanceof RecoveryScreen screen) || payload==null || payload.length()>16384) return;
        try {
            JsonObject o=JsonParser.parseString(payload).getAsJsonObject();
            if (!screen.f_97732_.bagId().toString().equals(text(o,"bag",36))
                    || integer(o,"id",0,100)!=screen.f_97732_.f_38840_) return;
            long ticket=Long.parseLong(text(o,"ticket",19));
            int page=integer(o,"page",0,Integer.MAX_VALUE);
            JsonArray rows=o.getAsJsonArray("rows");
            if (ticket<=0 || page<0 || rows.size()>RecoveryMenu.PAGE_SIZE) return;
            RowMeta[] safe=new RowMeta[RecoveryMenu.PAGE_SIZE];
            for (JsonElement e:rows) {
                JsonObject row=e.getAsJsonObject(); int i=integer(row,"row",0,RecoveryMenu.PAGE_SIZE-1);
                if (i<0 || safe[i]!=null) return;
                String name=text(row,"name",96), item=text(row,"item",96);
                JsonElement limited=row.get("limited");
                if(limited==null||!limited.isJsonPrimitive()||!limited.getAsJsonPrimitive().isBoolean())return;
                safe[i]=new RowMeta(name,item,text(row,"damage",32),text(row,"ref",12),limited.getAsBoolean());
            }
            System.arraycopy(safe,0,screen.labels,0,safe.length);
            screen.metadataPage=page;screen.metadataTicket=ticket;
        } catch (RuntimeException ignored) { }
    }
    private static String text(JsonObject o,String key,int max) {
        JsonElement e=o.get(key);
        if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isString())throw new IllegalArgumentException();
        String s=e.getAsString();
        if(s.length()>max)throw new IllegalArgumentException();
        return s;
    }
    private static int integer(JsonObject o,String key,int min,int max) {
        JsonElement e=o.get(key);
        if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isNumber())return -1;
        String s=e.getAsString();if(!s.matches("[0-9]{1,10}"))return -1;
        int n=Integer.parseInt(s);return n>=min&&n<=max?n:-1;
    }

    private void send(int op,String extra) {
        if (!ready()) return;
        pending=f_97732_.ticket();
        Net.toServer("recoveryLoot","{\"bag\":\""+f_97732_.bagId()+"\",\"id\":"+f_97732_.f_38840_
            +",\"ticket\":\""+pending+"\",\"page\":"+f_97732_.page()+",\"op\":"+op+extra+"}");
    }

    private static boolean within(int x,int y,int left,int top,int w,int h) {
        return x>=left && y>=top && x<left+w && y<top+h;
    }
    private static int row(int x,int y,int left,int rows) {
        return within(x,y,left,TOP,9*CELL,rows*CELL) ? ((y-TOP)/CELL)*9+(x-left)/CELL : -1;
    }
    @Override public boolean m_6375_(double x,double y,int button) {
        if(!body)return groundClick(x,y,button);
        if (button!=0 && button!=1) return true;
        BoardPanel.Fit fit=fit();
        int localX=fit.x(x), localY=fit.y(y);
        if (button==0 && within(localX,localY,13,138,70,16) && f_97732_.page()>0)
            send(0,",\"target\":"+(f_97732_.page()-1));
        else if (button==0 && within(localX,localY,141,138,70,16) && f_97732_.page()+1<f_97732_.pages())
            send(0,",\"target\":"+(f_97732_.page()+1));
        else {
            int slot=row(localX,localY,BAG_X,3);
            if (slot>=0 && ready() && labels[slot]!=null && f_97732_.rowState(slot)>0 && !f_97732_.inBag(slot).m_41619_())
                send(1,",\"row\":"+slot+",\"qty\":"+(button==1?1:f_97732_.rowState(slot)));
            else if (slot>=0 && f_97732_.rowState(slot)<0) noticeTicks=35;
        }
        return true;
    }
    @Override public boolean m_7979_(double x,double y,int button,double dx,double dy) { return true; }
    @Override public boolean m_6348_(double x,double y,int button) {
        if(!body && drag!=null && button==0 && dragTicket==f_97732_.ticket()){
            BoardPanel board=groundBoard();
            BoardPanel.Box to=board.hit(fit().x(x),fit().y(y));
            if(to!=null && to.id()==drag.id() && !picked){picked=true;return true;}
            if(canDrop(board,to))take(drag,to.raw(),false);
            else noticeTicks=35;
        }
        drag=null;
        return true;
    }
    @Override public boolean m_7933_(int key,int scan,int mods) {
        if(!body && drag!=null){
            if(key==GLFW.GLFW_KEY_R)turn=!turn;
            if(key==GLFW.GLFW_KEY_ESCAPE)drag=null;
            return true;
        }
        if (key==GLFW.GLFW_KEY_ESCAPE || f_96541_.f_91066_.f_92092_.m_90832_(key,scan)) m_7379_();
        return true;
    }
    @Override protected void m_181908_() { super.m_181908_();
        if(!body && ready()){
            if(lastPage!=f_97732_.page()){sheet=searched=0;lastPage=f_97732_.page();}
            if(searched<3*BoardSurvey.ROW_TICKS)searched++;
        }
        if(noticeTicks>0)noticeTicks--; }
    @Override protected void m_7286_(GuiGraphics g,float partial,int x,int y) { }

    private void drawCell(GuiGraphics g,int left,int row,ItemStack item,int state,boolean hover) {
        int x=left+(row%9)*CELL, y=TOP+(row/9)*CELL;
        int fill=state<0?InventoryInk.LOCKED:hover?InventoryInk.SELECTED:InventoryInk.TILE;
        InventoryInk.cell(g,x,y,CELL-1,CELL-1,hover?InventoryInk.PAPER:InventoryInk.LINE,fill);
        if (state<0) InventoryInk.center(g,"×",x+10,y+7,12,7,InventoryInk.ALERT,true);
        else if (!item.m_41619_()) {
            g.m_280480_(item,x+2,y+2);
            g.m_280370_(f_96547_,item,x+2,y+2);
        }
    }

    private int px(int raw) {
        if(raw<3)return INV_X+raw*PERSONAL_CELL;
        if(raw<9)return INV_X+(raw-3)*PERSONAL_CELL;
        if(raw<13)return INV_X+(raw-9)*PERSONAL_CELL;
        if(raw<21)return INV_X+(raw-13)%4*PERSONAL_CELL;
        return INV_X+(raw-21)%5*PERSONAL_CELL;
    }
    private int py(int raw) {
        if(raw<3)return 43;
        if(raw<9)return 75;
        if(raw<13)return 106;
        if(raw<21)return 139+(raw-13)/4*PERSONAL_CELL;
        return 190+(raw-21)/5*PERSONAL_CELL;
    }
    private void personalCell(GuiGraphics g,int raw,int localX,int localY) {
        int x=px(raw),y=py(raw),owner=f_97732_.personalOwner(raw);
        boolean hover=within(localX,localY,x,y,PERSONAL_CELL,PERSONAL_CELL);
        boolean covered=owner>0&&owner!=raw+1,overflow=owner<0;
        int fill=covered?InventoryInk.FILLED:hover?InventoryInk.SELECTED:InventoryInk.TILE;
        InventoryInk.cell(g,x,y,PERSONAL_CELL-1,PERSONAL_CELL-1,overflow?InventoryInk.ALERT:hover?InventoryInk.PAPER:InventoryInk.LINE,fill);
        if(covered) {
            InventoryInk.rect(g,x+4,y+5,9,2,InventoryInk.QUIET);
            InventoryInk.rect(g,x+4,y+9,9,2,InventoryInk.QUIET);
        } else if(owner!=0) {
            ItemStack item=f_97732_.inPersonal(raw);
            if(!item.m_41619_()) { g.m_280480_(item,x+1,y+1);g.m_280370_(f_96547_,item,x+1,y+1); }
            if(overflow)InventoryInk.center(g,"!",x+13,y+2,5,7,InventoryInk.ALERT,true);
        }
    }

    @Override public void m_88315_(GuiGraphics g,int x,int y,float partial) {
        if(!body){drawGround(g,x,y);return;}
        BoardPanel.Fit fit=fit();
        int localX=fit.x(x),localY=fit.y(y),hover=row(localX,localY,BAG_X,3);
        InventoryInk.dim(g);fit.start(g);
        try {
            InventoryInk.column(g,4,6,216,292,true);InventoryInk.column(g,224,6,216,292,false);
            InventoryInk.head(g,body?label(RestingRecoveryBody.MENU):"РЮКЗАК НА ЗЕМЛЕ",13,17,198,InventoryInk.PAPER);
            InventoryInk.head(g,"ВАШ ИНВЕНТАРЬ",235,17,198,InventoryInk.PAPER);
            InventoryInk.text(g,"Выберите один стек",13,33,198,InventoryInk.QUIET);
            InventoryInk.text(g,"Слоты 1–3",235,34,198,InventoryInk.QUIET);
            InventoryInk.text(g,"Карманы",235,66,198,InventoryInk.QUIET);
            InventoryInk.text(g,"Подсумок",235,97,198,InventoryInk.QUIET);
            InventoryInk.text(g,"Разгрузка",235,130,198,InventoryInk.QUIET);
            InventoryInk.text(g,"Груз",235,181,198,InventoryInk.QUIET);
            for(int i=0;i<RecoveryMenu.PAGE_SIZE;i++) drawCell(g,BAG_X,i,f_97732_.inBag(i),f_97732_.rowState(i),i==hover);
            for(int i=0;i<36;i++) personalCell(g,i,localX,localY);
            InventoryInk.action(g,13,138,70,16,"←",ready()&&f_97732_.page()>0,within(localX,localY,13,138,70,16),false,false);
            InventoryInk.center(g,(f_97732_.page()+1)+" / "+f_97732_.pages(),112,143,54,7,InventoryInk.PAPER,true);
            InventoryInk.action(g,141,138,70,16,"→",ready()&&f_97732_.page()+1<f_97732_.pages(),within(localX,localY,141,138,70,16),false,false);
            InventoryInk.text(g,"ЛКМ: забрать весь стек",13,169,198,InventoryInk.PAPER);
            InventoryInk.text(g,"ПКМ: забрать 1 предмет",13,182,198,InventoryInk.PAPER);
            InventoryInk.text(g,"Только просмотр · полосы: занято",235,252,198,InventoryInk.QUIET);
            InventoryInk.text(g,"! — нет места для полного размера",235,266,198,InventoryInk.QUIET);
            if (hover>=0 && ready() && labels[hover]!=null && f_97732_.rowState(hover)>0) {
                RowMeta meta=labels[hover];
                InventoryInk.head(g,meta.name()+"  ×"+f_97732_.rowState(hover),13,201,198,InventoryInk.PAPER);
                InventoryInk.text(g,meta.item(),13,214,198,InventoryInk.QUIET);
                InventoryInk.text(g,"Запись "+((long)f_97732_.page()*RecoveryMenu.PAGE_SIZE+hover+1)+" · "+meta.ref(),13,226,198,InventoryInk.QUIET);
                if(!meta.damage().isEmpty())InventoryInk.text(g,"Износ: "+meta.damage(),13,238,198,InventoryInk.QUIET);
                if(meta.limited())InventoryInk.text(g,"Доп. данные сохранены, превью ограничено",13,249,198,InventoryInk.QUIET);
            } else if ((hover>=0&&f_97732_.rowState(hover)<0)||noticeTicks>0)
                InventoryInk.text(g,"Недоступная запись сохранена",13,201,198,InventoryInk.ALERT);
            if (!ready()) InventoryInk.text(g,"Синхронизация…",13,262,198,InventoryInk.QUIET);
            else if(f_97732_.totalRows()>4096)InventoryInk.text(g,body?label("gui.shootermode.recovery.body.large"):"Рюкзак слишком велик для безопасного переноса",13,262,198,InventoryInk.ALERT);
            else {
                String status=switch(f_97732_.status()){
                    case 1 -> "Предмет получен";
                    case 2 -> "Нет подходящего места";
                    case 3 -> "В инвентаре есть небезопасная запись";
                    case 4 -> "Запись изменилась или недоступна";
                    default -> "";
                };
                if(!status.isEmpty())InventoryInk.text(g,status,13,262,198,f_97732_.status()==1?InventoryInk.VALID:InventoryInk.ALERT);
            }
            InventoryInk.hint(g,13,278,198,"Esc","Закрыть");
            InventoryInk.text(g,body?label("gui.shootermode.recovery.body.row_hint"):"Shift+ПКМ в мире: забрать целиком",13,289,198,InventoryInk.QUIET);
        } finally { fit.end(g); }
    }
    @Override public int getGuiLeft(){return 0;}
    @Override public int getGuiTop(){return 0;}
    @Override public int getXSize(){return f_96543_;}
    @Override public int getYSize(){return f_96544_;}
}
