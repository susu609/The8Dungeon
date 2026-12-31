package net.susu609.the8dungeon.world.level.block.entity.event;

/** Sent by number: add new values at the end only, so older replays keep their meaning. */
public enum EventResolution {

    SUCCESS,
    FAILURE,
    ALREADY_RESOLVED,
    INVALID_CHOICE,
    OUT_OF_RANGE,
    INVALID_PLAYER,
    INVALID_ENTITY,
    MISSING_SEED
}