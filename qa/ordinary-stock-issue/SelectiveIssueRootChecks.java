package dev.shootermode.survival;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;

/** Actual NBT and frozen catalog/anchor checks, no live players or world. */
public final class SelectiveIssueRootChecks {
    private static int checks;
    private static final int BREAD=1, WRAP=54, APPLE=5;
    private static final Set<String> LIVE=Set.of("bread","apple");
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static CompoundTag descriptor(String id) {
        var o=StarterShop.catalogOffers().stream().filter(x->x.id().equals(id)).findFirst().orElseThrow();
        var sz=WarehouseGrid.catalogSize(id);
        CompoundTag t=new CompoundTag();t.m_128405_("version",StarterShop.descriptorVersion(id));t.m_128359_("id",id);
        t.m_128359_("item",o.item());t.m_128359_("category",o.group());t.m_128405_("price",o.price());t.m_128405_("units",o.units());
        t.m_128405_("max",o.max());t.m_128405_("width",sz.w());t.m_128405_("height",sz.h());return t;
    }
    private static CompoundTag fixture(){
        CompoundTag root=new CompoundTag(), stock=new CompoundTag(), desc=new CompoundTag(), grid=new CompoundTag();
        stock.m_128405_("bread",3);stock.m_128405_("wrap",1);stock.m_128405_("apple",2);
        grid.m_128405_("bread",BREAD);grid.m_128405_("wrap",WRAP);grid.m_128405_("apple",APPLE);
        for(String id:Set.of("bread","wrap","apple"))desc.m_128365_(id,descriptor(id));
        root.m_128365_(WarehouseIntegrity.STOCK,stock);root.m_128365_(WarehouseIntegrity.DESCRIPTORS,desc);root.m_128365_(StartupWarehouse.GRID,grid);
        root.m_128405_(SupplyAccount.CREDIT,177);root.m_128359_("unrelated","tagged metadata");return root;
    }
    private static void refuses(CompoundTag root,String id,int n,int from,Set<String> live,String label){
        CompoundTag before=root.m_6426_();check(SelectiveWarehouseIssue.planRoot(root,id,n,from,live)==null&&root.equals(before),label);
    }
    public static void main(String[] args){
        net.minecraft.SharedConstants.m_142977_();
        net.minecraft.server.Bootstrap.m_135870_();
        runChecks();
    }
    public static void runChecks(){
        checks=0;
        CompoundTag root=fixture(), before=root.m_6426_();
        check(WarehouseIntegrity.selectiveLockedRows(root,LIVE).equals(Set.of("wrap")),"fixture partition");
        CompoundTag partial=SelectiveWarehouseIssue.planRoot(root,"bread",2,BREAD,LIVE);
        CompoundTag expected=before.m_6426_();expected.m_128469_(WarehouseIntegrity.STOCK).m_128405_("bread",1);
        check(partial!=null&&partial.equals(expected)&&root.equals(before),"exact partial delta");
        CompoundTag full=SelectiveWarehouseIssue.planRoot(root,"bread",3,BREAD,LIVE);
        expected=before.m_6426_();for(String k:Set.of(WarehouseIntegrity.STOCK,WarehouseIntegrity.DESCRIPTORS,StartupWarehouse.GRID))expected.m_128469_(k).m_128473_("bread");
        check(full!=null&&full.equals(expected)&&root.equals(before),"exact full delta");
        refuses(root,"bread",4,BREAD,LIVE,"too many");refuses(root,"bread",0,BREAD,LIVE,"zero");refuses(root,"bread",1,APPLE,LIVE,"stale anchor");
        refuses(root,"wrap",1,WRAP,LIVE,"unavailable row");refuses(root,"wrap",1,WRAP,Set.of("bread","wrap"),"nonordinary even if available");
        refuses(root,"bread",1,BREAD,Set.of("bread","wrap","apple"),"not a partial lock");
        root=fixture();root.m_128469_(StartupWarehouse.GRID).m_128473_("wrap");refuses(root,"bread",1,BREAD,LIVE,"missing unavailable anchor");
        root=fixture();root.m_128469_(WarehouseIntegrity.DESCRIPTORS).m_128473_("wrap");refuses(root,"bread",1,BREAD,LIVE,"missing descriptor");
        root=fixture();root.m_128469_(StartupWarehouse.GRID).m_128405_("wrap",BREAD);refuses(root,"bread",1,BREAD,LIVE,"overlap");
        root=fixture();root.m_128469_(WarehouseIntegrity.STOCK).m_128359_("wrap","wrong type");refuses(root,"bread",1,BREAD,LIVE,"invalid raw stock");
        System.out.println("SelectiveIssueRoot actual NBT: "+checks+" checks passed (no player/world)");
    }
}
