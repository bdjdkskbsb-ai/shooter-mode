package dev.shootermode.survival;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

final class VehicleSpareBattery {
    private static final String PROVISIONED = "shootermode_spare_battery_v1";
    static final String OWNER = "shootermode_battery_crate_vehicle";
    private static final int CARGO_SLOTS = 9;
    private static final int STEP_BUDGET = 2500;

    private VehicleSpareBattery() {
    }

    static boolean alreadyProvisioned(Entity entity) {
        return entity.getPersistentData().m_128471_("shootermode_spare_battery_v1");
    }

    static void mark(Entity entity) {
        entity.getPersistentData().m_128379_("shootermode_spare_battery_v1", true);
    }

    static boolean cargo(Entity entity, ItemStack itemStack) {
        if (entity.m_9236_().f_46443_ || !recognized(entity)) {
            return false;
        } else if (alreadyProvisioned(entity)) {
            return true;
        } else {
            Optional optional = entity.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve();
            if (!optional.isEmpty() && insertSpare((IItemHandler)optional.get(), itemStack)) {
                mark(entity);
                return true;
            } else {
                return false;
            }
        }
    }

    static boolean recognized(Entity entity) {
        return VehicleProfiles.profile(BuiltInRegistries.f_256780_.m_7981_(entity.m_6095_())) != null;
    }

    static boolean insertSpare(IItemHandler iItemHandler, ItemStack itemStack) {
        if (!itemStack.m_41619_() && itemStack.m_41613_() == 1) {
            int i = selectCargoSlot(
                iItemHandler.getSlots(),
                j -> {
                    ItemStack itemStack4 = iItemHandler.getStackInSlot(j);
                    return !itemStack4.m_41619_() && isSpare(itemStack4, itemStack);
                },
                j -> iItemHandler.getStackInSlot(j).m_41619_()
                    && iItemHandler.isItemValid(j, itemStack)
                    && iItemHandler.insertItem(j, itemStack.m_41777_(), true).m_41619_()
            );
            if (i == -2) {
                return true;
            } else if (i == -1) {
                return false;
            } else {
                ItemStack itemStack1 = iItemHandler.insertItem(i, itemStack.m_41777_(), false);
                ItemStack itemStack2 = iItemHandler.getStackInSlot(i);
                return itemStack1.m_41619_() && ItemStack.m_150942_(itemStack, itemStack2) && itemStack2.m_41613_() == 1;
            }
        } else {
            return false;
        }
    }

    static int selectCargoSlot(int i, IntPredicate intPredicate, IntPredicate intPredicate1) {
        int j = Math.min(9, i);

        for (int k = 0; k < j; k++) {
            if (intPredicate.test(k)) {
                return -2;
            }
        }

        for (int l = 0; l < j; l++) {
            if (intPredicate1.test(l)) {
                return l;
            }
        }

        return -1;
    }

    private static boolean isSpare(ItemStack itemStack, ItemStack itemStack1) {
        ResourceLocation resourceLocation = BuiltInRegistries.f_257033_.m_7981_(itemStack.m_41720_());
        return itemStack.m_150930_(itemStack1.m_41720_())
            || "superbwarfare".equals(resourceLocation.m_135827_())
                && (resourceLocation.m_135815_().equals("small_battery_pack") || resourceLocation.m_135815_().equals("large_battery_pack"));
    }

    static BlockPos existingCrate(ServerLevel serverLevel, BlockPos blockPos, UUID uUID) {
        for (int i = blockPos.m_123341_() - 24 >> 4; i <= blockPos.m_123341_() + 24 >> 4; i++) {
            for (int j = blockPos.m_123343_() - 24 >> 4; j <= blockPos.m_123343_() + 24 >> 4; j++) {
                LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(i, j);
                if (levelChunk != null) {
                    for (Entry entry : levelChunk.m_62954_().entrySet()) {
                        if (!(((BlockPos)entry.getKey()).m_123331_(blockPos) > 576.0) && entry.getValue() instanceof BarrelBlockEntity) {
                            CompoundTag compoundTag = ((BlockEntity)entry.getValue()).getPersistentData();
                            if (compoundTag.m_128403_("shootermode_battery_crate_vehicle")
                                && compoundTag.m_128342_("shootermode_battery_crate_vehicle").equals(uUID)) {
                                return (BlockPos)entry.getKey();
                            }
                        }
                    }
                }
            }
        }

        return null;
    }

