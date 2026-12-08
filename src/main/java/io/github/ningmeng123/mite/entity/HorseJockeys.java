package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.item.SpearMaterial;
import io.github.ningmeng123.mite.registry.DesertArms;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.horse.*;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.event.EventHooks;

/** Hostile riding parties with vanilla undead horse movement and passenger storage. @author NingMeng123 */
public final class HorseJockeys {
    private HorseJockeys() {}

    private static void mount(AbstractHorse horse, EntityType<? extends Mob> type, ServerLevelAccessor level, DifficultyInstance difficulty) {
        horse.setAge(0);
        horse.setTamed(true);
        Mob rider = type.create(level.getLevel());
        if (rider != null) {
            rider.moveTo(horse.position(), horse.getYRot(), 0);
            // Claim the seat before other spawn handlers can offer the rider another mount.
            if (rider.startRiding(horse, true)) {
                EventHooks.finalizeMobSpawn(rider, level, difficulty, MobSpawnType.JOCKEY,
                        rider instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : null);
                if (!rider.isSpawnCancelled() && !rider.isRemoved() && rider.getVehicle() == horse) {
                    if (rider instanceof Skeleton skeleton) {
                        if (skeleton instanceof OrdinarySkeletonState state) state.mite$setSourceSkeletonType(0);
                        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    } else {
                        rider.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DesertArms.spear(SpearMaterial.IRON)));
                    }
                    return;
                }
            }
            rider.discard();
        }
        horse.setSpawnCancelled(true);
    }

    public static final class SkeletonMount extends SkeletonHorse {
        public SkeletonMount(EntityType<? extends SkeletonHorse> type, Level level) { super(type, level); }

        @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
            var group = super.finalizeSpawn(level, difficulty, reason, data);
            mount(this, EntityType.SKELETON, level, difficulty);
            return group;
        }
        @Override protected ResourceKey<LootTable> getDefaultLootTable() { return EntityType.SKELETON_HORSE.getDefaultLootTable(); }
        @Override public float getWalkTargetValue(BlockPos pos, LevelReader level) { return -level.getPathfindingCostFromLightLevels(pos); }
        @Override public boolean removeWhenFarAway(double distance) { return !isSaddled(); }
        @Override protected boolean shouldDespawnInPeaceful() { return getFirstPassenger() instanceof Mob; }
    }

    public static final class ZombieMount extends ZombieHorse {
        public ZombieMount(EntityType<? extends ZombieHorse> type, Level level) { super(type, level); }

        @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
            var group = super.finalizeSpawn(level, difficulty, reason, data);
            mount(this, EntityType.ZOMBIE, level, difficulty);
            return group;
        }
        @Override protected ResourceKey<LootTable> getDefaultLootTable() { return EntityType.ZOMBIE_HORSE.getDefaultLootTable(); }
        @Override public float getWalkTargetValue(BlockPos pos, LevelReader level) { return -level.getPathfindingCostFromLightLevels(pos); }
        @Override public boolean removeWhenFarAway(double distance) { return !isSaddled(); }
        @Override protected boolean shouldDespawnInPeaceful() { return getFirstPassenger() instanceof Mob; }
    }
}
