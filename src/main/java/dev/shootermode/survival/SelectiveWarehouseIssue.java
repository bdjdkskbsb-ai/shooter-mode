package dev.shootermode.survival;

import dev.shootermode.survival.pack.FieldGrid;
import dev.shootermode.survival.pack.FieldLoadout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** D4 candidate: one existing, available ordinary food catalog row to one vacant
 * personal grid anchor, inside preparation. No generic unlock, packing, merging,
 * device/equipment transfer, or departure. All other rows are retained verbatim. */
final class SelectiveWarehouseIssue {
    private SelectiveWarehouseIssue() {}
    private static final String LOCK=WarehouseIntegrity.LOCK;
    private static final Set<ServerPlayer> BLOCKED=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    static boolean blocked(ServerPlayer player){return BLOCKED.contains(player);}

    static CompoundTag planRoot(CompoundTag before, String id, int n, int anchor, Set<String> live) {
        Set<String> missing=WarehouseIntegrity.selectiveLockedRows(before,live);
        if(missing.isEmpty() || missing.contains(id) || !live.contains(id)
                || !WarehouseIntegrity.ordinaryMoveCatalog(id)) return null;
        Map<String,Integer> counts=WarehouseIntegrity.read(before);
        Integer count=counts.get(id);
        Map<String,WarehouseGrid.Pos> positions=WarehouseIntegrity.placements(before,counts);
        WarehouseGrid.Pos source=positions.get(id);
        if(count==null || n<1 || n>count || source==null || source.encode()!=anchor) return null;
        CompoundTag next=IssueRootDelta.reduce(before,WarehouseIntegrity.STOCK,WarehouseIntegrity.DESCRIPTORS,StartupWarehouse.GRID,id,n,anchor);
        if(next==null)return null;
        Map<String,Integer> expectedCounts=new LinkedHashMap<>(counts);
        Map<String,WarehouseGrid.Pos> expectedPositions=new LinkedHashMap<>(positions);
        if(count==n) {expectedCounts.remove(id);expectedPositions.remove(id);}
        else expectedCounts.put(id,count-n);
        if(!WarehouseIntegrity.read(next).equals(expectedCounts)
                || !WarehouseIntegrity.placements(next,expectedCounts).equals(expectedPositions)
                || !WarehouseIntegrity.selectiveLockedRows(next,live).equals(missing)) return null;
        return next;
    }

    private static boolean equal(ItemStack stack,CompoundTag expected) {
        return PersonalStock.write(stack).equals(expected);
    }

