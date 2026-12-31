package dev.shootermode.survival;

import dev.shootermode.cosmetic.AppearancePreset;
import dev.shootermode.survival.npc.SurvivorNpc;
import java.util.Optional;
import dev.shootermode.leanmixin.RecoveryBodyDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.AABB;
import java.util.Set;
import java.util.UUID;

/** Presentation and exact ordinary terrain footprint only. The existing
 * recovery interaction owns all loot, identity and lifetime. */
public final class RestingRecoveryBody {
    private static final String KEY = "ShooterRestingBodyV1";
    public static final String MENU = "gui.shootermode.recovery.body.title";
    public static final float LENGTH = 1.75F, WIDTH = .80F, HEIGHT = .48F;
    public enum Axis {
        X("entity.shootermode.recovery_body_x"), Z("entity.shootermode.recovery_body_z");
        final String key;
        Axis(String key) { this.key = key; }
    }
    private RestingRecoveryBody() {}

    public static String translationKey(Component name) {
        return name != null && name.m_214077_() instanceof TranslatableContents t ? t.m_237508_() : "";
    }

    public static Axis visualAxis(Entity entity) {
        String key = translationKey(entity.m_7770_());
        return Axis.X.key.equals(key) ? Axis.X : Axis.Z.key.equals(key) ? Axis.Z : null;
    }

    private static Axis savedAxis(Entity entity) {
        if (!RecoveryLoot.bag(entity)) return null;
        Tag raw = entity.getPersistentData().m_128423_(KEY);
        if (!(raw instanceof CompoundTag body) || body.m_128440_()!=2
                || !body.m_128425_("Version",3) || body.m_128451_("Version")!=1
                || !body.m_128425_("Axis",8)) return null;
        String axis=body.m_128461_("Axis");
        return "X".equals(axis)?Axis.X:"Z".equals(axis)?Axis.Z:null;
    }

    static boolean isBody(Entity entity) { return savedAxis(entity) != null; }

    // Client receives only the stable presentation key; never the live raw rows.
    public static Axis boundsAxis(Interaction entity) {
        try {
            return entity.m_9236_() instanceof ServerLevel ? savedAxis(entity) : visualAxis(entity);
        } catch (RuntimeException notInitialized) { return null; }
    }

    public static AABB box(Interaction entity,Axis axis) {
        return box(entity.m_20185_(),entity.m_20186_(),entity.m_20189_(),axis);
    }
    private static AABB box(double x,double y,double z,Axis axis) {
        double hx=(axis==Axis.X?LENGTH:WIDTH)*.5, hz=(axis==Axis.Z?LENGTH:WIDTH)*.5;
        return new AABB(x-hx,y,z-hz,x+hx,y+HEIGHT,z+hz);
    }

    static Axis fromYaw(float yaw) {
        if (!Float.isFinite(yaw)) return Axis.Z;
        return Math.abs(Math.sin(Math.toRadians(yaw)))>Math.abs(Math.cos(Math.toRadians(yaw)))?Axis.X:Axis.Z;
    }

    /** Never reposition loot. The larger body is optional only on verified
     * ordinary flat support. Exclude original transaction drops, not bystanders. */
    static boolean clearSupport(ServerLevel level, double x,double y,double z,Axis axis,
                                UUID deceased, Set<UUID> originalDrops) {
        try {
            return checkedSupport(level,x,y,z,axis,deceased,originalDrops);
        } catch (RuntimeException | LinkageError unverified) { return false; }
    }

    private static boolean checkedSupport(ServerLevel level, double x,double y,double z,Axis axis,
                                          UUID deceased,Set<UUID> originalDrops) {
        if (axis==null || !Double.isFinite(x+y+z) || y<=level.m_141937_()
            || y+HEIGHT>=level.m_151558_() || Math.abs(y-Math.rint(y))>.006) return false;
        AABB area=box(x,y,z,axis);
        if (!level.m_6857_().m_61935_(area)) return false;
        int ground=(int)Math.rint(y)-1, above=ground+1;
        int l=(int)Math.floor(area.f_82288_+.001), r=(int)Math.floor(area.f_82291_-.001);
        int n=(int)Math.floor(area.f_82290_+.001), s=(int)Math.floor(area.f_82293_-.001);
        for (int ix=l;ix<=r;ix++) for(int iz=n;iz<=s;iz++) {
            BlockPos floor=new BlockPos(ix,ground,iz), space=new BlockPos(ix,above,iz);
            if (!level.m_46805_(floor) || !level.m_46805_(space)
                || !level.m_8055_(floor).m_60783_(level,floor,Direction.UP)
                || !level.m_8055_(floor).m_60804_(level,floor)
                || !level.m_6425_(floor).m_76178_() || !level.m_6425_(space).m_76178_()) return false;
        }
        Entity source=level.m_8791_(deceased);
        if (source!=null && source.m_6084_()) source=null;
        AABB interior=new AABB(area.f_82288_+.001,area.f_82289_+.002,area.f_82290_+.001,
            area.f_82291_-.001,area.f_82292_,area.f_82293_-.001);
        if (!level.m_45756_(source,interior)) return false;
        return level.m_6249_(source,area,
            other->!other.m_213877_()&&!originalDrops.contains(other.m_20148_())).isEmpty();
    }

    // Separate from the strict two-field geometry record. Never infer a preset from owner or faction.
    private static final String APPEARANCE = "ShooterRestingNpcAppearanceV1";

    static boolean prepareFrom(Interaction entity, Axis axis, Entity source) {
        if (source instanceof SurvivorNpc npc && entity.getPersistentData().m_128471_(RecoveryLoot.NPC)) {
            npc.appearancePreset().ifPresent(preset ->
                entity.getPersistentData().m_128359_(APPEARANCE, preset.id()));
        }
        return prepare(entity, axis);
    }

