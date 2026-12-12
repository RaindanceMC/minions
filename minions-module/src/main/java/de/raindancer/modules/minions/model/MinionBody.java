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

    /** A slow breath: the body and star rise and settle, the arms sway. Loops back to rest by itself. */
    public static final Animation IDLE = Animation.looping(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(20, Pose.REST
                    .with("body", BonePose.moved(0, 0.4f, 0))
                    .with("arm_r", BonePose.rotated(-6, 0, 0)).with("arm_l", BonePose.rotated(6, 0, 0))
                    .with("star", BonePose.moved(0, 0.8f, 0)))), 40);

    /** One stroke of its tool, on top of the idle bob. */
    public static final Animation SWING = Animation.once(List.of(
            new Animation.Keyframe(0, Pose.REST),
            new Animation.Keyframe(4, Pose.REST.with("arm_r", BonePose.rotated(-110, 0, 10))
                    .with("body", BonePose.rotated(-8, 0, 0))),
            new Animation.Keyframe(8, Pose.REST.with("arm_r", BonePose.rotated(25, 0, 0))
                    .with("body", BonePose.rotated(6, 0, 0)).with("head", BonePose.rotated(10, 0, 0))),
            new Animation.Keyframe(14, Pose.REST)));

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
                Bone.child("star", "head", pivot(8, 20.25f, 8), MinionsPack.starModel(star)),
                Bone.child("badge", "body", pivot(8, 6, 10), MinionsPack.badgeModel(tier))));
    }

    private static Vector3f pivot(float x, float y, float z) {
        return new Vector3f(x - 8, y, z - 8);
    }
}
