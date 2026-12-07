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
 * Loads playlists (P32) from {@code data/<namespace>/cobbletowers/playlists/*.json} on every reload. A malformed file
 * is skipped with a message naming it.
 */
public final class PlaylistRegistry
        extends SimplePreparableReloadListener<Map<ResourceLocation, PlaylistDefinition>>
        implements IdentifiableResourceReloadListener {

    public static final ResourceLocation ID = CobbleTowers.id("playlists");
    private static final String FOLDER = "cobbletowers/playlists";

    private static volatile Map<ResourceLocation, PlaylistDefinition> LOADED = Map.of();

    /** The playlists of the last completed reload, in a stable (id) order. */
    public static List<PlaylistDefinition> all() {
        return List.copyOf(LOADED.values());
    }

    public static Optional<PlaylistDefinition> get(ResourceLocation id) {
        return Optional.ofNullable(LOADED.get(id));
    }

    /** Whether a run's playlist closes the vendor (Hardcore). */
    public static boolean vendorClosed(com.cobbletowers.persistence.PersistedRun run) {
        return run.options().playlist().flatMap(PlaylistRegistry::get).map(PlaylistDefinition::vendorClosed).orElse(false)
                // a weekly rule (P46) can close it too
                || com.cobbletowers.trial.TrialRules.hasRule(run, "no_vendor");
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected Map<ResourceLocation, PlaylistDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return JsonFolderLoader.load(manager, FOLDER, "playlist", PlaylistDefinition::fromJson);
    }

    @Override
    protected void apply(Map<ResourceLocation, PlaylistDefinition> prepared, ResourceManager manager, ProfilerFiller profiler) {
        LOADED = new LinkedHashMap<>(prepared);
        TowerLog.info("Loaded {} playlist(s).", prepared.size());
    }
}
