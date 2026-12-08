package io.github.ningmeng123.mite.registry;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.entity.CamelHusk;
import io.github.ningmeng123.mite.entity.HorseJockeys;
import io.github.ningmeng123.mite.worldgen.HorseJockeyBiomeModifier;
import com.mojang.serialization.MapCodec;
import io.github.ningmeng123.mite.entity.Parched;
import io.github.ningmeng123.mite.item.SpearItem;
import io.github.ningmeng123.mite.item.SpearMaterial;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.ZombieHorse;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.common.world.BiomeModifier;

/** Native spears and the desert riding party. @author NingMeng123 */
public final class DesertArms {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mite.MOD_ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Mite.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> MODIFIERS = DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, Mite.MOD_ID);
    static {
        MODIFIERS.register("horse_jockeys", () -> HorseJockeyBiomeModifier.CODEC);
    }
    private static final Map<SpearMaterial, DeferredItem<SpearItem>> SPEARS = new EnumMap<>(SpearMaterial.class);
    public static final DeferredHolder<EntityType<?>, EntityType<CamelHusk>> CAMEL_HUSK = TYPES.register("camel_husk", () ->
            EntityType.Builder.of(CamelHusk::new, MobCategory.MONSTER).sized(1.7F, 2.375F)
                    .eyeHeight(2.275F).clientTrackingRange(10).build("mite:camel_husk"));
    public static final DeferredHolder<EntityType<?>, EntityType<Parched>> PARCHED = TYPES.register("parched", () ->
            EntityType.Builder.of(Parched::new, MobCategory.MONSTER).sized(.6F, 1.99F)
                    .eyeHeight(1.74F).ridingOffset(-.7F).clientTrackingRange(8).build("mite:parched"));

    private DesertArms() {}

    public static final DeferredHolder<EntityType<?>, EntityType<HorseJockeys.SkeletonMount>> SKELETON_HORSE_JOCKEY =
            horse("skeleton_horse_jockey", HorseJockeys.SkeletonMount::new);
    public static final DeferredHolder<EntityType<?>, EntityType<HorseJockeys.ZombieMount>> ZOMBIE_HORSE_JOCKEY =
            horse("zombie_horse_jockey", HorseJockeys.ZombieMount::new);

    private static <T extends AbstractHorse> DeferredHolder<EntityType<?>, EntityType<T>> horse(String name, EntityType.EntityFactory<T> factory) {
        return TYPES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MONSTER).sized(1.3964844F, 1.6F)
                .eyeHeight(1.52F).passengerAttachments(1.31875F).clientTrackingRange(10).build(Mite.MOD_ID + ":" + name));
    }

    public static boolean isRidingParty(EntityType<?> type) {
        return type == CAMEL_HUSK.get() || type == SKELETON_HORSE_JOCKEY.get() || type == ZOMBIE_HORSE_JOCKEY.get();
    }

    public static void register(IEventBus bus) {
        for (var material : SpearMaterial.values())
            SPEARS.put(material, ITEMS.registerItem(material.path, properties -> new SpearItem(material, properties)));
        ITEMS.registerItem("camel_husk_spawn_egg", p -> new DeferredSpawnEggItem(CAMEL_HUSK, 0xAE936A, 0x63523B, p.stacksTo(16)));
        ITEMS.registerItem("parched_spawn_egg", p -> new DeferredSpawnEggItem(PARCHED, 0xBAA88A, 0x716045, p.stacksTo(16)));
        ITEMS.register(bus);
        TYPES.register(bus);
        MODIFIERS.register(bus);
        bus.addListener(DesertArms::attributes);
        bus.addListener(DesertArms::placements);
    }

    public static SpearItem spear(SpearMaterial material) { return SPEARS.get(material).get(); }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CAMEL_HUSK.get(), CamelHusk.createAttributes().build());
        event.put(PARCHED.get(), Parched.createAttributes().build());
        event.put(SKELETON_HORSE_JOCKEY.get(), SkeletonHorse.createAttributes().build());
        event.put(ZOMBIE_HORSE_JOCKEY.get(), ZombieHorse.createAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        event.register(SKELETON_HORSE_JOCKEY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Monster.checkMonsterSpawnRules(EntityType.SKELETON, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ZOMBIE_HORSE_JOCKEY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Monster.checkMonsterSpawnRules(EntityType.ZOMBIE, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CAMEL_HUSK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Husk.checkHuskSpawnRules(EntityType.HUSK, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(PARCHED.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Husk.checkHuskSpawnRules(EntityType.HUSK, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
