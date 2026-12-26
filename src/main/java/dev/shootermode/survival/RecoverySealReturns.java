package dev.shootermode.survival;

import dev.shootermode.survival.pack.FieldGrid;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;

/**
 * Vanilla placeItemBackInInventory splits the source before asking its chosen
 * physical raw slot to accept the split. A seal can make that slot illegal.
 * Override the boundary with the still-intact source, not the split.
 */
public final class RecoverySealReturns {
    private static final String ROOT="PlayerPersisted", KEY="ShooterRecoveryReturnV1";
    private static final int MAX_ROWS=128;
    // A normal vanilla close may also return up to nine crafting inputs.
    // Do not admit another cursor acquisition without headroom for the entire
    // close, even if an outside listener cancels every world spawn.
    private static final int CLOSE_RESERVE=16;
    private static final Set<UUID> BUSY=new HashSet<>();
    private RecoverySealReturns() {}

    public static boolean relevant(Inventory inv, ItemStack stack) {
        return SealedRecoveryBackpack.nativeSurvival(inv.f_35978_) && !stack.m_41619_()
            && (SealedRecoveryBackpack.is(stack) || FieldGrid.hasSeal(inv));
    }

    public static boolean canAcquire(ServerPlayer player,ItemStack stack) {
        CompoundTag root=player.getPersistentData().m_128469_(ROOT);
        Tag pending=root.m_128423_(KEY);
        CompoundTag exact=stack.m_41619_()?null:RecoveryLoot.encode(stack);
        boolean ok=exact!=null && RecoveryLoot.bounded(exact)
            && (pending==null || pending instanceof ListTag list && list.size()<=MAX_ROWS-CLOSE_RESERVE
                && list.stream().allMatch(row->row instanceof CompoundTag));
        if(!ok)player.m_5661_(Component.m_237115_("gui.shootermode.recovery.return_reserve"),true);
        return ok;
    }
    public static void placeBack(Inventory inv,ItemStack source,boolean sync) {
        ServerPlayer player=(ServerPlayer)inv.f_35978_;
        UUID id=player.m_20148_();
        if(!BUSY.add(id)) throw new IllegalStateException("re-entrant recovery return");
        try {
            attempt(player,source,sync);
            if(source.m_41619_())return;
            // A cancellation/failed spawn must not silently clear the cursor.
            // Rare fallback: store the exact bounded remainder durably, retry
            // every second or on the next join when normal insertion is possible.
            if(!escrow(player,source))
                throw new IllegalStateException("Recovery return cannot safely consume source; inventory return blocked.");
            player.m_5661_(Component.m_237115_("gui.shootermode.recovery.return_pending"),true);
        } finally {BUSY.remove(id);}
    }

    private static void attempt(ServerPlayer player,ItemStack source,boolean sync) {
        if(source.m_41619_())return;
        Inventory inv=player.m_150109_();
        ItemStack[] before=new ItemStack[41];int[] counts=new int[41];
        for(int i=0;i<41;i++){before[i]=inv.m_8020_(i);counts[i]=before[i].m_41613_();}
        if(player.m_6084_()&&!player.m_213877_()) placeWhole(inv,source);
        if(!source.m_41619_()) dropExact(player,source);
        // A sync failure is not a reason to recreate already returned material.
        try {
            inv.m_6596_();
            if(sync && player.f_8906_!=null) for(int i=0;i<41;i++)
                if(before[i]!=inv.m_8020_(i)||counts[i]!=inv.m_8020_(i).m_41613_())
                    player.f_8906_.m_9829_(new ClientboundContainerSetSlotPacket(-2,0,i,inv.m_8020_(i)));
            player.f_36095_.m_38946_();
        }catch(RuntimeException ignored){}
    }

    /** Preflight one complete original stack. Ordinary compatible merges are
     * staged in native preference order, followed by one legal empty anchor.
     * If full placement cannot complete, do not partially mutate anything:
     * the exact full source can be dropped or retained. */
    private static boolean placeWhole(Inventory inv,ItemStack source) {
        if(SealedRecoveryBackpack.is(source))return FieldGrid.insertNativeSeal(inv,-1,source);
        CompoundTag exact=RecoveryLoot.encode(source);
        if(exact==null || !RecoveryLoot.bounded(exact) || source.m_41613_()>source.m_41741_())return false;
        if(source.m_41613_()<1)return false;
        int remaining=source.m_41613_();
        LinkedHashMap<Integer,ItemStack> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
        CompoundTag unit=RecoveryLoot.encode(source.m_255036_(1));
        LinkedHashSet<Integer> preference=new LinkedHashSet<>();
        preference.add(inv.f_35977_);preference.add(40);for(int i=0;i<36;i++)preference.add(i);
        if(source.m_41753_() && unit!=null)for(int raw:preference) {
            if(remaining<=0)break;
            if(raw<0||raw>=41)continue;
            ItemStack prior=inv.m_8020_(raw);
            if(prior.m_41619_()||!unit.equals(RecoveryLoot.encode(prior.m_255036_(1))))continue;
            int add=Math.min(remaining,Math.min(inv.m_6893_(),prior.m_41741_())-prior.m_41613_());
            if(add<=0)continue;
            before.put(raw,prior);after.put(raw,prior.m_255036_(prior.m_41613_()+add));remaining-=add;
        }
        if(remaining>0) {
            ItemStack placed=source.m_255036_(remaining);
            if(remaining>Math.min(inv.m_6893_(),placed.m_41741_()))return false;
            int dst=-1;
            for(int raw=0;raw<36;raw++)if(inv.m_8020_(raw).m_41619_()
                    && FieldGrid.preservesSeals(inv,raw,placed)){dst=raw;break;}
            if(dst<0)return false;
            before.put(dst,inv.m_8020_(dst));after.put(dst,placed);
        }
        LinkedHashMap<Integer,CompoundTag> checks=new LinkedHashMap<>();
        for(var entry:after.entrySet()) {
            CompoundTag row=RecoveryLoot.encode(entry.getValue());
            if(row==null)return false;
            checks.put(entry.getKey(),row);
        }
        boolean committed=false;
        try {
            if(!exact.equals(RecoveryLoot.encode(source)))return false;
            for(var row:before.entrySet())if(inv.m_8020_(row.getKey())!=row.getValue())return false;
            for(var row:after.entrySet())inv.m_6836_(row.getKey(),row.getValue());
            for(var row:checks.entrySet())if(!row.getValue().equals(RecoveryLoot.encode(inv.m_8020_(row.getKey()))))return false;
            source.m_41764_(0);committed=true;return true;
        }finally {
            if(!committed)for(var row:before.entrySet())
                if(inv.m_8020_(row.getKey())==after.get(row.getKey()))inv.m_6836_(row.getKey(),row.getValue());
        }
    }

