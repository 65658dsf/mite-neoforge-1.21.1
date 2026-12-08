package io.github.ningmeng123.mite.entity;

import io.github.ningmeng123.mite.item.SpearMaterial;
import io.github.ningmeng123.mite.registry.DesertArms;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.neoforged.neoforge.event.EventHooks;

/** Riders are part of the mount's passenger tree before it enters the world. @author NingMeng123 */
public final class CamelHusk extends Camel {
    public CamelHusk(EntityType<? extends Camel> type, Level level) { super(type, level); }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, @Nullable SpawnGroupData data) {
        var group = super.finalizeSpawn(level, difficulty, reason, data);
        setAge(0);
        Husk husk = EntityType.HUSK.create(level.getLevel());
        Parched parched = DesertArms.PARCHED.get().create(level.getLevel());
        if (husk != null && parched != null) {
            husk.moveTo(position(), getYRot(), 0);
            parched.moveTo(position(), getYRot(), 0);
            EventHooks.finalizeMobSpawn(husk, level, difficulty, MobSpawnType.JOCKEY, new Zombie.ZombieGroupData(false, false));
            EventHooks.finalizeMobSpawn(parched, level, difficulty, MobSpawnType.JOCKEY, null);
            if (!husk.isSpawnCancelled() && !parched.isSpawnCancelled()) {
                husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DesertArms.spear(SpearMaterial.IRON)));
                husk.startRiding(this, true);
                parched.startRiding(this, true);
            }
        }
        return group;
    }

    @Override protected void customServerAiStep() {
        if (getControllingPassenger() instanceof Mob rider && rider.getTarget() != null) {
            if (isCamelSitting()) standUpInstantly();
        } else super.customServerAiStep();
    }

    @Override public boolean isFood(ItemStack stack) { return stack.is(Items.RABBIT_FOOT); }
    @Override public boolean canFallInLove() { return false; }
    @Override public boolean canMate(Animal other) { return false; }
    @Override public Camel getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
    @Override protected boolean canAddPassenger(Entity rider) { return getPassengers().size() < 2; }
    @Override public boolean removeWhenFarAway(double distance) { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return !isPersistenceRequired(); }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (getPassengers().stream().anyMatch(rider -> rider instanceof Mob)) return InteractionResult.PASS;
        InteractionResult result = super.mobInteract(player, hand);
        if (result.consumesAction() && !level().isClientSide) setPersistenceRequired();
        return result;
    }
}
