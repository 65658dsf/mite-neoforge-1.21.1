package io.github.ningmeng123.mite.integration.jade;

import io.github.ningmeng123.mite.integration.VillagerRestockTiming;
import io.github.ningmeng123.mite.mixin.VillagerRestockAccess;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameRules;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Optional Jade line for a working villager's next restock opportunity. @author NingMeng123 */
public enum VillagerRestockJadeProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("mite", "villager_restock");
    private static final String KEY = UID.toString();
    private static final String TEXT = "jade.mite.villager_restock.";

    @Override public ResourceLocation getUid() { return UID; }
    @Override public int getDefaultPriority() { return 100; }

    private static boolean supports(Entity entity) {
        if (!(entity instanceof Villager villager) || !villager.isAlive() || villager.isBaby()) return false;
        var job = villager.getVillagerData().getProfession();
        return job != VillagerProfession.NONE && job != VillagerProfession.NITWIT;
    }

    @Override public boolean shouldRequestData(EntityAccessor accessor) { return supports(accessor.getEntity()); }

    @Override public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        data.remove(KEY);
        if (!supports(accessor.getEntity()) || !(accessor.getLevel() instanceof ServerLevel level)) return;
        Villager villager = (Villager)accessor.getEntity();
        CompoundTag payload = new CompoundTag();
        payload.putUUID("villager", villager.getUUID());
        var offers = ((VillagerRestockAccess.Stock)villager).mite$existingOffers();
        if (offers == null || offers.stream().noneMatch(MerchantOffer::needsRestock)) {
            payload.putString("status", "full");
        } else if (villager.isNoAi()) {
            payload.putString("status", "inactive");
        } else if (!hasJobSite(villager, level)) {
            payload.putString("status", "no_site");
        } else {
            var restock = (VillagerRestockAccess)villager;
            double configuredRate = level.getDayTimePerTick();
            double rate = configuredRate < 0 ? 1 : configuredRate;
            if (!level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) rate = 0;
            double fraction = configuredRate < 0 ? 0 : level.getDayTimeFraction();
            long wait = VillagerRestockTiming.ticksUntilWork(restock.mite$restockCount(), restock.mite$lastRestock(),
                    restock.mite$lastRestockCheck(), level.getGameTime(), level.getDayTime(), rate, fraction);
            if (wait < 0) {
                payload.putString("status", "off_hours");
            } else {
                // The work AI must also reach the job site and choose its work behavior.
                payload.putString("status", "waiting");
                payload.putLong("earliest", level.getGameTime() + wait);
            }
        }
        data.put(KEY, payload);
    }

    private static boolean hasJobSite(Villager villager, ServerLevel level) {
        var site = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (site.isEmpty() || site.get().dimension() != level.dimension()) return false;
        var pos = site.get().pos();
        return !level.hasChunkAt(pos) || PoiTypes.forState(level.getBlockState(pos))
                .filter(villager.getVillagerData().getProfession().heldJobSite()).isPresent();
    }

    @Nullable public static Component line(EntityAccessor accessor) {
        if (!supports(accessor.getEntity())) return null;
        CompoundTag payload = accessor.getServerData().getCompound(KEY);
        if (!payload.hasUUID("villager") || !payload.getUUID("villager").equals(accessor.getEntity().getUUID())) return null;
        String status = payload.getString("status");
        return switch (status) {
            case "full", "inactive", "no_site", "off_hours" -> Component.translatable(TEXT + status);
            case "waiting" -> payload.contains("earliest", Tag.TAG_LONG)
                    ? countdownLine(payload.getLong("earliest") - accessor.getLevel().getGameTime(), accessor.tickRate()) : null;
            default -> null;
        };
    }

    private static Component countdownLine(long ticks, float tickRate) {
        if (ticks <= 0) return Component.translatable(TEXT + "waiting");
        long seconds = (long)Math.ceil(ticks / (double)tickRate);
        String duration = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        return Component.translatable(TEXT + "countdown", duration);
    }

    @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        Component line = line(accessor);
        if (line != null) tooltip.add(line, UID);
    }
}
