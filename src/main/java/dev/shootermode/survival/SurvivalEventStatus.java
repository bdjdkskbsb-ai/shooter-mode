package dev.shootermode.survival;

import dev.shootermode.game.GameManager;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Passive, memory-only observations from the existing scheduler. The command
 * never obtains SavedData, scans a site, invokes a scheduler or exposes a location. */
@Mod.EventBusSubscriber(modid="shootermode")
public final class SurvivalEventStatus {
    private static final int LIMIT=16;
    private static final long SCOPE_FRESH=40L, CACHE_FRESH=120L, DROP_FRESH=60L;
    private static final Map<ServerLevel,State> STATES=new WeakHashMap<>();
    private SurvivalEventStatus(){}

    enum CacheRoll { UNKNOWN, INITIAL_DELAY, MISSED, ATTEMPTED }
    public enum DropPhase { PAUSED, WAITING, RETRY, PRESENT, LANDED, UNKNOWN }

    private record Cache(long tick,long next,boolean gateOpen,CacheRoll roll,long rollTick){}
    private record Drop(long tick,int remaining,DropPhase phase,boolean retry){}
    private static final class State {
        final WeakReference<SurvivalWorldData> source;
        final long session;
        long tick=-1L;
        boolean active,cacheEligible,eligibilityKnown;
        Cache cache;
        Drop drop;
        State(SurvivalWorldData data){source=new WeakReference<>(data);session=data.session;}
    }

    /** The caller already obtained this exact SavedData and evaluated active.
     * Observations must fail soft: a diagnostic exception never affects a scheduler. */
    static synchronized void scope(ServerLevel level,SurvivalWorldData data,long tick,boolean active){
        try {
            State state=STATES.get(level);
            if(state==null || state.source.get()!=data || state.session!=data.session){
                if(state==null && STATES.size()>=LIMIT)return;
                state=new State(data);STATES.put(level,state);
            }
            if(tick<0L){forget(level);return;}
            state.tick=tick;state.active=active;
            if(!active){state.cache=null;state.drop=null;state.eligibilityKnown=false;state.cacheEligible=false;}
        } catch(RuntimeException ignored){forget(level);}
    }
    private static void forget(ServerLevel level){
        try{STATES.remove(level);}catch(RuntimeException ignored){}
    }
    private static State current(ServerLevel level){
        State state=STATES.get(level);
        if(state==null || !state.active)return null;
        SurvivalWorldData data=state.source.get();
        return data!=null && data.enabled && data.session==state.session?state:null;
    }
    static synchronized void cacheEligibility(ServerLevel level,boolean eligible){
        try {
            State state=current(level);if(state==null)return;
            if(!state.eligibilityKnown || state.cacheEligible!=eligible)state.cache=null;
            state.cacheEligible=eligible;state.eligibilityKnown=true;
        }catch(RuntimeException ignored){forget(level);}
    }
    static synchronized void cacheSample(ServerLevel level,long tick,long next){
        try {
            State state=current(level);if(state==null)return;
            if(tick<0L || next<0L){state.cache=null;return;}
            Cache prev=state.cache;
            state.cache=new Cache(tick,next,true,prev==null?CacheRoll.UNKNOWN:prev.roll(),prev==null?-1L:prev.rollTick());
        }catch(RuntimeException ignored){forget(level);}
    }
    static synchronized void cacheBlocked(ServerLevel level,long tick){
        try {
            State state=current(level);if(state==null)return;
            Cache prev=state.cache;
            state.cache=tick<0L?null:new Cache(tick,-1L,false,prev==null?CacheRoll.UNKNOWN:prev.roll(),prev==null?-1L:prev.rollTick());
        }catch(RuntimeException ignored){forget(level);}
    }
    static synchronized void cacheRoll(ServerLevel level,long tick,long next,CacheRoll roll){
        try {
            State state=current(level);if(state!=null)state.cache=tick<0L || next<0L?null:new Cache(tick,next,true,roll,tick);
        }catch(RuntimeException ignored){forget(level);}
    }
    public static synchronized void dropSample(ServerLevel level,int remaining,DropPhase phase){
        try {
            State state=current(level);if(state==null)return;
            long tick=level.m_46467_();
            if(tick<0L || phase==null){state.drop=null;return;}
            boolean retry=phase==DropPhase.RETRY || ((phase==DropPhase.PAUSED || phase==DropPhase.WAITING)
                && state.drop!=null && state.drop.retry());
            state.drop=new Drop(tick,remaining,phase,retry);
        }catch(RuntimeException ignored){forget(level);}
    }
    public static synchronized void dropInactive(ServerLevel level){
        try{State state=STATES.get(level);if(state!=null)state.drop=null;}
        catch(RuntimeException ignored){forget(level);}
    }

