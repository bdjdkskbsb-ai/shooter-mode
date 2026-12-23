package dev.shootermode.survival.device.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shootermode.client.FieldUiState;
import dev.shootermode.net.Net;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

/** Two-stage voluntary return UI. The remote server alone decides if/when return completes. */
final class PdaReturnScreen extends Screen {
    enum Phase { CONFIRM, REQUESTED, WAITING, CANCELLING, DONE }
    private static final Set<String> REASONS=Set.of("scope","not_entered","busy","device","ground",
        "moved","damage","closed","lease","session","cooldown","invalid","commit","timeout");
    private final PdaMapScreen previous;
    private final LocalPlayer player;
    private final ClientLevel world;
    private final ClientPacketListener connection;
    private Phase phase=Phase.CONFIRM;
    private String nonce="";
    private String token="";
    private String cancelSent="";
    private int remaining;
    private int silentTicks;
    private int heartbeatTicks;
    private int x,y,w,h;
    private Button confirm,cancel;

    PdaReturnScreen(PdaMapScreen previous) {
        super(tr("title"));
        this.previous=previous;
        Minecraft mc=Minecraft.m_91087_();
        player=mc.f_91074_;
        world=mc.f_91073_;
        connection=mc.m_91403_();
    }

    static Component tr(String key,Object... values) {
        return Component.m_237110_("gui.shootermode.pda.return."+key,values);
    }

    private boolean sameSession() {
        Minecraft mc=this.f_96541_;
        return mc!=null && connection!=null && player!=null && world!=null
            && mc.m_91403_()==connection && mc.f_91074_==player && mc.f_91073_==world;
    }

    private boolean eligible() {
        return sameSession() && FieldUiState.voluntaryReturnAvailable(this.f_96541_);
    }

    @Override public boolean m_7043_(){return false;}

    @Override protected void m_7856_() {
        w=Math.min(320,Math.max(92,this.f_96543_-12));
        h=Math.min(144,Math.max(96,this.f_96544_-12));
        x=(this.f_96543_-w)/2;
        y=(this.f_96544_-h)/2;
        int buttonWidth=(w-28)/2;
        confirm=this.m_142416_(DeviceSkin.key(tr("confirm"),button->begin(),x+12,y+h-30,buttonWidth,18));
        cancel=this.m_142416_(DeviceSkin.key(tr("cancel"),button->requestCancel(),x+w-12-buttonWidth,y+h-30,buttonWidth,18));
        refresh();
    }

    private void refresh() {
        if(confirm==null||cancel==null) return;
        confirm.f_93624_=phase==Phase.CONFIRM;
        confirm.f_93623_=phase==Phase.CONFIRM && eligible();
        if(phase==Phase.CONFIRM) {
            cancel.m_93666_(tr("cancel"));
            cancel.f_93623_=true;
        }else{
            cancel.m_93666_(tr(phase==Phase.CANCELLING?"cancelling_button":"cancel"));
            cancel.f_93623_=phase==Phase.REQUESTED || phase==Phase.WAITING;
        }
    }

    private void send(String action,String value) {
        if(sameSession()&&!value.isEmpty()) Net.toServer("survivalReturn",action+":"+value);
    }

    private void begin() {
        if(phase!=Phase.CONFIRM || !eligible() || this.f_96541_.f_91080_!=this)return;
        nonce=UUID.randomUUID().toString();
        phase=Phase.REQUESTED;
        silentTicks=0;
        send("begin",nonce);
        refresh();
    }

    private void sendCancel() {
        String id=token.isEmpty()?nonce:token;
        if(!id.isEmpty()&&!id.equals(cancelSent)){
            cancelSent=id;
            send("cancel",id);
        }
    }

    private void requestCancel() {
        if(phase==Phase.CONFIRM){
            returnToMap(null);
        }else if(phase==Phase.REQUESTED || phase==Phase.WAITING){
            phase=Phase.CANCELLING;
            silentTicks=0;
            sendCancel();
            refresh();
        }
    }

    @Override public void m_7379_() {
        requestCancel();
    }

    @Override public void m_7861_() {
        // A changed screen (death, forced menu, disconnect, etc.) is not a consent
        // to continue. Only an acknowledged successful transition suppresses cancel.
        if(phase!=Phase.CONFIRM && phase!=Phase.DONE) sendCancel();
        super.m_7861_();
    }

