package com.arzh.atomicforge.machine;
/**
 * Coalesces block-entity dirty marking (pure, unit-testable).
 * Continuous changes (progress, tank/energy movement, pipe transfers)
 * mark the chunk dirty at most once per {@link #INTERVAL_TICKS};
 * discrete changes (selection, start/complete, form/unform, break)
 * flush immediately via {@code force}. A pending mark is guaranteed
 * to flush on the first {@link #tick(long)} at or after the interval,
 * so while the chunk stays loaded the dirty flag lags state by less
 * than one interval. Callers also flush on chunk unload/removal.
 */
public final class DirtyThrottle {
    public static final long INTERVAL_TICKS = 10;
    private boolean pending = false;
    private long lastFlushTick = Long.MIN_VALUE / 2;
    /**
     * Record a change at {@code now}. Returns true when the caller
     * must call setChanged() right away (forced, first change, the
     * interval elapsed, or time moved backwards).
     */
    public boolean mark(long now, boolean force) {
        pending = true;
        if (force || now < lastFlushTick
                || now - lastFlushTick >= INTERVAL_TICKS) {
            pending = false;
            lastFlushTick = now;
            return true;
        }
        return false;
    }
    /** Per-tick check: true when a pending mark is due to flush. */
    public boolean tick(long now) {
        if (!pending) return false;
        return mark(now, false);
    }
    public boolean pending() { return pending; }
    /** Flush unconditionally (unload/removal): true if one was owed. */
    public boolean flushNow(long now) {
        if (!pending) return false;
        pending = false;
        lastFlushTick = now;
        return true;
    }
}
