package com.arzh.atomicforge.machine;
import java.util.HashMap;
import java.util.Map;
/**
 * Per-key action cooldown in ticks (pure, unit-testable), used to
 * rate-limit client->server recipe-selection packets per player.
 * An attempt is recorded whether or not it later validates, so
 * spamming invalid packets is throttled too. Expired entries are
 * pruned opportunistically so the map cannot grow without bound.
 */
public final class CooldownGate<K> {
    private final long cooldownTicks;
    private final Map<K, Long> lastAttempt = new HashMap<>();
    public CooldownGate(long cooldownTicks) {
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }
    /**
     * True (and records the attempt) when {@code key} last acted at
     * least {@code cooldownTicks} ago; false inside the window.
     * Time moving backwards resets the entry instead of locking the
     * key out.
     */
    public synchronized boolean tryAcquire(K key, long now) {
        Long last = lastAttempt.get(key);
        if (last != null && now >= last && now - last < cooldownTicks)
            return false;
        lastAttempt.put(key, now);
        if (lastAttempt.size() > 1024)
            lastAttempt.values().removeIf(
                t -> now >= t && now - t >= cooldownTicks);
        return true;
    }
    public synchronized int trackedKeys() { return lastAttempt.size(); }
}
