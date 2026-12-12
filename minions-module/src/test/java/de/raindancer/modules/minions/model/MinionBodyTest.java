package de.raindancer.modules.minions.model;

import de.raindancer.core.world.figure.Pose;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MinionBodyTest {

    @Test
    @DisplayName("sulking, it hangs its head and keeps its arms round what it carries the whole time, sighing now and then")
    void sulks() {
        for (int tick = 0; tick < MinionBody.SULK.length(); tick += 2) {
            Pose pose = MinionBody.SULK.poseAt(tick);
            assertThat(pose.of("head").rotation().x).as("head down at " + tick).isGreaterThan(10f);
            assertThat(pose.of("arm_r").rotation().x).as("arms in front at " + tick).isLessThan(-20f);
            assertThat(pose.of("arm_l").rotation().x).isLessThan(-20f);
        }
        assertThat(MinionBody.SULK.poseAt(MinionBody.SULK.length() / 2).of("body").translation().y)
                .as("the sigh lifts it").isGreaterThan(MinionBody.SULK.poseAt(0).of("body").translation().y);
    }

    @Test
    @DisplayName("a stomp lifts one foot, brings it down and ends standing")
    void stomps() {
        assertThat(MinionBody.STOMP.poseAt(5).of("leg_r").rotation().x).isLessThan(-20f);
        assertThat(MinionBody.STOMP.finishedAt(MinionBody.STOMP.length())).isTrue();
        assertThat(MinionBody.STOMP.poseAt(MinionBody.STOMP.length()).of("leg_r").rotation().x).isZero();
    }
}
