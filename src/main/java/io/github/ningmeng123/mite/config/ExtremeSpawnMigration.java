package io.github.ningmeng123.mite.config;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.concurrent.ConcurrentConfig;
import io.github.ningmeng123.mite.api.MiteExtensions;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** One independent upgrade marker per COMMON file, also retained in exports. @author NingMeng123 */
public final class ExtremeSpawnMigration {
    public static final String MARKER = "extreme_lh_spawning_migrated";
    private ExtremeSpawnMigration() {}

    public static boolean apply(ModConfigSpec spec, Config data, String section) {
        if (!MiteExtensions.policy().extremeHostileSpawning()) return false;
        boolean changed = data instanceof ConcurrentConfig concurrent
                ? concurrent.bulkUpdate(view -> { return reset(spec, view, section); }) : reset(spec, data, section);
        if (changed) spec.afterReload();
        return changed;
    }

    private static boolean reset(ModConfigSpec spec, Config data, String section) {
        String marker = section + "." + MARKER;
        if (Boolean.TRUE.equals(data.get(marker))) return false;
        UnmodifiableConfig definitions = spec.getValues().get(section);
        for (Object entry : definitions.valueMap().values()) {
            if (!(entry instanceof ModConfigSpec.ConfigValue<?> setting)) continue;
            // The standalone preset includes a ghast weight. Extreme uses the native candidate pool.
            Object value = setting == MiteConfig.NATURAL_SPAWN_WEIGHTS ? List.of() : setting.getDefault();
            data.set(setting.getPath(), value);
        }
        data.remove(section + ".reference_spawning");
        data.set(marker, true);
        return true;
    }
}