    @Override public void m_86600_() {
        if(this.f_96541_==null || this.f_96541_.f_91080_!=this)return;
        if(!sameSession()){
            phase=Phase.DONE;
            this.f_96541_.m_91152_(null);
            return;
        }
        if(phase==Phase.CONFIRM){
            if(!eligible()) returnToMap(tr("reason.device"));
            else refresh();
            return;
        }
        if(phase==Phase.DONE)return;
        if(!eligible() && phase!=Phase.CANCELLING){
            requestCancel();
        }
        if(phase==Phase.WAITING && ++heartbeatTicks>=5){
            heartbeatTicks=0;
            send("beat",token);
        }
        // A lost response cannot create a success on the client. Cancel and leave;
        // the server's short token lease will also expire independently.
        if(++silentTicks>50){
            sendCancel();
            returnToMap(tr("reason.timeout"));
            return;
        }
        refresh();
    }

    void receive(JsonObject reply) {
        if(this.f_96541_==null || this.f_96541_.f_91080_!=this || !sameSession()
            || phase==Phase.CONFIRM || phase==Phase.DONE || nonce.isEmpty()
            || !nonce.equals(string(reply,"nonce")))return;
        String state=string(reply,"state"), incoming=string(reply,"token");
        if("waiting".equals(state)){
            if(!validToken(incoming) || !token.isEmpty()&&!token.equals(incoming))return;
            JsonElement value=reply.get("remaining");
            if(value==null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return;
            try{
                int seconds=value.getAsInt();
                if(seconds<0||seconds>1200)return;
                remaining=seconds;
            }catch(RuntimeException malformed){return;}
            boolean first=token.isEmpty();
            token=incoming;
            silentTicks=0;
            if(phase==Phase.CANCELLING)sendCancel();
            else{
                phase=Phase.WAITING;
                if(first){heartbeatTicks=0;send("beat",token);}
            }
            refresh();
            return;
        }
        if(!"success".equals(state)&&!"cancelled".equals(state)&&!"denied".equals(state))return;
        // An unacknowledged cancel may be returned before the initial waiting reply.
        // Match nonce, and if a token is already known, require that exact token.
        if(!token.isEmpty()&&!token.equals(incoming))return;
        if("success".equals(state)){
            if(token.isEmpty() || !token.equals(incoming))return;
            phase=Phase.DONE;
            // Server sends success before the ordinary survivalClasses reply.
            // Close THIS matching dialog only. Do not reopen an old PDA over prep.
            this.f_96541_.m_91152_(null);
        }else{
            String reason=string(reply,"reason");
            if(!REASONS.contains(reason))reason="invalid";
            returnToMap(tr("reason."+reason));
        }
    }

    private void returnToMap(Component message) {
        phase=Phase.DONE;
        if(this.f_96541_==null || this.f_96541_.f_91080_!=this)return;
        if(eligible()){
            if(message!=null)previous.returnNotice(message);
            this.f_96541_.m_91152_(previous);
        }else{
            if(message!=null && sameSession())player.m_5661_(message,true);
            this.f_96541_.m_91152_(null);
        }
    }

    private static String string(JsonObject reply,String key) {
        JsonElement element=reply.get(key);
        return element!=null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
            && element.getAsString().length()<=64 ? element.getAsString():"";
    }

    private static boolean validToken(String id) {
        try{return UUID.fromString(id).toString().equals(id);}catch(RuntimeException invalid){return false;}
    }

    @Override public void m_88315_(GuiGraphics graphics,int mx,int my,float delta) {
        this.m_280273_(graphics);
        DeviceSkin.panel(graphics,x,y,w,h,false);
        DeviceSkin.topRail(graphics,x+8,y+7,w-16,false);
        float scale=w<190?.8f:1f;
        drawText(graphics,tr("title"),x+13,y+11,w-26,scale,DeviceSkin.AMBER);
        Component body=switch(phase){
            case CONFIRM -> tr("warning");
            case REQUESTED -> tr("requesting");
            case WAITING -> tr("waiting",Math.max(0,(remaining+19)/20));
            case CANCELLING -> tr("cancelling");
            case DONE -> tr("done");
        };
        drawText(graphics,body,x+13,y+30,w-26,scale,DeviceSkin.INK);
        if(phase==Phase.WAITING && h>=118)
            drawText(graphics,tr("stay"),x+13,y+58,w-26,scale,DeviceSkin.MUTED);
        super.m_88315_(graphics,mx,my,delta);
    }

    private void drawText(GuiGraphics graphics,Component text,int px,int py,int width,float scale,int color){
        var pose=graphics.m_280168_();
        pose.m_85836_();
        try{
            pose.m_252880_(px,py,0f);
            pose.m_85841_(scale,scale,1f);
            graphics.m_280554_(this.f_96547_,(FormattedText)text,0,0,(int)(width/scale),color);
        }finally{pose.m_85849_();}
    }
}
