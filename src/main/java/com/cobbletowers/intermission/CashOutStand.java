package com.cobbletowers.intermission;

import com.cobbletowers.api.tower.RunState;
import com.cobbletowers.persistence.PersistedRun;
import com.cobbletowers.route.door.SealDoorModels;
import com.cobbletowers.route.wall.RouteWalls;
import com.cobbletowers.runtime.TowerRuns;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.BlockDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.InteractionElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.VirtualElement;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The cash-out stand in the hall at the end of a cycle (owner, 29 Nov 2026): a plinth in the tower's trim with a gold cap, and over it CASH OUT,
 * KEEP YOUR LOOT and how many of the party have voted. A click casts (or takes back) the clicking player's cash-out vote, the same vote as
 * {@code /tower play cashout}; a strict majority ends the run with its banked loot. Polymer virtual entities only; it takes itself down when the
 * run leaves the hall. Main thread only.
 */
final class CashOutStand extends ElementHolder {

    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("cobbletowers", "draft_text");
    private static final Brightness FULL = new Brightness(15, 15);
    private static final int GOLD = 0xF2C744, INK = 0xE8DCC0, DIM = 0xA89B80;
    /** One click arrives as two interaction events; a player's clicks closer together than this are one. */
    private static final int CLICK_TICKS = 6;

    private final ServerLevel level;
    private final UUID runId;
    private final TextDisplayElement count;
    private final java.util.Map<UUID, Integer> clicked = new java.util.HashMap<>();
    private String countShown = "";
    private boolean gone;
    private int age;

    CashOutStand(ServerLevel level, UUID runId, ResourceLocation tower, Vec3 at) {
        this.level = level;
        this.runId = runId;
        BlockState trim = RouteWalls.trimOf(SealDoorModels.trimOf(tower));
        box(trim, -0.5, 0, -0.5, 1.0, 0.2, 1.0);                                       // foot
        box(trim, -0.32, 0.2, -0.32, 0.64, 0.8, 0.64);                                // column
        box(Blocks.GOLD_BLOCK.defaultBlockState(), -0.42, 1.0, -0.42, 0.84, 0.12, 0.84);   // cap
        line(2.05, 1.0f, "Cash out", GOLD);
        line(1.72, 0.6f, "Keep your loot", INK);
        count = line(1.42, 0.5f, "", DIM);
        InteractionElement click = new InteractionElement(new VirtualElement.InteractionHandler() {
            @Override
            public void interact(ServerPlayer player, InteractionHand hand) {
                if (hand == InteractionHand.MAIN_HAND) vote(player);
            }

            @Override
            public void attack(ServerPlayer player) {
                vote(player);
            }
        });
        click.setSize(1.1f, 2.3f);
        addElement(click);
        ChunkAttachment.ofTicking(this, level, at);
        refreshCount();
    }

    boolean isGone() {
        return gone;
    }

    @Override
    public void destroy() {
        gone = true;
        super.destroy();
    }

    private void vote(ServerPlayer player) {
        int tick = level.getServer().getTickCount();
        Integer last = clicked.get(player.getUUID());
        if (last != null && tick - last < CLICK_TICKS) return;
        clicked.put(player.getUUID(), tick);
        boolean want = !IntermissionService.votedCashOut(runId, player.getUUID());
        String reply = IntermissionService.cashOut(level.getServer(), player, want);
        if (!reply.isEmpty()) player.displayClientMessage(Component.literal(reply), true);
        player.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6f, want ? 1.4f : 0.9f);
        refreshCount();
    }

    private void refreshCount() {
        int[] tally = IntermissionService.cashOutTally(level.getServer(), runId);
        String text = tally[1] <= 0 ? "" : tally[0] + " of " + tally[1] + " voted";
        if (!text.equals(countShown)) {
            countShown = text;
            count.setText(lettered(text, DIM));
        }
    }

    @Override
    protected void onTick() {
        age++;
        if (age % 10 != 0) return;
        Optional<PersistedRun> run = TowerRuns.get(runId);
        if (run.isEmpty() || run.get().state() != RunState.INTERMISSION || CycleEnd.nextAscension(run.get()) <= 0) {
            CycleEnd.drop(runId);
            return;
        }
        refreshCount();
    }

    // ---- building ----------------------------------------------------------------------------------------------------------------

    private void box(BlockState state, double x, double y, double z, double w, double h, double d) {
        BlockDisplayElement e = new BlockDisplayElement(state);
        e.setTranslation(new Vector3f((float) x, (float) y, (float) z));
        e.setScale(new Vector3f((float) w, (float) h, (float) d));
        e.setViewRange(0.8f);
        e.setShadowRadius(0);
        addElement(e);
    }

    private TextDisplayElement line(double y, float scale, String text, int rgb) {
        TextDisplayElement t = new TextDisplayElement(lettered(text, rgb));
        t.setBillboardMode(Display.BillboardConstraints.VERTICAL);
        t.setTextAlignment(Display.TextDisplay.Align.CENTER);
        t.setLineWidth(300);
        t.setBackground(0);
        t.setShadow(true);
        t.setBrightness(FULL);
        t.setViewRange(0.8f);
        t.setScale(new Vector3f(scale, scale, scale));
        t.setOffset(new Vec3(0, y, 0));
        return addElement(t);
    }

    private static Component lettered(String text, int rgb) {
        return Component.literal(text.toUpperCase(Locale.ROOT)).withStyle(Style.EMPTY.withFont(FONT).withColor(rgb));
    }
}
