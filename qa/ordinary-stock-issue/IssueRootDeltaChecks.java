package dev.shootermode.survival;

import net.minecraft.nbt.CompoundTag;

/** Actual Minecraft CompoundTag checks of the production raw delta. No registry, player or world. */
public final class IssueRootDeltaChecks {
    private static int checks;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static CompoundTag fixture(){
        CompoundTag root=new CompoundTag(), counts=new CompoundTag(), desc=new CompoundTag(), grid=new CompoundTag();
        counts.m_128405_("bread",3);counts.m_128405_("unavailable",1);counts.m_128405_("apple",2);
        for(String id:counts.m_128431_()){CompoundTag info=new CompoundTag();info.m_128359_("exact",id);info.m_128405_("width",1);desc.m_128365_(id,info);}
        grid.m_128405_("bread",5);grid.m_128405_("unavailable",17);grid.m_128405_("apple",27);
        root.m_128365_("stock",counts);root.m_128365_("descriptors",desc);root.m_128365_("grid",grid);
        CompoundTag extra=new CompoundTag();extra.m_128359_("custom","persistent");root.m_128365_("stored",extra);root.m_128405_("balance",177);return root;
    }
    private static CompoundTag run(CompoundTag root,int n,int anchor){return IssueRootDelta.reduce(root,"stock","descriptors","grid","bread",n,anchor);}
    private static void refuse(CompoundTag root,int n,int from,String name){CompoundTag before=root.m_6426_();check(run(root,n,from)==null && before.equals(root),name);}
    public static void main(String[] args){
        CompoundTag original=fixture(), before=original.m_6426_();
        for(int n=1;n<=3;n++){
            CompoundTag expected=original.m_6426_();if(n<3)expected.m_128469_("stock").m_128405_("bread",3-n);
            else for(String key:new String[]{"stock","descriptors","grid"})expected.m_128469_(key).m_128473_("bread");
            CompoundTag result=run(original,n,5);check(expected.equals(result),"exact delta "+n);check(original.equals(before),"input unchanged "+n);
        }
        refuse(original,0,5,"zero");refuse(original,-1,5,"negative");refuse(original,4,5,"too large");refuse(original,1,6,"wrong anchor");
        CompoundTag bad=fixture();bad.m_128469_("stock").m_128359_("bread","3");refuse(bad,1,5,"wrong count tag");
        bad=fixture();bad.m_128469_("grid").m_128473_("bread");refuse(bad,1,5,"missing anchor");
        bad=fixture();bad.m_128469_("descriptors").m_128473_("bread");refuse(bad,1,5,"missing descriptor");
        bad=fixture();bad.m_128359_("stock","bad");refuse(bad,1,5,"wrong stock type");
        bad=fixture();bad.m_128473_("descriptors");refuse(bad,1,5,"absent compound");
        System.out.println("IssueRootDelta: "+checks+" actual CompoundTag checks passed (no world)");
    }
}