    static boolean reachable(ServerLevel serverLevel, BlockPos blockPos, AABB aABB, BlockPos blockPos1) {
        HashSet hashSet = new HashSet();
        ArrayDeque arrayDeque = new ArrayDeque();
        int i = (int)Math.floor(aABB.f_82288_);
        int j = (int)Math.floor(Math.nextDown(aABB.f_82291_));
        int k = (int)Math.floor(aABB.f_82290_);
        int l = (int)Math.floor(Math.nextDown(aABB.f_82293_));

        for (int m = i - 1; m <= j + 1; m++) {
            for (int n = k - 1; n <= l + 1; n++) {
                if (m == i - 1 || m == j + 1 || n == k - 1 || n == l + 1) {
                    BlockPos blockPos2 = new BlockPos(m, blockPos.m_123342_(), n);
                    if (!blockPos2.equals(blockPos1) && walkable(serverLevel, blockPos2) && hashSet.add(blockPos2)) {
                        arrayDeque.add(blockPos2);
                    }
                }
            }
        }

        while (!arrayDeque.isEmpty() && hashSet.size() < 2500) {
            BlockPos blockPos4 = (BlockPos)arrayDeque.removeFirst();
            if (blockPos4.m_123342_() == blockPos1.m_123342_() && blockPos4.m_123333_(blockPos1) == 1) {
                return true;
            }

            for (Direction direction : Plane.HORIZONTAL) {
                BlockPos blockPos3 = blockPos4.m_121945_(direction);
                if (!blockPos3.equals(blockPos1)
                    && !(blockPos3.m_123331_(blockPos) > 625.0)
                    && !new AABB(blockPos3).m_82381_(aABB)
                    && !hashSet.contains(blockPos3)
                    && walkable(serverLevel, blockPos3)) {
                    hashSet.add(blockPos3);
                    arrayDeque.addLast(blockPos3);
                }
            }
        }

        return false;
    }

    private static boolean walkable(ServerLevel serverLevel, BlockPos blockPos) {
        if (serverLevel.m_6857_().m_61937_(blockPos) && blockPos.m_123342_() > serverLevel.m_141937_() && blockPos.m_123342_() + 1 < serverLevel.m_151558_()) {
            LevelChunk levelChunk = serverLevel.m_7726_().m_7131_(blockPos.m_123341_() >> 4, blockPos.m_123343_() >> 4);
            if (levelChunk == null) {
                return false;
            } else {
                BlockState blockState = levelChunk.m_8055_(blockPos.m_7495_());
                BlockState blockState1 = levelChunk.m_8055_(blockPos);
                BlockState blockState2 = levelChunk.m_8055_(blockPos.m_7494_());
                return blockState.m_60819_().m_76178_()
                    && blockState.m_60783_(EmptyBlockGetter.INSTANCE, blockPos.m_7495_(), Direction.UP)
                    && !blockState.m_60713_(Blocks.f_50450_)
                    && !blockState.m_60713_(Blocks.f_50683_)
                    && passable(blockState1)
                    && passable(blockState2);
            }
        } else {
            return false;
        }
    }

    private static boolean passable(BlockState blockState) {
        if (!blockState.m_60819_().m_76178_()) {
            return false;
        } else if (blockState.m_60795_()) {
            return true;
        } else if (!(blockState.m_60734_() instanceof DoorBlock)) {
            return false;
        } else {
            String string = BuiltInRegistries.f_256975_.m_7981_(blockState.m_60734_()).m_135815_();
            return blockState.m_61143_(DoorBlock.f_52727_) || !string.contains("iron") && !string.contains("steel");
        }
    }
}
