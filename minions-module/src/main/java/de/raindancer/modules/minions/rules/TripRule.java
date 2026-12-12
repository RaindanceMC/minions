package de.raindancer.modules.minions.rules;

import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Work;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The way a minion goes about one piece of work: out to the block, a few strokes, the harvest on the last one, and
 * back to its own spot with what it got. Positions are block centres in the world, times in ticks from the start.
 */
public final class TripRule implements IMinionsRule {

    /** How far short of a block's centre it stops, so it stands beside the crop and not in it. */
    public static final double REACH = 0.85;
    public static final double BLOCKS_PER_SECOND = 3.0;
    private static final double SAMPLE = 0.25;
    private static final double HALF_WIDTH = 0.35;
    /** A display slides at most 59 ticks; a long way is cut into steps. */
    public static final int LONGEST_STEP = 40;
    public static final int STROKE_TICKS = 10;
    /** When in a stroke the tool comes down. */
    public static final int HIT_AT = 6;
    public static final int TURN_TICKS = 4;
    /** Putting what it carries into the chest. */
    public static final int PUT_TICKS = 12;

    /** One stretch of walking: where to, facing which way, over how many ticks. */
    public record Leg(double x, double z, float yaw, int ticks) {
    }

    /**
     * @param impact when the work is done to the world, counted from the start
     * @param total  when it stands at home again, facing its chest
     */
    public record Trip(List<Leg> out, int strokes, int impact, List<Leg> back, int total) {

        /** When it arrives at the block and starts its strokes. */
        public int arrive() {
            return out.stream().mapToInt(Leg::ticks).sum();
        }

        /** When it sets off home with what it got. */
        public int leave() {
            return arrive() + strokes * STROKE_TICKS;
        }
    }

    /** Plans on open ground. */
    public Trip plan(Spot home, Work work) {
        return plan(home, work, spot -> true);
    }

    /**
     * @param open whether it can walk through a block at its feet; it stops in front of the first one it cannot, a
     *             fence or a wall, and works from there, so it never walks through anything
     */
    public Trip plan(Spot home, Work work, Predicate<Spot> open) {
        double hx = home.centreX();
        double hz = home.centreZ();
        double tx = work.target().centreX();
        double tz = work.target().centreZ();
        double dx = tx - hx;
        double dz = tz - hz;
        double distance = Math.hypot(dx, dz);
        List<Leg> out = new ArrayList<>();
        List<Leg> back = new ArrayList<>();
        double walk = Math.min(distance - REACH, clear(home, dx, dz, distance, open));
        if (walk > 0.25) {
            double ex = hx + dx / distance * walk;
            double ez = hz + dz / distance * walk;
            out.addAll(legs(hx, hz, ex, ez, walk));
            back.addAll(legs(ex, ez, hx, hz, walk));
        }
        int strokes = strokes(work);
        int arrive = out.stream().mapToInt(Leg::ticks).sum();
        int impact = arrive + (strokes - 1) * STROKE_TICKS + HIT_AT;
        int total = arrive + strokes * STROKE_TICKS + back.stream().mapToInt(Leg::ticks).sum() + TURN_TICKS + PUT_TICKS;
        return new Trip(List.copyOf(out), strokes, impact, List.copyOf(back), total);
    }

    /** How far it gets along the line before a block it cannot walk through, keeping half its width off it. */
    private static double clear(Spot home, double dx, double dz, double distance, Predicate<Spot> open) {
        for (double d = SAMPLE; d < distance; d += SAMPLE) {
            Spot at = new Spot(home.world(), (int) Math.floor(home.centreX() + dx / distance * d), home.y(),
                    (int) Math.floor(home.centreZ() + dz / distance * d));
            if (!at.equals(home) && !open.test(at)) {
                return d - HALF_WIDTH;
            }
        }
        return distance;
    }

    /** Hoe and shears twice, a cane knife three times, an axe four; a bend to breed or pick up once. */
    public static int strokes(Work work) {
        return switch (work) {
            case Work.Harvest ignored -> 2;
            case Work.Cut ignored -> 3;
            case Work.Fell ignored -> 4;
            case Work.Shear ignored -> 2;
            case Work.Breed ignored -> 1;
            case Work.PickUp ignored -> 1;
        };
    }

    /** Yaw as an entity's: 0 faces south (+z), -90 east (+x). */
    public static float yaw(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    private static List<Leg> legs(double fromX, double fromZ, double toX, double toZ, double distance) {
        int ticks = Math.max(1, (int) Math.ceil(distance / BLOCKS_PER_SECOND * 20));
        int steps = (ticks + LONGEST_STEP - 1) / LONGEST_STEP;
        float yaw = yaw(toX - fromX, toZ - fromZ);
        List<Leg> legs = new ArrayList<>();
        int done = 0;
        for (int step = 1; step <= steps; step++) {
            int until = ticks * step / steps;
            double f = (double) step / steps;
            legs.add(new Leg(fromX + (toX - fromX) * f, fromZ + (toZ - fromZ) * f, yaw, until - done));
            done = until;
        }
        return legs;
    }
}
