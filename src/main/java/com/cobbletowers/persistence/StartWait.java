package com.cobbletowers.persistence;

/** What a run start does while its party journal is on the way to the disk. Pure. */
public enum StartWait {
    WAIT, GO, GIVE_UP;

    /** A disk that needs longer than this is not going to make it; nothing has moved yet, so giving up costs nothing. */
    public static final long PATIENCE_MILLIS = 30_000L;

    /** What became of a checkpoint. */
    public enum Written { NOT_YET, KEPT, FAILED }

    public static StartWait of(Written written, long waitedMillis) {
        return switch (written) {
            case KEPT -> GO;                                             // however long it took
            case FAILED -> GIVE_UP;
            case NOT_YET -> waitedMillis >= PATIENCE_MILLIS ? GIVE_UP : WAIT;
        };
    }
}
