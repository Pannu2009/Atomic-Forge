package com.arzh.atomicforge.recipe;
import com.arzh.atomicforge.machine.ProcessingLogic;
import com.arzh.atomicforge.machine.CoolingLogic;
import com.arzh.atomicforge.registry.ModRegistries;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.Logger;
/**
 * Data-driven transmutation recipe (Phase 5). Datapack JSON type
 * {@code atomicforge:transmutation}; see README for the schema.
 * Outputs are always fixed quantities. Pressure is the fixed chamber pressure (bar, min 20) enforced
 * before a recipe starts; waste, when defined, is a fixed output. No waste quantities are invented by default recipes.
 * <p>Almost Unified compatibility (no AU dependency): AU's generic unifier
 * rewrites {@code input}/{@code output} JSON in place, so this codec is
 * deliberately lenient - unknown fields are ignored, {@code input} may carry
 * both {@code tag} and {@code item} (tag wins), {@code output}/{@code waste}
 * accept {@code id} or {@code item}, and a missing {@code count} means 1.
 * A recipe that is still malformed (unknown item/fluid, out-of-range
 * numbers, tag-only output, ...) does not throw or fail the datapack
 * reload: it loads disabled with a warning and is filtered out by
 * RecipeCatalog, so one bad/AU-mangled recipe cannot take the rest down.
 */
