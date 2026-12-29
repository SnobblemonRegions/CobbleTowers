package com.cobbletowers.season.fallenstar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The places to click against the telescope that is really built. */
class TelescopeTest {

    private static final HubPlan PLAN = HubPlan.load();

    private static Map<List<Integer>, String> cells() throws IOException {
        BlockPlan p = BlockPlan.read(TelescopeTest.class.getResourceAsStream("/data/cobbletowers/structure/fallen_star_observatory.nbt"));
        Map<List<Integer>, String> out = new HashMap<>();
        for (int i = 0; i < p.count(); i++) {
            String name = p.palette().get(p.state(i)).getString("Name").replace("minecraft:", "");
            if (!name.equals("air") && !name.equals("light")) out.put(List.of(PLAN.at()[0] + p.x(i), PLAN.at()[1] + p.y(i), PLAN.at()[2] + p.z(i)), name);
        }
        return out;
    }

    /** Whichever open side of the foot or the lower tube the crosshair is on, a box is met before the block. */
    @Test
    void everyOpenSideIsBehindABox() throws IOException {
        var cells = cells();
        int feet = 0, tube = 0;
        for (var e : cells.entrySet()) {
            int x = e.getKey().get(0), y = e.getKey().get(1), z = e.getKey().get(2);
            boolean foot = y == 48 && x >= 71 && x <= 74 && z >= 62 && z <= 65 && e.getValue().equals("polished_deepslate");
            boolean gold = y >= 51 && y <= 53 && x >= 68 && x <= 71 && z >= 65 && z <= 68;
            if (!foot && !gold) continue;
            if (foot) feet++;
            else tube++;
            for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                if (cells.containsKey(List.of(x + d[0], y + d[1], z + d[2]))) continue;
                Vec3 before = new Vec3(x + 0.5 + d[0] * 0.54, y + 0.5 + d[1] * 0.54, z + 0.5 + d[2] * 0.54);
                assertTrue(TelescopePlan.BOXES.stream().anyMatch(b -> b.area().contains(before)), e.getValue() + " at " + e.getKey() + " towards " + List.of(d[0], d[1], d[2]));
            }
        }
        assertEquals(8, feet);
        assertTrue(tube >= 13, "the tube is somewhere else: " + tube);
    }

    /** From the two places where a click once met nothing, and all round: something of it is within a player's own reach of three blocks. */
    @Test
    void itIsInReachFromAllRound() throws IOException {
        var cells = cells();
        int places = 0;
        for (double x = 68.5; x <= 76; x++) for (double z = 61.5; z <= 69; z++) {
            int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
            if (cells.containsKey(List.of(cx, 48, cz)) || cells.containsKey(List.of(cx, 49, cz)) || Math.hypot(x - 72, z - 65) > 4) continue;
            Vec3 eye = new Vec3(x, 49.62, z);
            assertTrue(TelescopePlan.BOXES.stream().anyMatch(b -> b.area().distanceToSqr(eye) < 9), "from " + eye);
            places++;
        }
        assertTrue(places > 15);
        for (double[] at : new double[][] {{70.5, 66.5}, {71, 66.2}}) {
            Vec3 eye = new Vec3(at[0], 49.62, at[1]);
            assertTrue(TelescopePlan.BOXES.get(0).area().distanceToSqr(eye) < 4, "the eyepiece");
            assertTrue(TelescopePlan.BOXES.get(4).area().distanceToSqr(eye) < 4, "the foot");
        }
    }

    @Test
    void itTakesNoClickFromItsNeighbours() {
        for (TelescopePlan.Box b : TelescopePlan.BOXES) {
            for (HubPlan.Lamp l : PLAN.lamps()) {
                double x = l.core()[0] + 0.5, y = l.core()[1] - 2, z = l.core()[2] + 0.5;
                assertFalse(b.area().intersects(new AABB(x - 1.52, y, z - 1.52, x + 1.52, y + 4.6, z + 1.52)), b + " and lamp " + l.n());
            }
            double[] t = PLAN.tamsin();
            assertFalse(b.area().intersects(new AABB(t[0] - 0.45, t[1], t[2] - 0.45, t[0] + 0.45, t[1] + 2, t[2] + 0.45)), b + " and Tamsin");
            int[] a = PLAN.atlas();
            assertFalse(b.area().intersects(new AABB(a[0], a[1], a[2], a[0] + 1, a[1] + 1, a[2] + 1)), b + " and the Atlas");
        }
    }

    @Test
    void nothingStandsInTheLabel() throws IOException {
        var cells = cells();
        for (double x = -0.7; x <= 0.7; x += 0.35) for (double z = -0.7; z <= 0.7; z += 0.35) for (double y = 0; y <= 0.3; y += 0.3) {
            Vec3 p = TelescopePlan.LABEL.add(x, y, z);
            assertFalse(cells.containsKey(List.of((int) Math.floor(p.x), (int) Math.floor(p.y), (int) Math.floor(p.z))), p.toString());
        }
    }
}