    @SubscribeEvent public static synchronized void stop(ServerStoppingEvent event){
        try{forget(event.getServer().m_129783_());}catch(RuntimeException ignored){}
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.m_82127_("shootersurvivalstatus")
            .requires(source->source.m_6761_(2))
            .then(Commands.m_82127_("events").executes(context->report(context.getSource()))));
    }

    private static boolean fresh(long now,long then,long limit){return then>=0L && now>=then && now-then<=limit;}
    private static String cacheText(State state,long now){
        Cache c=state.cache;
        if(!state.eligibilityKnown)return "Тайники: нет наблюдения об участниках.";
        if(!state.cacheEligible)return "Тайники: пауза, нет подходящих участников. Следующая попытка неизвестна.";
        if(c==null || !fresh(now,c.tick(),CACHE_FRESH))return "Тайники: нет свежего наблюдения.";
        if(!c.gateOpen())return "Тайники: обычная проверка отложена существующим ограничением планировщика; срок неизвестен.";
        String next=c.next()==0?"начальная задержка ещё не назначена":
            c.next()<=now?"срок следующей проверки наступил; появление не гарантировано":
            "не ранее чем через "+((c.next()-now)/20L+((c.next()-now)%20L==0?0:1))+" с игрового времени";
        String last=switch(c.rollTick()<0L || now<c.rollTick()?CacheRoll.UNKNOWN:c.roll()){
            case INITIAL_DELAY -> "назначена начальная задержка";
            case MISSED -> "последняя случайная проверка не прошла";
            case ATTEMPTED -> "была попытка обычного размещения; результат неизвестен";
            case UNKNOWN -> "результат предыдущей проверки неизвестен";
        };
        return "Тайники: "+next+". "+last+".";
    }
    private static String dropText(State state,long now){
        Drop d=state.drop;
        if(d==null || !fresh(now,d.tick(),DROP_FRESH))return "Аэродроп: нет свежего наблюдения.";
        return switch(d.phase()){
            case PAUSED -> "Аэродроп: пауза, нет подходящих участников; таймер "+timer(d.remaining())+"."
                +(d.retry()?" Предыдущий обычный поиск не нашёл допустимого места.":"");
            case WAITING -> "Аэродроп: ожидание, "+timer(d.remaining())+". Появление не гарантировано."
                +(d.retry()?" Предыдущий обычный поиск не нашёл допустимого места.":"");
            case RETRY -> "Аэродроп: обычный поиск не нашёл допустимого места; отложена повторная проверка ("+timer(d.remaining())+").";
            case PRESENT -> "Аэродроп: событие начато; состояние места неизвестно.";
            case LANDED -> "Аэродроп: отмечено приземление; состояние места неизвестно.";
            case UNKNOWN -> "Аэродроп: состояние после события неизвестно.";
        };
    }
    private static String timer(int value){
        return value<0?"ещё не назначен":value+" с подходящего игрового времени";
    }
    private static synchronized String observation(ServerLevel level){
        long now=level.m_46467_();
        State state=STATES.get(level);
        SurvivalWorldData data=state==null?null:state.source.get();
        if(state==null || data==null || data.session!=state.session || !fresh(now,state.tick,SCOPE_FRESH))
            return "События: нет свежего наблюдения текущей сессии.";
        if(!data.enabled || GameManager.active() || !state.active)
            return "События: режим не активен.";
        return cacheText(state,now)+"\n"+dropText(state,now);
    }
    private static int report(CommandSourceStack source){
        if(!source.m_6761_(2))return 0;
        ServerLevel level=source.m_81372_();
        if(level!=source.m_81377_().m_129783_() || !SurvivalScope.overworld(level.m_46472_())){
            source.m_81352_(Component.m_237113_(SurvivalScope.WORLD_ONLY));return 0;
        }
        String observed;
        try{observed=observation(level);}catch(RuntimeException ignored){observed="События: наблюдение недоступно.";}
        final String text=observed;
        source.m_288197_(() -> Component.m_237113_(text),false);
        return 1;
    }
}