public record TransmutationRecipe(Category category, InputSpec input,
        OutputSpec output, int energyPerTick, int durationTicks, int minWidth, int minCoils,
        Optional<FluidSpec> fluidInput, Optional<Double> temperature,
        Optional<Double> pressure, Optional<OutputSpec> waste, boolean enabled)
        implements Recipe<RecipeInput> {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Malformed recipes load inert (enabled=false) with a warning
     *  instead of throwing; see class javadoc. Field values are kept
     *  as authored so validate() still reports what is wrong. */
    public TransmutationRecipe {
        if (category == null) category = Category.FICTIONAL;
        if (input == null) input = new InputSpec(Optional.empty(), Optional.empty(), 0);
        if (output == null) output = new OutputSpec("", 0);
        if (fluidInput == null) fluidInput = Optional.empty();
        if (temperature == null) temperature = Optional.empty();
        if (pressure == null) pressure = Optional.empty();
        if (waste == null) waste = Optional.empty();
        List<String> errors = validateFields(input, output, energyPerTick,
            durationTicks, minWidth, minCoils, fluidInput, temperature, pressure, waste);
        if (!errors.isEmpty()) {
            enabled = false;
            LOGGER.warn("Ignoring invalid atomicforge:transmutation recipe"
                + " (output '{}'): {}", output.id(), String.join("; ", errors));
        }
    }
    public enum Category {
        STRUCTURAL, CHEMICAL, NUCLEAR, FICTIONAL;
        /** Unknown category names fall back to FICTIONAL (display-only
         *  grouping) instead of rejecting the whole recipe. */
        public static final Codec<Category> CODEC = Codec.STRING.comapFlatMap(
            s -> {
                try { return DataResult.success(valueOf(s.trim().toUpperCase(Locale.ROOT))); }
                catch (IllegalArgumentException | NullPointerException e) {
                    return DataResult.success(FICTIONAL);
                }
            }, c -> c.name().toLowerCase(Locale.ROOT));
    }
    /** Tag or item (tag wins if both are present), plus a fixed count. */
    public record InputSpec(Optional<String> tag, Optional<String> item, int count) {
        public InputSpec {
            if (tag == null) tag = Optional.empty();
            if (item == null) item = Optional.empty();
            // AU may add a unification tag without removing the item:
            // the tag is the more general input, so it wins.
            if (tag.isPresent()) item = Optional.empty();
        }
        private static InputSpec create(Optional<String> tag, Optional<String> item,
                Optional<String> id, Integer count) {
            return new InputSpec(tag, item.isPresent() ? item : id, count);
        }
        public static final Codec<InputSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("tag").forGetter(InputSpec::tag),
            Codec.STRING.optionalFieldOf("item").forGetter(InputSpec::item),
            Codec.STRING.optionalFieldOf("id").forGetter(s -> Optional.empty()),
            Codec.INT.optionalFieldOf("count", 1).forGetter(InputSpec::count)
        ).apply(i, InputSpec::create));
        public boolean matches(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (tag.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(tag.get());
                return id != null && stack.is(TagKey.create(Registries.ITEM, id));
            }
            return item.isPresent() && BuiltInRegistries.ITEM.getKey(stack.getItem())
                .toString().equals(item.get());
        }
        public List<ItemStack> displayStacks() {
            List<ItemStack> out = new ArrayList<>();
            if (tag.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(tag.get());
                if (id != null) BuiltInRegistries.ITEM
                    .getTagOrEmpty(TagKey.create(Registries.ITEM, id))
                    .forEach(h -> { if (count > 0) out.add(new ItemStack(h.value(), count)); });
            } else if (item.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(item.get());
                Item it = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
                if (it != Items.AIR && count > 0) out.add(new ItemStack(it, count));
            }
            return out;
        }
        public Ingredient ingredient() {
            if (tag.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(tag.get());
                if (id != null) return Ingredient.of(TagKey.create(Registries.ITEM, id));
            }
            if (item.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(item.get());
                Item it = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
                if (it != Items.AIR) return Ingredient.of(it);
            }
            return Ingredient.EMPTY;
        }
    }
    public record OutputSpec(String id, int count) {
        public OutputSpec { if (id == null) id = ""; }
        private static OutputSpec create(Optional<String> id, Optional<String> item,
                Optional<String> tag, Integer count) {
            // AU writes outputs with "id" or "item" depending on the
            // unifier. A tag-only output has no single target item we
            // may pick, so it stays empty and validate() disables the
            // recipe instead of guessing an output.
            return new OutputSpec(id.or(() -> item).orElse(""), count);
        }
        public static final Codec<OutputSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("id")
                .forGetter(s -> s.id().isEmpty() ? Optional.empty() : Optional.of(s.id())),
            Codec.STRING.optionalFieldOf("item").forGetter(s -> Optional.empty()),
            Codec.STRING.optionalFieldOf("tag").forGetter(s -> Optional.empty()),
            Codec.INT.optionalFieldOf("count", 1).forGetter(OutputSpec::count)
        ).apply(i, OutputSpec::create));
        public ItemStack stack() {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item it = rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
            return it == Items.AIR || count <= 0 ? ItemStack.EMPTY : new ItemStack(it, count);
        }
    }
    public record FluidSpec(String fluid, int amount) {
        public FluidSpec { if (fluid == null) fluid = ""; }
        private static FluidSpec create(Optional<String> fluid, Optional<String> id,
                Integer amount) {
            return new FluidSpec(fluid.or(() -> id).orElse(""), amount);
        }
        public static final Codec<FluidSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("fluid")
                .forGetter(s -> s.fluid().isEmpty() ? Optional.empty() : Optional.of(s.fluid())),
            Codec.STRING.optionalFieldOf("id").forGetter(s -> Optional.empty()),
            Codec.INT.optionalFieldOf("amount", 1000).forGetter(FluidSpec::amount)
        ).apply(i, FluidSpec::create));
        public Fluid fluidType() {
            ResourceLocation rl = ResourceLocation.tryParse(fluid);
            return rl == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(rl);
        }
    }
    /** Readable validation errors; empty means the definition is sane.
     *  Non-empty means the recipe loads disabled (see constructor). */
    public List<String> validate() {
        return validateFields(input, output, energyPerTick, durationTicks,
            minWidth, minCoils, fluidInput, temperature, pressure, waste);
    }
    private static List<String> validateFields(InputSpec input, OutputSpec output,
            int energyPerTick, int durationTicks, int minWidth, int minCoils,
            Optional<FluidSpec> fluidInput, Optional<Double> temperature,
            Optional<Double> pressure, Optional<OutputSpec> waste) {
        List<String> errors = new ArrayList<>();
        if (input.tag().isPresent() == input.item().isPresent())
            errors.add("input must set exactly one of 'tag' or 'item'");
        input.tag().ifPresent(t -> {
            if (ResourceLocation.tryParse(t) == null) errors.add("input.tag is not a valid id: " + t);
        });
        input.item().ifPresent(t -> {
            if (ResourceLocation.tryParse(t) == null) errors.add("input.item is not a valid id: " + t);
        });
        if (input.count() <= 0 || input.count() > 128) errors.add("input.count must be 1..128");
        input.item().ifPresent(id->{var rl=ResourceLocation.tryParse(id); if(rl!=null&&!BuiltInRegistries.ITEM.containsKey(rl))errors.add("input.item not found: "+id);});
        if (ResourceLocation.tryParse(output.id()) == null) errors.add("output.id is not a valid id");
        if (output.count() <= 0 || output.count() > 128) errors.add("output.count must be 1..128");
        {var rl=ResourceLocation.tryParse(output.id()); if(rl!=null&&!BuiltInRegistries.ITEM.containsKey(rl))errors.add("output.id not found: "+output.id());}
        if (energyPerTick <= 0 || energyPerTick > 32767) errors.add("energy_per_tick must be 1..32767");
        if (durationTicks <= 0 || durationTicks > 72000) errors.add("duration_ticks must be 1..72000");
        if (minWidth < 7 || minWidth > 128)
            errors.add("min_width must be 7..128");
        if (minCoils < 0 || minCoils > 20000)
            errors.add("min_coils must be 0..20000");
        fluidInput.ifPresent(f -> {
            if (ResourceLocation.tryParse(f.fluid()) == null) errors.add("fluid_input.fluid is not a valid id");
            if (f.amount() <= 0 || f.amount() > 64000) errors.add("fluid_input.amount must be 1..64000"); var frl=ResourceLocation.tryParse(f.fluid()); if(frl!=null&&!BuiltInRegistries.FLUID.containsKey(frl))errors.add("fluid_input.fluid not found: "+f.fluid());
        });
        temperature.ifPresent(t -> {
            if (!Double.isFinite(t) || t < 0) errors.add("temperature must be a finite non-negative number");
        });
        pressure.ifPresent(p -> {
            if (!Double.isFinite(p) || p < ProcessingLogic.MIN_PRESSURE_BAR
                    || p > ProcessingLogic.MAX_PRESSURE_BAR)
                errors.add("pressure must be 20..100 bar");
        });
        waste.ifPresent(w -> {
            if (ResourceLocation.tryParse(w.id()) == null) errors.add("waste.id is not a valid id");
            if (w.count() <= 0 || w.count() > 128) errors.add("waste.count must be 1..128");
            var wrl = ResourceLocation.tryParse(w.id());
            if (wrl != null && !BuiltInRegistries.ITEM.containsKey(wrl))
                errors.add("waste.id not found: " + w.id());
        });
        return errors;
    }
    /** Fixed chamber pressure this recipe needs (bar), 20..100.
     *  Supplied only by steam: 100 mB steam = 1 bar, and the fixed
     *  steam total consumed is this pressure * 100 mB. */
    public double requiredPressure() {
        return ProcessingLogic.clampPressureBar(
            pressure.orElse(ProcessingLogic.MIN_PRESSURE_BAR));
    }
    /** Exact steam consumed over one full run: 100 mB steam = 1 bar,
     *  so the tank must hold this much to start and it is drained
     *  spread over the recipe duration. */
    public long steamTotalMb() { return Math.round(requiredPressure() * 100.0); }
    /** Legacy accessor: old code/JEI meant ring width. */
    public int minRing() { return minWidth; }
    public boolean gatesMet(int width, int coils) {
        return ProcessingLogic.recipeAllows(width, coils, minWidth, minCoils);
    }
    /** Coolant for one full run at the minimum ring, base rate and
     *  full speed, in milli-mB (rates are mB/s, so 50 mB/s can give
     *  half-mB totals). A bigger ring drains faster and heat
     *  slowdown changes the running time - JEI labels this
     *  "min ring". */
    public long coolantMilliMbAtMinRing() { return coolantMilliMbAtMinSize(); }
    public long coolantMilliMbAtMinSize() {
        double speed = com.arzh.atomicforge.multiblock.FreeSizeLogic.speed(minCoils);
        return (long) CoolingLogic.defaultRateMbPerSecAtSpeed(speed) * durationTicks * 50L;
    }
    public long totalEnergy() { return (long)energyPerTick * durationTicks; }
    /** Pure output-fit check across the two output slots. */
    public static boolean outputFits(String[] slotItems, int[] slotCounts,
            int slotLimit, String outItem, int outCount) {
        int remaining = outCount;
        for (int i = 0; i < slotItems.length; i++) {
            if (slotItems[i] == null || slotItems[i].isEmpty())
                remaining -= Math.min(remaining, slotLimit);
            else if (slotItems[i].equals(outItem))
                remaining -= Math.min(remaining, slotLimit - slotCounts[i]);
            if (remaining <= 0) return true;
        }
        return remaining <= 0;
    }
    // Recipe interface: machine-only, selected explicitly in the GUI/JEI.
    @Override public boolean matches(RecipeInput input, Level level) { return false; }
    @Override public ItemStack assemble(RecipeInput input, HolderLookup.Provider p) {
        return output.stack();
    }
    @Override public boolean canCraftInDimensions(int w, int h) { return false; }
    @Override public ItemStack getResultItem(HolderLookup.Provider p) { return output.stack(); }
    @Override public ItemStack getToastSymbol() {
        return new ItemStack(ModRegistries.CONTROLLER_ITEM.get());
    }
    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, input.ingredient());
    }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() {
        return ModRegistries.TRANSMUTATION_SERIALIZER.get();
    }
    @Override public RecipeType<?> getType() { return ModRegistries.TRANSMUTATION_TYPE.get(); }
    @Override public String getGroup() { return category.name().toLowerCase(Locale.ROOT); }
    private static TransmutationRecipe create(Category category, InputSpec input,
            OutputSpec output, int fe, int ticks, int minWidth, int minCoils,
            int legacyMinRing, Optional<FluidSpec> fluid,
            Optional<Double> temp, Optional<Double> pressure,
            Optional<OutputSpec> waste, boolean enabled) {
        if (minWidth == 0 && legacyMinRing != 0) {
            int[] g = com.arzh.atomicforge.multiblock.FreeSizeLogic.legacyGates(legacyMinRing);
            minWidth = g[0];
            if (minCoils < 0) minCoils = g[1];
        }
        if (minCoils < 0) minCoils = 0;
        return new TransmutationRecipe(category, input, output, fe, ticks,
            minWidth, minCoils, fluid, temp, pressure, waste, enabled);
    }
    public static class Serializer implements RecipeSerializer<TransmutationRecipe> {
        private static final MapCodec<TransmutationRecipe> CODEC =
            // Core fields are optional-with-sentinel on purpose: a
            // missing/mangled field reaches validate() and disables
            // just this recipe instead of failing the whole reload.
            RecordCodecBuilder.mapCodec(i -> i.group(
                Category.CODEC.optionalFieldOf("category", Category.FICTIONAL)
                    .forGetter(TransmutationRecipe::category),
                InputSpec.CODEC.optionalFieldOf("input",
                        new InputSpec(Optional.empty(), Optional.empty(), 0))
                    .forGetter(TransmutationRecipe::input),
                OutputSpec.CODEC.optionalFieldOf("output", new OutputSpec("", 0))
                    .forGetter(TransmutationRecipe::output),
                Codec.INT.optionalFieldOf("energy_per_tick", 0)
                    .forGetter(TransmutationRecipe::energyPerTick),
                Codec.INT.optionalFieldOf("duration_ticks", 0)
                    .forGetter(TransmutationRecipe::durationTicks),
                Codec.INT.optionalFieldOf("min_width", 0)
                    .forGetter(TransmutationRecipe::minWidth),
                Codec.INT.optionalFieldOf("min_coils", -1)
                    .forGetter(TransmutationRecipe::minCoils),
                Codec.INT.optionalFieldOf("min_ring", 0)
                    .forGetter(r -> 0),
                FluidSpec.CODEC.optionalFieldOf("fluid_input").forGetter(TransmutationRecipe::fluidInput),
                Codec.DOUBLE.optionalFieldOf("temperature").forGetter(TransmutationRecipe::temperature),
                Codec.DOUBLE.optionalFieldOf("pressure").forGetter(TransmutationRecipe::pressure),
                OutputSpec.CODEC.optionalFieldOf("waste").forGetter(TransmutationRecipe::waste),
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(TransmutationRecipe::enabled)
            ).apply(i, TransmutationRecipe::create));
        private static final StreamCodec<RegistryFriendlyByteBuf, TransmutationRecipe> STREAM =
            StreamCodec.of(Serializer::write, Serializer::read);
        @Override public MapCodec<TransmutationRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, TransmutationRecipe> streamCodec() {
            return STREAM;
        }
        private static void write(RegistryFriendlyByteBuf buf, TransmutationRecipe r) {
            buf.writeEnum(r.category());
            buf.writeBoolean(r.input().tag().isPresent());
            r.input().tag().ifPresent(buf::writeUtf);
            buf.writeBoolean(r.input().item().isPresent());
            r.input().item().ifPresent(buf::writeUtf);
            buf.writeVarInt(r.input().count());
            buf.writeUtf(r.output().id()); buf.writeVarInt(r.output().count());
            buf.writeVarInt(r.energyPerTick()); buf.writeVarInt(r.durationTicks());
            buf.writeVarInt(r.minWidth()); buf.writeVarInt(r.minCoils());
            buf.writeBoolean(r.fluidInput().isPresent());
            r.fluidInput().ifPresent(f -> { buf.writeUtf(f.fluid()); buf.writeVarInt(f.amount()); });
            buf.writeBoolean(r.temperature().isPresent());
            r.temperature().ifPresent(buf::writeDouble);
            buf.writeBoolean(r.pressure().isPresent());
            r.pressure().ifPresent(buf::writeDouble);
            buf.writeBoolean(r.waste().isPresent());
            r.waste().ifPresent(w -> { buf.writeUtf(w.id()); buf.writeVarInt(w.count()); });
            buf.writeBoolean(r.enabled());
        }
        private static TransmutationRecipe read(RegistryFriendlyByteBuf buf) {
            Category category = buf.readEnum(Category.class);
            Optional<String> tag = buf.readBoolean() ? Optional.of(buf.readUtf()) : Optional.empty();
            Optional<String> item = buf.readBoolean() ? Optional.of(buf.readUtf()) : Optional.empty();
            InputSpec input = new InputSpec(tag, item, buf.readVarInt());
            OutputSpec output = new OutputSpec(buf.readUtf(), buf.readVarInt());
            int fe = buf.readVarInt(), ticks = buf.readVarInt(), minW = buf.readVarInt(), minC = buf.readVarInt();
            Optional<FluidSpec> fluid = buf.readBoolean()
                ? Optional.of(new FluidSpec(buf.readUtf(), buf.readVarInt())) : Optional.empty();
            Optional<Double> temp = buf.readBoolean() ? Optional.of(buf.readDouble()) : Optional.empty();
            Optional<Double> pressure = buf.readBoolean() ? Optional.of(buf.readDouble()) : Optional.empty();
            Optional<OutputSpec> waste = buf.readBoolean()
                ? Optional.of(new OutputSpec(buf.readUtf(), buf.readVarInt())) : Optional.empty();
            return new TransmutationRecipe(category, input, output, fe, ticks, minW, minC,
                fluid, temp, pressure, waste, buf.readBoolean());
        }
    }
}
