package io.github.ningmeng123.mite.mixin;

import io.github.ningmeng123.mite.entity.OrdinarySkeletonState;
import io.github.ningmeng123.mite.entity.MobEquipmentDrops;
import io.github.ningmeng123.mite.entity.MobEquipmentUpgrades;
import io.github.ningmeng123.mite.entity.R196MobEquipment;
import io.github.ningmeng123.mite.entity.R196Skeleton;
import io.github.ningmeng123.mite.entity.SourceMeleeGoal;
import io.github.ningmeng123.mite.entity.SourceRangedAttackGoal;
import io.github.ningmeng123.mite.entity.SkeletonWeapons;
import io.github.ningmeng123.mite.entity.SkeletonDualWeapons;
import io.github.ningmeng123.mite.enchantment.SourceEnchantmentCombat;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ordinary source spawn metadata; original skeleton and wither-skeleton source weapon AI. @author NingMeng123 */
@Mixin(AbstractSkeleton.class)
public abstract class OrdinarySkeletonMixin extends Monster implements OrdinarySkeletonState, SkeletonDualWeapons {
    @Unique private static final EntityDataAccessor<Integer> MITE_TYPE = SynchedEntityData.defineId(AbstractSkeleton.class, EntityDataSerializers.INT);
    @Shadow @Final private RangedBowAttackGoal<AbstractSkeleton> bowGoal;
    @Shadow @Final private MeleeAttackGoal meleeGoal;
    @Unique private SourceRangedAttackGoal mite$rangedGoal;
    @Unique private SourceMeleeGoal mite$meleeGoal;
    protected OrdinarySkeletonMixin(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Unique private AbstractSkeleton mite$self() { return (AbstractSkeleton)(Object)this; }
    @Unique private boolean mite$ordinary() { return getType() == EntityType.SKELETON; }
    @Override public ItemStack equipItemIfPossible(ItemStack incoming) {
        EquipmentSlot slot = SkeletonWeapons.pickupSlot(mite$self(), incoming);
        if (slot == null) return super.equipItemIfPossible(incoming);
        ItemStack previous = getItemBySlot(slot);
        Boolean qualityDecision = MobEquipmentUpgrades.replacementDecision(mite$self(), incoming, previous);
        boolean better;
        if (qualityDecision != null) better = qualityDecision;
        else if (previous.isEmpty()) better = true;
        else if (SkeletonWeapons.melee(incoming) && SkeletonWeapons.melee(previous)) {
            double baseDamage = getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            double incomingDamage = incoming.getAttributeModifiers().compute(baseDamage, EquipmentSlot.MAINHAND);
            double previousDamage = previous.getAttributeModifiers().compute(baseDamage, EquipmentSlot.MAINHAND);
            better = incomingDamage > previousDamage || incomingDamage == previousDamage && canReplaceEqualItem(incoming, previous);
        } else better = canReplaceCurrentItem(incoming, previous);
        if (SourceEnchantmentCombat.disarmed(this) || !canHoldItem(incoming) || !better) return ItemStack.EMPTY;
        if (!previous.isEmpty() && Math.max(random.nextFloat() - .1F, 0F) < getEquipmentDropChance(slot)
                && MobEquipmentDrops.canDrop(mite$self(), getEquipmentDropChance(slot), previous)) spawnAtLocation(previous);
        ItemStack equipped = incoming.copyWithCount(1);
        setItemSlot(slot, equipped); setGuaranteedDrop(slot); setPersistenceRequired();
        mite$updateDualWeapons();
        return equipped;
    }

    @Override public boolean mite$updateDualWeapons() {
        if (level().isClientSide || SourceEnchantmentCombat.disarmed(this) || !SkeletonWeapons.shouldSwap(mite$self())) return false;
        mite$swapHandWeapons();
        return true;
    }

    @Override public void mite$prepareWeaponDrops() {
        // Source equipment loot treats the primary weapon specially. Keep its bow policy independent of combat distance.
        if (SkeletonWeapons.eligible(mite$self()) && SkeletonWeapons.melee(getMainHandItem())
                && getOffhandItem().getItem() instanceof BowItem) mite$swapHandWeapons();
    }

    @Unique private void mite$swapHandWeapons() {
        ItemStack main = getMainHandItem(), spare = getOffhandItem();
        float mainDrop = getEquipmentDropChance(EquipmentSlot.MAINHAND), spareDrop = getEquipmentDropChance(EquipmentSlot.OFFHAND);
        stopUsingItem();
        setItemSlot(EquipmentSlot.MAINHAND, spare); setItemSlot(EquipmentSlot.OFFHAND, main);
        setDropChance(EquipmentSlot.MAINHAND, spareDrop); setDropChance(EquipmentSlot.OFFHAND, mainDrop);
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void mite$chooseWeapon(CallbackInfo ci) {
        if (!isNoAi() && isAlive() && (getMainHandItem().isEmpty() || (tickCount + getId()) % 10 == 0)
                && !io.github.ningmeng123.mite.entity.HostileAiRange.sleeping(this)) mite$updateDualWeapons();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(MITE_TYPE, 0);
    }
    @Override public int mite$sourceSkeletonType() { return entityData.get(MITE_TYPE); }
    @Override public void mite$setSourceSkeletonType(int type) {
        entityData.set(MITE_TYPE, Math.clamp(type,0,2)); refreshDimensions();
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (accessor.equals(MITE_TYPE) && mite$ordinary()) refreshDimensions();
    }
    @Inject(method = "finalizeSpawn", at = @At("HEAD"), cancellable = true)
    private void mite$ordinaryEquipment(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
            @Nullable SpawnGroupData group, CallbackInfoReturnable<SpawnGroupData> cir) {
        if (!mite$ordinary()) return;
        ((MobSpawnTypeAccessor)(Object)this).mite$setSpawnType(reason);
        getAttribute(Attributes.FOLLOW_RANGE).addOrReplacePermanentModifier(new AttributeModifier(
                ResourceLocation.fromNamespaceAndPath("mite", "random_follow_bonus"), random.nextGaussian() * .05,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        int type = level.getLevel().dimension().equals(Level.NETHER) ? 1 : random.nextFloat() < .25F ? 2 : 0;
        mite$setSourceSkeletonType(type); R196Skeleton.initializeOrdinaryTroop(mite$self(),type); mite$self().reassessWeaponGoal();
        cir.setReturnValue(group);
    }
    @Inject(method = "reassessWeaponGoal", at = @At("HEAD"), cancellable = true)
    private void mite$sourceWeaponGoals(CallbackInfo ci) {
        if ((!mite$ordinary() && getType()!=EntityType.WITHER_SKELETON) || level().isClientSide) return;
        if (mite$rangedGoal == null) mite$rangedGoal = new SourceRangedAttackGoal(mite$self(),1D,60,15F);
        if (mite$meleeGoal == null) mite$meleeGoal = new SourceMeleeGoal(mite$self(),net.minecraft.world.entity.player.Player.class,1.2D,false);
        goalSelector.removeGoal(bowGoal); goalSelector.removeGoal(meleeGoal);
        goalSelector.removeGoal(mite$rangedGoal); goalSelector.removeGoal(mite$meleeGoal);
        goalSelector.addGoal(4,getMainHandItem().getItem() instanceof BowItem ? mite$rangedGoal : mite$meleeGoal);
        ci.cancel();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); if (mite$ordinary()) tag.putByte("SkeletonType",(byte)mite$sourceSkeletonType());
    }
    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void mite$restoreVariant(CompoundTag tag, CallbackInfo ci) {
        if (!mite$ordinary()) return;
        mite$setSourceSkeletonType(tag.getByte("SkeletonType")); mite$self().reassessWeaponGoal();
    }
    @Override public EntityDimensions getDefaultDimensions(Pose pose) {
        return mite$ordinary() && entityData != null && mite$sourceSkeletonType() == 1
                ? EntityDimensions.scalable(.72F,2.34F).withEyeHeight(2.1F) : super.getDefaultDimensions(pose);
    }
    @Override public boolean fireImmune() { return mite$ordinary() && mite$sourceSkeletonType() == 1 || super.fireImmune(); }
    @Override protected boolean isSunBurnTick() {
        return (!mite$ordinary() || mite$sourceSkeletonType() != 1 && getItemBySlot(EquipmentSlot.HEAD).isEmpty()) && super.isSunBurnTick();
    }
    @Override public boolean doHurtTarget(Entity target) {
        boolean affected = super.doHurtTarget(target);
        if (affected && mite$ordinary() && mite$sourceSkeletonType() == 1 && target instanceof LivingEntity living && living.isAlive())
            living.addEffect(new MobEffectInstance(MobEffects.WITHER,200),mite$self());
        return affected;
    }
    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recent) {
        if (!mite$ordinary()) { super.dropCustomDeathLoot(level,source,recent); return; }
        mite$prepareWeaponDrops();
        R196MobEquipment.dropEquipment(mite$self(),source,recent,getPersistentData().getBoolean("mite_massive_fall_031"),false,this::getEquipmentDropChance);
    }
    @Override protected void dropFromLootTable(DamageSource source, boolean recent) {
        if (!mite$ordinary() || mite$sourceSkeletonType() == 0) { super.dropFromLootTable(source,recent); return; }
        if (getPersistentData().getBoolean("mite_massive_fall_031") && random.nextFloat() >= .1F) return;
        int looting = source.getEntity() instanceof LivingEntity killer ? io.github.ningmeng123.mite.enchantment.R196Enchantments.level(killer.getMainHandItem(), killer.level(), "minecraft:looting") : 0;
        if (mite$sourceSkeletonType() == 1) {
            int coal = random.nextInt(3+looting)-1;
            if (coal>0 && !recent) coal-=random.nextInt(coal+1);
            for (int i=0;i<coal;++i) spawnAtLocation(net.minecraft.world.item.Items.COAL);
            if (recent && !getPersistentData().getBoolean("mite_massive_fall_031") && random.nextInt(200)<5+looting*2)
                spawnAtLocation(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL);
        }
        int bones = random.nextInt(3);
        if (bones>0 && !recent) bones-=random.nextInt(bones+1);
        for (int i=0;i<bones;++i) spawnAtLocation(net.minecraft.world.item.Items.BONE);
    }
}
