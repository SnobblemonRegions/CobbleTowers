package com.cobbletowers.hub;

import eu.pb4.polymer.resourcepack.api.PolymerModelData;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

/**
 * The Season Keep's item models (owner, 30 Nov 2026: the Records Hall's chest became a little castle), exported from the Blockbench
 * project {@code tools/tower_gen/season_keep/season_keep.bbmodel} by {@code season_keep/export.js}, whose positions are in
 * {@code season_keep/seed_parts.json}; and the floor ring's lit tier mark and the screen's two icons, written by {@code season_chest_export.py}.
 *
 * <p>The keep's parts are drawn from its foot (the middle of its underside, +z its front) moved so the display sits {@link #MODEL_UP} above
 * the foot: the body and its glowing bits, the roof (the lid, lifted by moving its display), and the hoard shown while the roof is up. Each
 * turret's crystal is centred on itself at {@link #CRYSTALS}, lit or dull.
 */
public final class SeasonChestModels {

    /** How far above the keep's foot every keep display sits (blocks): the models are drawn 16 units below their origin. */
    public static final double MODEL_UP = 1.5;
    /** How far the roof rises when a player walks up, and when a reward is waiting (blocks). Open, the plank board's underside stands about
     *  two thirds of a block over a standing player's eye, so they look in under it at the hoard (owner, 1 Dec 2026: "so players can see
     *  inside when it opens"; at 1.0 the board stopped at eye height). The hook may rise to just under the pulley: see {@link #ropeFor}. */
    public static final float LIFT_OPEN = 1.3f, LIFT_AJAR = 0.09f;
    /** Each turret's crystal, in the keep's frame (blocks from its foot, +z its front), by tower: as exported. */
    public static final Map<String, Vec3> CRYSTALS = new LinkedHashMap<>();

    static {
        // standing in the gold cups on the witch-hat roofs, over each turret's middle (tools/tower_gen/season_keep/seed_parts.json's
        // crystals, in blocks)
        double x = 0.9375, z = 0.6875, y = 2.17;
        CRYSTALS.put("neutral", new Vec3(-x, y, z));
        CRYSTALS.put("rootvale", new Vec3(x, y, z));
        CRYSTALS.put("tideforge", new Vec3(-x, y, -z));
        CRYSTALS.put("duskvale", new Vec3(x, y, -z));
    }

    /** The crane that hauls the roof up (owner, 30 Nov 2026: "a cartoonish crane open the lid"), in blocks from the keep's foot, as exported:
     *  its two halves' displays (an item model is at most three blocks tall), the winch wheel's middle, the bottom of the pulley at the
     *  boom's tip, and where the rope meets the hook on the roof's crown while the roof is down. */
    public static final double CRANE_LO_UP = 1.625, CRANE_HI_UP = 4.25, PULLEY_Y = 3.375, HOOK_TOP = 2.0375;
    public static final Vec3 WHEEL = new Vec3(-1.396875, 0.475, 0.0);   // on the winch cabin's outer face, beside the west wall

    /** How long the rope from the pulley to the hook is (blocks) with the roof lifted by {@code lift}. */
    public static float ropeFor(float lift) {
        return (float) (PULLEY_Y - HOOK_TOP - lift);
    }

    private static final Map<String, PolymerModelData> MODELS = new HashMap<>();

    static {
        for (String part : new String[] {"keep_body", "keep_body_glow", "keep_lid", "keep_lid_glow", "keep_hoard", "keep_crane_lo", "keep_crane_hi",
                "keep_crane_wheel", "keep_crane_rope", "inlay", "locked", "claimed"}) {
            request(part);
        }
        for (String tower : CRYSTALS.keySet()) {
            request("crystal_" + tower + "_on");
            request("crystal_" + tower + "_off");
        }
    }

    private static void request(String part) {
        MODELS.put(part, PolymerResourcePackUtils.requestModel(Items.PAPER, ResourceLocation.fromNamespaceAndPath("cobbletowers", "season_chest/" + part)));
    }

    private SeasonChestModels() {}

    /** Forces the class to load, so every model is requested before Polymer builds the pack. */
    public static void bootstrap() {}

    /** A keep part (keep_body, keep_body_glow, keep_lid, keep_lid_glow, keep_hoard), the floor's inlay, or the screen's icons, locked or claimed. */
    public static ItemStack part(String name) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(MODELS.get(name).value()));
        return stack;
    }

    /** A turret's crystal: lit once the player has cleared a full cycle of that tower, dull before. */
    public static ItemStack crystal(String tower, boolean lit) {
        return part("crystal_" + tower + (lit ? "_on" : "_off"));
    }
}
