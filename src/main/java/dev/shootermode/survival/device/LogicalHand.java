package dev.shootermode.survival.device;

import dev.shootermode.net.Net;
import dev.shootermode.survival.SurvivalLaunch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingSwapItemsEvent;

/** A transient selection, never a storage slot. Only ShooterFieldDevices owns device NBT. */
public record LogicalHand(int raw, int kind, ItemStack active) {
    public interface View {
        LogicalHand shooterMode$selection();
        void shooterMode$select(LogicalHand value);
    }

    public static LogicalHand current(Inventory inv) {
        if (!(inv instanceof View view)) return null;
        LogicalHand hand=view.shooterMode$selection();
        if(hand!=null && hand.raw!=inv.f_35977_) {
            view.shooterMode$select(null);
            return null;
        }
        return hand;
    }

    public static void clear(Inventory inv) {
        if(inv instanceof View view)view.shooterMode$select(null);
    }

    static void preventSwap(LivingSwapItemsEvent.Hands event) {
        if(event.getEntity() instanceof ServerPlayer player && current(player.m_150109_())!=null)
            event.setCanceled(true);
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer player))return;
        Inventory inv=player.m_150109_();
        if(!(inv instanceof View view) || view.shooterMode$selection()==null)return;
        LogicalHand hand=current(inv);
        if(hand==null || !player.m_6084_() || player.f_8941_.m_9290_()!=GameType.SURVIVAL
                || SurvivalLaunch.ordinaryDropSession(player)==0L
                || player.f_36096_!=player.f_36095_
                || hand.kind!=0 && !ItemStack.m_41728_(hand.active,FieldDeviceSlots.load(player.getPersistentData(),hand.kind))) {
            clear(inv);
            sync(player);
        }
    }

    static void choose(ServerPlayer player,int kind) {
        Inventory inv=player.m_150109_();
        if(!(inv instanceof View view) || SurvivalLaunch.ordinaryDropSession(player)==0L)return;
        CompoundTag data=player.getPersistentData();
        LogicalHand old=current(inv);
        if(old!=null && old.kind==kind){clear(inv);return;}

        // Migrate only the old selected device, never an ordinary offhand stack.
        int legacy=FieldDeviceSlots.kind(inv.m_8020_(40));
        if(legacy!=0 && (occupied(data,legacy) || !FieldDeviceSlots.stow(inv,data)))return;
        ItemStack selected=ItemStack.f_41583_;
        if(kind!=0){
            selected=FieldDeviceSlots.load(data,kind);
            if(selected.m_41619_() && !occupied(data,kind)){
                for(int slot=0;slot<36;slot++){
                    ItemStack found=inv.m_8020_(slot);
                    if(FieldDeviceSlots.kind(found)!=kind)continue;
                    if(encode(found).length()>32767)return;
                    FieldDeviceSlots.put(data,kind,found);
                    inv.m_6836_(slot,ItemStack.f_41583_);
                    selected=found;
                    break;
                }
            }
            if(FieldDeviceSlots.kind(selected)!=kind || encode(selected).length()>32767)return;
        }
        view.shooterMode$select(new LogicalHand(inv.f_35977_,kind,selected));
    }

    private static boolean occupied(CompoundTag data,int kind){
        return data.m_128469_(FieldDeviceSlots.STORE).m_128441_(kind==1?"Atlas":"Radio");
    }

    private static String encode(ItemStack item){
        return item.m_41739_(new CompoundTag()).toString();
    }

    static void sync(ServerPlayer player){
        LogicalHand hand=current(player.m_150109_());
        Net.toPlayer(player,"fieldHand",hand==null?"-":hand.raw+":"+(hand.kind==0?"":encode(hand.active)));
    }

    public static void accept(Inventory inv,String message){
        clear(inv);
        if(!(inv instanceof View view) || message.length()<2 || message.charAt(1)!=':'
                || message.charAt(0)-'0'!=inv.f_35977_)return;
        try {
            ItemStack stack=message.length()==2?ItemStack.f_41583_:ItemStack.m_41712_(TagParser.m_129359_(message.substring(2)));
            int kind=FieldDeviceSlots.kind(stack);
            if(message.length()==2 || kind!=0)view.shooterMode$select(new LogicalHand(inv.f_35977_,kind,stack));
        }catch(Exception ignored){ /* Reject malformed or stale snapshots. */ }
    }
}
