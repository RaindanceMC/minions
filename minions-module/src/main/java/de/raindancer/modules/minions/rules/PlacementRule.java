package de.raindancer.modules.minions.rules;

import java.util.Optional;

/** Where a minion may stand, how many somebody may have, and which blocks around it it may touch. */
public final class PlacementRule implements IMinionsRule {

    static final int NEAR = 8;

    /** @return the message key's last part when it may not stand there */
    public Optional<String> refusal(int owned, int slots, boolean mayBuild, boolean taken, boolean room) {
        if (owned >= slots) {
            return Optional.of("no-slot");
        }
        if (!mayBuild) {
            return Optional.of("not-yours");
        }
        if (taken) {
            return Optional.of("taken");
        }
        return room ? Optional.empty() : Optional.of("no-room");
    }

    /** The owner, or staff, may open and empty a minion; anybody else only looks at it from outside. */
    public boolean mayManage(java.util.UUID owner, java.util.UUID viewer, boolean admin) {
        return admin || owner.equals(viewer);
    }

    /** Collecting and picking up happen standing next to it, so a minion is a place, not a remote bank. */
    public boolean nearEnough(double distanceSquared) {
        return distanceSquared <= NEAR * NEAR;
    }

    public int slots(int base, int bought, int most) {
        return Math.min(most, base + Math.max(0, bought));
    }

    public boolean mayBuySlot(int base, int bought, int most) {
        return base + bought < most;
    }

    /** Each slot costs the price once more than the one before. */
    public long slotPrice(long price, int bought) {
        return price * (Math.max(0, bought) + 1L);
    }

    /**
     * Claims are respected even though nobody stands there: a minion in a claim works only where its owner may
     * break, one in the wild only in the wild.
     *
     * @param ownerMayThere empty for unclaimed ground, else whether the owner may break there
     */
    public boolean mayTouch(boolean minionInWild, Optional<Boolean> ownerMayThere) {
        return ownerMayThere.orElse(minionInWild);
    }
}