    // Distinct from any NPC preset: players always retain the original body model.
    private static final String PLAYER_ARMOR = "player_armor_v1";

    private static Component presentation(Interaction entity, Axis axis) {
        CompoundTag data = entity.getPersistentData();
        if (data.m_128423_(RecoveryLoot.NPC) == null) {
            String head = RestingArmor.HEAD.current(entity);
            String chest = RestingArmor.CHEST.current(entity);
            String legs = RestingArmor.LEGS.current(entity);
            String feet = RestingArmor.FEET.current(entity);
            String pack = RestingPack.current(entity);
            if (!pack.isEmpty())
                return Component.m_237110_(axis.key, PLAYER_ARMOR, head, chest, legs, feet, pack);
            if (!head.isEmpty() || !chest.isEmpty() || !legs.isEmpty() || !feet.isEmpty())
                return Component.m_237110_(axis.key, PLAYER_ARMOR, head, chest, legs, feet);
        }
        if (data.m_128425_(RecoveryLoot.NPC, 1) && data.m_128471_(RecoveryLoot.NPC)
                && data.m_128425_(APPEARANCE, 8)) {
            var preset = AppearancePreset.forExplicitChoice(data.m_128461_(APPEARANCE));
            // Vanilla syncs the name on initial tracking and retracking. The axis translation has no placeholders.
            if (preset.isPresent()) {
                String helmet = RestingArmor.HEAD.current(entity);
                String chest = RestingArmor.CHEST.current(entity);
                String legs = RestingArmor.LEGS.current(entity);
                String feet = RestingArmor.FEET.current(entity);
                if (!chest.isEmpty() || !legs.isEmpty() || !feet.isEmpty())
                    return Component.m_237110_(axis.key, preset.get().id(), helmet, chest, legs, feet);
                if (!helmet.isEmpty()) return Component.m_237110_(axis.key, preset.get().id(), helmet);
                return Component.m_237110_(axis.key, preset.get().id());
            }
        }
        return Component.m_237115_(axis.key);
    }

    public static Optional<AppearancePreset> visualPreset(Interaction entity) {
        Component name = entity.m_7770_();
        if (visualAxis(entity) == null || name == null
                || !(name.m_214077_() instanceof TranslatableContents t)) return Optional.empty();
        Object[] args = t.m_237523_();
        return (args.length == 1 || args.length == 2 || args.length == 5) && args[0] instanceof String id
            ? AppearancePreset.forExplicitChoice(id) : Optional.empty();
    }

    static void refreshAppearance(Interaction entity) {
        Axis axis = savedAxis(entity);
        if (axis != null) entity.m_6593_(presentation(entity, axis));
    }

    public record ArmorView(String helmet, String chest, String legs, String feet) {
        private static final ArmorView EMPTY = new ArmorView("", "", "", "");
    }

    public static String visualPack(Interaction entity) {
        Component name = entity.m_7770_();
        if (visualAxis(entity) == null || name == null
                || !(name.m_214077_() instanceof TranslatableContents t)) return "";
        Object[] args = t.m_237523_();
        return args.length == 6 && PLAYER_ARMOR.equals(args[0]) && args[5] instanceof String id
            && RestingPack.supported(id) ? id : "";
    }

    public static ArmorView visualArmor(Interaction entity) {
        Component name = entity.m_7770_();
        if (visualAxis(entity) == null || name == null
                || !(name.m_214077_() instanceof TranslatableContents t)) return ArmorView.EMPTY;
        Object[] args = t.m_237523_();
        boolean player = (args.length == 5 || args.length == 6) && PLAYER_ARMOR.equals(args[0]);
        if (!player && visualPreset(entity).isEmpty()) return ArmorView.EMPTY;
        if (args.length == 2 && args[1] instanceof String helmet) return new ArmorView(helmet, "", "", "");
        if ((args.length == 5 || player && args.length == 6) && args[1] instanceof String helmet && args[2] instanceof String chest
                && args[3] instanceof String legs && args[4] instanceof String feet)
            return new ArmorView(helmet, chest, legs, feet);
        return ArmorView.EMPTY;
    }

    static boolean prepare(Interaction entity, Axis axis) {
        if (!(entity instanceof RecoveryBodyDimensions dims)) return false;
        try {
            CompoundTag body=new CompoundTag();
            body.m_128405_("Version",1);
            body.m_128359_("Axis",axis.name());
            entity.getPersistentData().m_128365_(KEY,body);
            entity.m_6593_(presentation(entity, axis));
            dims.shootermode$width(LENGTH); dims.shootermode$height(HEIGHT);
            entity.m_6034_(entity.m_20185_(),entity.m_20186_(),entity.m_20189_());
            return box(entity,axis).equals(entity.m_20191_());
        } catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    /** NBT is loaded before the join callback. Reassert the rectangle only
     * for positively identified body containers; ordinary bags untouched. */
    static void restore(Interaction entity) {
        Axis axis=savedAxis(entity);
        if (axis!=null && prepare(entity,axis)) return;
        if (axis==null && visualAxis(entity)==null && entity.getPersistentData().m_128423_(KEY)==null) return;
        // Never discard the source rows if presentation metadata is obsolete.
        entity.getPersistentData().m_128473_(KEY);
        entity.m_6593_(Component.m_237113_(RecoveryLoot.NAME));
        if (entity instanceof RecoveryBodyDimensions dims) {
            dims.shootermode$width(1); dims.shootermode$height(1);
        }
        entity.m_6034_(entity.m_20185_(),entity.m_20186_(),entity.m_20189_());
    }
}
