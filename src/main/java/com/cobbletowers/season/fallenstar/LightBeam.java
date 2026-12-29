package com.cobbletowers.season.fallenstar;

import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A beam of light that begins at a place and opens as it goes out, made of letters of the sky font: they glow evenly from every side, which an item
 * display seen from below does not. A letter shows its front only, so a beam people walk around takes four.
 */
final class LightBeam {

    private final TextDisplayElement[] sheets;
    private final float length;

    LightBeam(Showpiece on, Vec3 offset, float length, float width, boolean fromAllSides) {
        this.length = length;
        sheets = new TextDisplayElement[fromAllSides ? 4 : 1];
        for (int i = 0; i < sheets.length; i++) sheets[i] = on.picture("beam", offset, new Quaternionf(), length, width);
    }

    /** @param way turns +x to where the beam goes */
    void turn(Quaternionf way) {
        Vector3f middle = new Quaternionf(way).transform(new Vector3f(length / 2, 0, 0));
        for (int i = 0; i < sheets.length; i++) {
            sheets[i].setLeftRotation(new Quaternionf(way).rotateX((float) (Math.PI / 2 * i)));
            sheets[i].setTranslation(middle);
        }
    }

    /** From now on a turn takes this many ticks. */
    void smooth(int ticks) {
        for (TextDisplayElement s : sheets) s.setInterpolationDuration(ticks);
    }

    void go() {
        for (TextDisplayElement s : sheets) s.startInterpolation();
    }

    void remove(Showpiece from) {
        for (TextDisplayElement s : sheets) from.removeElement(s);
    }

    TextDisplayElement[] sheets() {
        return sheets;
    }
}
