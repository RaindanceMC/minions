package de.raindancer.modules.minions.model;

import de.raindancer.core.world.figure.Animation;
import de.raindancer.core.world.figure.Bone;
import de.raindancer.core.world.figure.BonePose;
import de.raindancer.core.world.figure.FigureModel;
import de.raindancer.core.world.figure.Pose;
import de.raindancer.modules.minions.store.MinionsPack;
import org.joml.Vector3f;

import java.util.List;

/**
 * A minion's skeleton and moves. Pivots are art/pack.py's, moved so the figure's feet are at its spot's centre; the
 * models carry their pivot at their own centre, so each bone turns about its joint.
 */
public final class MinionBody {

    /** About 0.8 blocks tall: a helper at knee height, not a second player. */
    public static final float SCALE = 0.6f;
    public static final float WIDTH = 0.6f;
    public static final float HEIGHT = 0.85f;
    public static final List<String> BONES = List.of("body", "leg_r", "leg_l", "arm_r", "arm_l", "head");
    /** The bone what it carries is shown on, in front of its belly, an item shrunk to fit its arms. */
    public static final String HELD = "held";
    /** The status star is a gem of a pixel and a half, drawn this much bigger to be read from a few blocks away. */
    private static final float STAR_SCALE = 2.5f;
    private static final float HELD_SCALE = 0.45f;

