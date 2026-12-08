package io.github.ningmeng123.mite.registry;

import io.github.ningmeng123.mite.Mite;
import io.github.ningmeng123.mite.entity.CamelHusk;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native spears and the desert riding party. @author NingMeng123 */
public final class DesertArms {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Mite.MOD_ID);
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Mite.MOD_ID);
    private static final Map<SpearMaterial, DeferredItem<SpearItem>> SPEARS = new EnumMap<>(SpearMaterial.class);
    public static final DeferredHolder<EntityType<?>, EntityType<CamelHusk>> CAMEL_HUSK = TYPES.register("camel_husk", () ->
            EntityType.Builder.of(CamelHusk::new, MobCategory.MONSTER).sized(1.7F, 2.375F)
                    .eyeHeight(2.275F).clientTrackingRange(10).build("mite:camel_husk"));
    public static final DeferredHolder<EntityType<?>, EntityType<Parched>> PARCHED = TYPES.register("parched", () ->
            EntityType.Builder.of(Parched::new, MobCategory.MONSTER).sized(.6F, 1.99F)
                    .eyeHeight(1.74F).ridingOffset(-.7F).clientTrackingRange(8).build("mite:parched"));

    private DesertArms() {}

    public static void register(IEventBus bus) {
        for (var material : SpearMaterial.values())
            SPEARS.put(material, ITEMS.registerItem(material.path, properties -> new SpearItem(material, properties)));
        ITEMS.registerItem("camel_husk_spawn_egg", p -> new DeferredSpawnEggItem(CAMEL_HUSK, 0xAE936A, 0x63523B, p.stacksTo(16)));
        ITEMS.registerItem("parched_spawn_egg", p -> new DeferredSpawnEggItem(PARCHED, 0xBAA88A, 0x716045, p.stacksTo(16)));
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(DesertArms::attributes);
        bus.addListener(DesertArms::placements);
    }

    public static SpearItem spear(SpearMaterial material) { return SPEARS.get(material).get(); }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CAMEL_HUSK.get(), CamelHusk.createAttributes().build());
        event.put(PARCHED.get(), Parched.createAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        event.register(CAMEL_HUSK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Husk.checkHuskSpawnRules(EntityType.HUSK, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(PARCHED.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> Husk.checkHuskSpawnRules(EntityType.HUSK, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
