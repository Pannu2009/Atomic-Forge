package com.arzh.atomicforge.machine;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/**
 * Immutable recipe lookup index (pure, unit-testable): recipes in a
 * fixed order, indexed by id and by every input key they accept
 * (tag inputs are expanded to their member items by the caller when
 * the index is built). Built once per datapack reload instead of
 * rescanning the whole catalogue on every lookup.
 */
public final class RecipeIndex<K, I, R> {
    /** One recipe: its id, every input key it accepts, the recipe. */
    public record Entry<K, I, R>(K id, List<I> inputs, R recipe) {}
    private final List<R> all;
    private final Map<K, R> byId;
    private final Map<I, List<R>> byInput;
    private RecipeIndex(List<R> all, Map<K, R> byId,
            Map<I, List<R>> byInput) {
        this.all = all; this.byId = byId; this.byInput = byInput;
    }
    /** Entries keep their given order in every view. A repeated id
     *  keeps the first entry; a repeated input within one entry is
     *  indexed once. */
    public static <K, I, R> RecipeIndex<K, I, R> build(
            List<Entry<K, I, R>> entries) {
        List<R> all = new ArrayList<>(entries.size());
        Map<K, R> byId = new LinkedHashMap<>();
        Map<I, List<R>> byInput = new LinkedHashMap<>();
        for (Entry<K, I, R> e : entries) {
            all.add(e.recipe());
            byId.putIfAbsent(e.id(), e.recipe());
            for (I input : e.inputs()) {
                List<R> list = byInput.computeIfAbsent(input,
                    k -> new ArrayList<>());
                if (!list.contains(e.recipe())) list.add(e.recipe());
            }
        }
        Map<I, List<R>> frozen = new LinkedHashMap<>();
        byInput.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        return new RecipeIndex<>(List.copyOf(all), Map.copyOf(byId),
            Map.copyOf(frozen));
    }
    public List<R> all() { return all; }
    public R byId(K id) { return id == null ? null : byId.get(id); }
    public List<R> forInput(I input) {
        if (input == null) return List.of();
        return byInput.getOrDefault(input, List.of());
    }
    public boolean isEmpty() { return all.isEmpty(); }
}