    static String issue(ServerPlayer player,CompoundTag root,PersonalStock.Snapshot snapshot,
                        CatalogBrowse.Snapshot catalog,String id,int n,int anchor,int dest) {
        if(blocked(player) || dest<9 || dest>=36 || player.m_150109_().m_6643_()!=41 || snapshot.slots().size()!=40
                || SurvivalLaunch.economyProblem(player)!=null) return LOCK;
        StarterShop.Offer offer=catalog.available().get(id);
        if(offer==null || offer.units()!=1 || !offer.item().startsWith("minecraft:") || !offer.requires().isEmpty()) return LOCK;
        CompoundTag before=root.m_6426_();
        CompoundTag next=planRoot(before,id,n,anchor,catalog.available().keySet());
        if(next==null) return LOCK;
        ItemStack incoming=StarterShop.make(offer,n);
        if(incoming.m_41619_() || incoming.m_41613_()!=n || n>incoming.m_41741_()
                || FieldGrid.width(incoming,false)!=1 || FieldGrid.height(incoming,false)!=1) return LOCK;
        CompoundTag serialized=PersonalStock.write(incoming).m_6426_();
        if(!equal(ItemStack.m_41712_(serialized.m_6426_()),serialized)) return LOCK;
        Inventory inv=player.m_150109_();
        Slot slot=PersonalStock.owned(player,dest);
        if(slot==null || !slot.m_7993_().m_41619_() || !FieldLoadout.accepts(dest,incoming)
                || !slot.m_5857_(incoming) || slot.m_5866_(incoming)<n
                || !FieldGrid.stageExact(inv,Map.of(),incoming,dest) || !FieldGrid.preservesSeals(inv,dest,incoming))
            return "Недостаточно места. Склад сохранён.";
        CompoundTag data=player.getPersistentData();
        if(!before.equals(data.m_128469_(PersonalStock.ROOT)) || !snapshot.equals(PersonalStock.snapshot(player,before))) return LOCK;
        CompoundTag originalData=data.m_6426_();
        CompoundTag expectedData=originalData.m_6426_();expectedData.m_128365_(PersonalStock.ROOT,next.m_6426_());
        List<ItemStack> originalSlots=new ArrayList<>(41);
        List<CompoundTag> expectedSlots=new ArrayList<>(snapshot.slots());
        for(int i=0;i<41;i++) {
            ItemStack saved=inv.m_8020_(i).m_41777_();
            if(!equal(saved,i==40?snapshot.hand():snapshot.slots().get(i)))return LOCK;
            originalSlots.add(saved);
        }
        ItemStack stagedIncoming=incoming.m_41777_();
        if(!equal(stagedIncoming,serialized))return LOCK;
        expectedSlots.set(dest,serialized);
        PersonalStock.Snapshot staged=new PersonalStock.Snapshot(snapshot.raw(),List.copyOf(expectedSlots),snapshot.pack(),snapshot.devices(),snapshot.hand());
        PersonalStock.Snapshot after=new PersonalStock.Snapshot(WarehouseIntegrity.snapshot(next),List.copyOf(expectedSlots),snapshot.pack(),snapshot.devices(),snapshot.hand());
        // Last guard after all detached planning (including item handlers).
        if(!originalData.equals(data) || !snapshot.equals(PersonalStock.snapshot(player,before))) return LOCK;
        IssueTransaction.Result result=IssueTransaction.run(
            ()->inv.m_6836_(dest,stagedIncoming),
            ()->{
                CatalogBrowse.Snapshot latest=CatalogBrowse.snapshot();
                return originalData.equals(data) && staged.equals(PersonalStock.snapshot(player,before))
                    && catalog.revision().equals(latest.revision()) && catalog.available().equals(latest.available())
                    && SurvivalLaunch.economyProblem(player)==null;
            },
            ()->StartupWarehouse.commitRoot(player,before,next),
            ()->{
                inv.m_6596_();player.f_36095_.m_38946_();
                return expectedData.equals(data) && after.equals(PersonalStock.snapshot(player,data.m_128469_(PersonalStock.ROOT)));
            },
            ()->{
                RuntimeException failure=null;
                for(int i=0;i<41;i++) {
                    try {if(!equal(inv.m_8020_(i),PersonalStock.write(originalSlots.get(i))))
                        inv.m_6836_(i,originalSlots.get(i).m_41777_());}
                    catch(RuntimeException failed){failure=failed;}
                }
                Set<String> keys=new java.util.LinkedHashSet<>(data.m_128431_());keys.addAll(originalData.m_128431_());
                for(String key:keys) {
                    try{if(!java.util.Objects.equals(data.m_128423_(key),originalData.m_128423_(key)))
                        IssueRootDelta.restoreKey(data,originalData,key);}
                    catch(RuntimeException failed){failure=failed;}
                }
                inv.m_6596_();player.f_36095_.m_38946_();
                if(failure!=null)throw failure;
            },
            ()->originalData.equals(data) && snapshot.equals(PersonalStock.snapshot(player,before)));
        if(result==IssueTransaction.Result.ROLLBACK_FAILED) {
            BLOCKED.add(player);
            com.mojang.logging.LogUtils.getLogger().error("D4: transaction restoration could not be verified; stop and inspect the test save");
            return "Не удалось подтвердить восстановление. Остановите проверку сохранения.";
        }
        return result==IssueTransaction.Result.COMMITTED ? "" : LOCK;
    }
}