    /** A slow breath: the body and star rise and settle, the arms sway. Loops back to rest by itself. */
    public static final Animation IDLE = Animation.looping(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(20, Pose.REST
                    .with("body", BonePose.moved(0, 0.4f, 0))
                    .with("arm_r", BonePose.rotated(-6, 0, 0)).with("arm_l", BonePose.rotated(6, 0, 0))
                    .with("star", BonePose.moved(0, 0.8f, 0)))), 40);

    /** Short quick steps: legs and arms swing against each other, the body bobs twice a stride. */
    public static final Animation WALK = Animation.looping(List.of(
            new Animation.Keyframe(0, stride(1f, 0f)),
            new Animation.Keyframe(3, stride(0f, 0.5f)),
            new Animation.Keyframe(6, stride(-1f, 0f)),
            new Animation.Keyframe(9, stride(0f, 0.5f))), 12);

    /** Walking with both arms held out in front, carrying what it got. */
    public static final Animation CARRY_WALK = Animation.looping(List.of(
            new Animation.Keyframe(0, carrying(stride(1f, 0f))),
            new Animation.Keyframe(3, carrying(stride(0f, 0.5f))),
            new Animation.Keyframe(6, carrying(stride(-1f, 0f))),
            new Animation.Keyframe(9, carrying(stride(0f, 0.5f)))), 12);

    /** Standing with its arms out, about to put something down. */
    public static final Animation CARRY = Animation.still(carrying(Pose.REST));

    /** One stroke of its tool: raised, brought down at {@code TripRule.HIT_AT}, back. On top of the base animation. */
    public static final Animation STROKE = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(4, Pose.REST.with("arm_r", BonePose.rotated(-120, 0, 12))
                    .with("body", BonePose.rotated(-6, 0, 0))),
            new Animation.Keyframe(6, Pose.REST.with("arm_r", BonePose.rotated(20, 0, 0))
                    .with("body", BonePose.rotated(8, 0, 0)).with("head", BonePose.rotated(12, 0, 0))),
            new Animation.Keyframe(10, Pose.REST)));

    /** Bending down to an animal or an item on the ground. */
    public static final Animation BEND = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(5, Pose.REST.with("body", BonePose.rotated(25, 0, 0))
                    .with("arm_r", BonePose.rotated(-45, 0, 0)).with("arm_l", BonePose.rotated(-45, 0, 0))
                    .with("head", BonePose.rotated(10, 0, 0))),
            new Animation.Keyframe(10, Pose.REST)));

    /** Putting what it carried into the chest: arms down into it and back. Plays over {@link #CARRY}. */
    public static final Animation PUT = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(6, Pose.REST.with("arm_r", BonePose.rotated(30, 0, 0))
                    .with("arm_l", BonePose.rotated(30, 0, 0)).with("body", BonePose.rotated(12, 0, 0))),
            new Animation.Keyframe(12, Pose.REST)));

    /** Idle now and then: a scratch of the head with the free hand. */
    public static final Animation SCRATCH = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(8, Pose.REST.with("arm_l", BonePose.rotated(-150, 0, -25))
                    .with("head", BonePose.rotated(0, 0, 8))),
            new Animation.Keyframe(14, Pose.REST.with("arm_l", BonePose.rotated(-140, 0, -20))
                    .with("head", BonePose.rotated(0, 0, 8))),
            new Animation.Keyframe(20, Pose.REST.with("arm_l", BonePose.rotated(-150, 0, -25))
                    .with("head", BonePose.rotated(0, 0, 8))),
            new Animation.Keyframe(30, Pose.REST)));

    /** Idle now and then: leaning on its tool, weight on one leg. */
    public static final Animation LEAN = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(10, Pose.REST.with("body", BonePose.rotated(0, 0, 7))
                    .with("arm_r", BonePose.rotated(-20, 0, 10)).with("head", BonePose.rotated(0, 0, -6))),
            new Animation.Keyframe(40, Pose.REST.with("body", BonePose.rotated(0, 0, 7))
                    .with("arm_r", BonePose.rotated(-20, 0, 10)).with("head", BonePose.rotated(0, 0, -6))),
            new Animation.Keyframe(50, Pose.REST)));

    /** Idle now and then: a look to one side and the other. */
    public static final Animation LOOK_AROUND = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(10, Pose.REST.with("head", BonePose.rotated(0, 45, 0))),
            new Animation.Keyframe(22, Pose.REST.with("head", BonePose.rotated(0, 45, 0))),
            new Animation.Keyframe(34, Pose.REST.with("head", BonePose.rotated(0, -45, 0))),
            new Animation.Keyframe(44, Pose.REST.with("head", BonePose.rotated(0, -45, 0))),
            new Animation.Keyframe(54, Pose.REST)));

    public static final List<Animation> GESTURES = List.of(SCRATCH, LEAN, LOOK_AROUND);

    /**
     * Nowhere left to put its harvest: head hung, the harvest hugged to its belly, shoulders slumped; halfway round
     * a sigh lifts it and lets it sink again.
     */
    public static final Animation SULK = Animation.looping(List.of(
            new Animation.Keyframe(0, sulking(0f)),
            new Animation.Keyframe(26, sulking(0f)),
            new Animation.Keyframe(34, sulking(1f)),
            new Animation.Keyframe(46, sulking(0f))), 60);

    /** Sulking now and then: one foot stamped down, a shake of the head. */
    public static final Animation STOMP = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(5, Pose.REST.with("leg_r", BonePose.rotated(-35, 0, 0))
                    .with("head", BonePose.rotated(0, 12, 0))),
            new Animation.Keyframe(8, Pose.REST.with("body", BonePose.moved(0, -0.4f, 0))
                    .with("head", BonePose.rotated(0, -12, 0))),
            new Animation.Keyframe(16, Pose.REST)));

    private static Pose sulking(float sigh) {
        return Pose.REST
                .with("head", BonePose.rotated(26 - 8 * sigh, 0, 0))
                .with("body", new BonePose(new org.joml.Vector3f(5 - 3 * sigh, 0, 0),
                        new org.joml.Vector3f(0, 0.5f * sigh, 0)))
                .with("arm_r", BonePose.rotated(-38, 0, 14)).with("arm_l", BonePose.rotated(-38, 0, -14));
    }

    /** How far the head turns to follow someone, before the rest of it would have to turn. */
    public static final float MOST_HEAD_TURN = 70f;
    public static final float MOST_HEAD_TILT = 35f;

    private static Pose stride(float swing, float bob) {
        return Pose.REST
                .with("leg_r", BonePose.rotated(28 * swing, 0, 0)).with("leg_l", BonePose.rotated(-28 * swing, 0, 0))
                .with("arm_r", BonePose.rotated(-22 * swing, 0, 0)).with("arm_l", BonePose.rotated(22 * swing, 0, 0))
                .with("body", BonePose.moved(0, bob, 0));
    }

    private static Pose carrying(Pose pose) {
        return pose.with("arm_r", BonePose.rotated(-70, 0, 8)).with("arm_l", BonePose.rotated(-70, 0, -8));
    }

    /**
     * The idle breath with the head turned toward something: {@code yaw} and {@code pitch} as an entity's look
     * (yaw 0 south, pitch positive down), the body facing {@code bodyYaw}. Too far round, it turns as far as a neck can.
     */
    public static Animation idleLooking(float bodyYaw, float yaw, float pitch) {
        BonePose turn = headTurn(bodyYaw, yaw, pitch);
        List<Animation.Keyframe> frames = IDLE.keyframes().stream().map(frame -> new Animation.Keyframe(frame.tick(),
                frame.pose().with("head", frame.pose().of("head").plus(turn)))).toList();
        return Animation.looping(frames, IDLE.length());
    }

    /** The head's own rotation for a look: a bone turns the other way round to an entity's yaw. */
    public static BonePose headTurn(float bodyYaw, float yaw, float pitch) {
        float turn = wrap(yaw - bodyYaw);
        turn = Math.max(-MOST_HEAD_TURN, Math.min(MOST_HEAD_TURN, turn));
        float tilt = Math.max(-MOST_HEAD_TILT, Math.min(MOST_HEAD_TILT, pitch));
        return BonePose.rotated(tilt, -turn, 0);
    }

    private static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    private MinionBody() {
    }

    public static FigureModel model(Job job, de.raindancer.core.content.Rarity tier, String star) {
        return FigureModel.of(SCALE, List.of(
                Bone.root("body", pivot(8, 3, 8), MinionsPack.boneModel(job, "body")),
                Bone.child("leg_r", "body", pivot(6.5f, 3, 8), MinionsPack.boneModel(job, "leg_r")),
                Bone.child("leg_l", "body", pivot(9.5f, 3, 8), MinionsPack.boneModel(job, "leg_l")),
                Bone.child("arm_r", "body", pivot(4, 8, 8), MinionsPack.boneModel(job, "arm_r")),
                Bone.child("arm_l", "body", pivot(12, 8, 8), MinionsPack.boneModel(job, "arm_l")),
                Bone.child("head", "body", pivot(8, 8, 8), MinionsPack.boneModel(job, "head")),
                Bone.child("star", "head", pivot(8, 20.25f, 8), MinionsPack.starModel(star)).scaled(STAR_SCALE),
                Bone.child(HELD, "body", pivot(8, 6.5f, 12.5f), MinionsPack.emptyModel()).scaled(HELD_SCALE),
                Bone.child("badge", "body", pivot(8, 6, 10), MinionsPack.badgeModel(tier))));
    }

    private static Vector3f pivot(float x, float y, float z) {
        return new Vector3f(x - 8, y, z - 8);
    }
}
