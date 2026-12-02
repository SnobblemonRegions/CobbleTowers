package com.cobbletowers.definition;

import com.cobbletowers.CobbleTowers;
import com.cobbletowers.TowerLog;
import com.cobbletowers.mastery.MasteryTracks;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Loads mastery tracks (P37) from {@code data/<namespace>/cobbletowers/mastery_tracks/*.json} on every reload. A
 * malformed file is skipped with a message naming it; the merge is {@link MasteryTracks}.
 */
public final class MasteryTrackRegistry
        extends SimplePreparableReloadListener<Map<ResourceLocation, MasteryTrackDefinition>>
        implements IdentifiableResourceReloadListener {

    public static final ResourceLocation ID = CobbleTowers.id("mastery_tracks");
    private static final String FOLDER = "cobbletowers/mastery_tracks";

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected Map<ResourceLocation, MasteryTrackDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return JsonFolderLoader.load(manager, FOLDER, "mastery track", (id, json) -> MasteryTrackDefinition.fromJson(json));
    }

    @Override
    protected void apply(Map<ResourceLocation, MasteryTrackDefinition> prepared, ResourceManager manager, ProfilerFiller profiler) {
        MasteryTracks.setLoaded(prepared);
        TowerLog.info("Loaded {} mastery track file(s).", prepared.size());
    }
}