    private static boolean dropExact(ServerPlayer player,ItemStack source) {
        CompoundTag exact=RecoveryLoot.encode(source);
        if(exact==null) return false;
        var level=player.m_284548_();
        ItemEntity drop=new ItemEntity(level,player.m_20185_(),player.m_20186_()+.2,player.m_20189_(),source.m_41777_());
        float yaw=player.m_146908_();double angle=Math.toRadians(Float.isFinite(yaw)?yaw:0f);
        drop.m_20334_(-Math.sin(angle)*.30,.18,Math.cos(angle)*.30);
        drop.m_32010_(40);
        if(SealedRecoveryBackpack.is(source))SealedRecoveryBackpack.protect(drop);
        boolean committed=false;
        try {
            try { level.m_7967_(drop); } catch(RuntimeException failure) { }
            if(!drop.m_213877_()&&level.m_8791_(drop.m_20148_())==drop
                    && exact.equals(RecoveryLoot.encode(drop.m_32055_()))
                    && exact.equals(RecoveryLoot.encode(source))) {
                source.m_41764_(0);
                committed=true;
            }
            return committed;
        } finally {
            if(!committed&&!drop.m_213877_())drop.m_146870_();
        }
    }

    private static boolean escrow(ServerPlayer player,ItemStack source) {
        CompoundTag exact=RecoveryLoot.encode(source);
        if(exact==null || !RecoveryLoot.bounded(exact))return false;
        CompoundTag data=player.getPersistentData(), root=data.m_128469_(ROOT);
        Tag old=root.m_128423_(KEY);
        if(old!=null&&!(old instanceof ListTag))return false;
        ListTag list=old instanceof ListTag rows?rows:new ListTag();
        // If this return is not the current cursor, keep one reserved row for
        // that still-live cursor. Ordinary close preflight leaves 16 rows.
        int cap=player.f_36096_!=null && !player.f_36096_.m_142621_().m_41619_()
            && player.f_36096_.m_142621_()!=source ? MAX_ROWS-1:MAX_ROWS;
        if(list.size()>=cap)return false;
        // Copy just the bounded new row; keep prior locked entries untouched.
        ListTag replacement=new ListTag();for(Tag row:list)replacement.add(row);
        replacement.add(exact);
        root.m_128365_(KEY,replacement);data.m_128365_(ROOT,root);
        if(data.m_128469_(ROOT).m_128423_(KEY)!=replacement)return false;
        source.m_41764_(0);
        return true;
    }

    static void tick(TickEvent.PlayerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || !SealedRecoveryBackpack.nativeSurvival(player)||!player.m_6084_()
                || Reentry.guarded(player) || dev.shootermode.game.GameManager.active()
                || player.f_19797_%20!=0)return;
        CompoundTag data=player.getPersistentData(),root=data.m_128469_(ROOT);
        if(!(root.m_128423_(KEY) instanceof ListTag list) || list.isEmpty() || list.size()>MAX_ROWS)return;
        UUID id=player.m_20148_();
        if(!BUSY.add(id))return;
        try {
            // At most one exact row per second. Invalid/unavailable rows stay
            // locked in their original representation; no lossy reconstruction.
            for(int index=0;index<list.size();index++) {
                Tag raw=list.get(index);ItemStack source=RecoveryLoot.decodeRow(raw);
                if(source.m_41619_())continue;
                if(SealedRecoveryBackpack.is(source)&&!SealedRecoveryBackpack.validTransport(source))continue;
                attempt(player,source,true);
                // Whole-only insertion/drop. An unsuccessful attempt cannot
                // have partially allocated the persisted row.
                if(!source.m_41619_())return;
                list.remove(index);
                if(list.isEmpty())root.m_128473_(KEY);
                data.m_128365_(ROOT,root);
                player.m_5661_(Component.m_237115_("gui.shootermode.recovery.return_restored"),true);
                return;
            }
        } finally {BUSY.remove(id);}
    }
}
