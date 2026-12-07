package com.cobbletowers.definition;

import com.cobbletowers.CobbleTowers;
import com.cobbletowers.TowerLog;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads authored seasons (P36a) from {@code data/<namespace>/cobbletowers/seasons/*.json} on every reload. A
 * malformed file is skipped with a message naming it; a season with no file is generated ({@link
 * SeasonDefinition#generated}).
 */
public final class SeasonRegistry
        extends SimplePreparableReloadListener<Map<ResourceLocation, SeasonDefinition>>
        implements IdentifiableResourceReloadListener {

    public static final ResourceLocation ID = CobbleTowers.id("seasons");
    private static final String FOLDER = "cobbletowers/seasons";

    private static volatile Map<ResourceLocation, SeasonDefinition> LOADED = Map.of();

    /** The authored season with this number, if any. */
    public static Optional<SeasonDefinition> get(int number) {
        return LOADED.values().stream().filter(season -> season.number() == number).findFirst();
    }

    /** The season's definition: authored if there is one, otherwise generated. */
    public static SeasonDefinition of(int number) {
        return get(number).orElseGet(() -> SeasonDefinition.generated(number));
    }

    /** Every authored season, in id order. */
    public static List<SeasonDefinition> all() {
        return List.copyOf(LOADED.values());
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected Map<ResourceLocation, SeasonDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return JsonFolderLoader.load(manager, FOLDER, "season", SeasonDefinition::fromJson);
    }

    @Override
    protected void apply(Map<ResourceLocation, SeasonDefinition> prepared, ResourceManager manager, ProfilerFiller profiler) {
        LOADED = new LinkedHashMap<>(prepared);
        TowerLog.info("Loaded {} authored season(s).", prepared.size());
    }
}
