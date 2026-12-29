package dev.shootermode.survival;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Raw NBT delta only. The caller must independently verify a complete structural
 * partition and eligible catalog identity before and after this detached operation. */
final class IssueRootDelta {
    private IssueRootDelta() {}

    static CompoundTag reduce(CompoundTag before,String stockKey,String descriptorKey,String gridKey,String id,int n,int anchor) {
        if(n<1 || anchor<1 || anchor>108 || !before.m_128425_(stockKey,10) || !before.m_128425_(descriptorKey,10) || !before.m_128425_(gridKey,10))return null;
        CompoundTag next=before.m_6426_();
        CompoundTag stock=next.m_128469_(stockKey),descriptors=next.m_128469_(descriptorKey),grid=next.m_128469_(gridKey);
        if(!stock.m_128425_(id,3) || stock.m_128451_(id)<n || !descriptors.m_128425_(id,10)
                || !grid.m_128425_(id,3) || grid.m_128451_(id)!=anchor)return null;
        int count=stock.m_128451_(id);
        if(count==n){stock.m_128473_(id);descriptors.m_128473_(id);grid.m_128473_(id);}
        else stock.m_128405_(id,count-n);
        CompoundTag restored=next.m_6426_();
        for(String key:List.of(stockKey,descriptorKey,gridKey))restoreKey(restored.m_128469_(key),before.m_128469_(key),id);
        return restored.equals(before)?next:null;
    }

    static void restoreKey(CompoundTag into,CompoundTag from,String key) {
        Tag saved=from.m_128423_(key);
        if(saved==null) into.m_128473_(key);else into.m_128365_(key,saved.m_6426_());
    }
}
