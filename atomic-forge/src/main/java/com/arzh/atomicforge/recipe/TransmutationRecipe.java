package com.arzh.atomicforge.recipe;
import com.arzh.atomicforge.registry.ModRegistries;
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
/**
 * Data-driven transmutation recipe (Phase 5). Datapack JSON type
 * {@code atomicforge:transmutation}; see README for the schema.
 * Outputs are always fixed quantities. Pressure is the fixed chamber pressure (bar, min 20) enforced
 * before a recipe starts; waste, when defined, is a fixed output. No waste quantities are invented by default recipes.
 */
public record TransmutationRecipe(Category category, InputSpec input,
        OutputSpec output, int energyPerTick, int durationTicks, int minRing,
        Optional<FluidSpec> fluidInput, Optional<Double> temperature,
        Optional<Double> pressure, Optional<OutputSpec> waste, boolean enabled)
        implements Recipe<RecipeInput> {
    /** Invalid datapack recipes fail loading with a readable error. */
    public TransmutationRecipe {
        List<String> errors = validateFields(input, output, energyPerTick,
            durationTicks, minRing, fluidInput, temperature, pressure, waste);
        if (!errors.isEmpty())
            throw new IllegalArgumentException(
                "Invalid atomicforge:transmutation recipe: "
                + String.join("; ", errors));
    }
    public enum Category {
        STRUCTURAL, CHEMICAL, NUCLEAR, FICTIONAL;
        public static final Codec<Category> CODEC = Codec.STRING.comapFlatMap(
            s -> {
                try { return DataResult.success(valueOf(s.toUpperCase(Locale.ROOT))); }
                catch (IllegalArgumentException e) {
                    return DataResult.error(() -> "Unknown transmutation category '"
                        + s + "' (expected structural, chemical, nuclear or fictional)");
                }
            }, c -> c.name().toLowerCase(Locale.ROOT));
    }
    /** Exactly one of tag / item, plus a fixed count. */
    public record InputSpec(Optional<String> tag, Optional<String> item, int count) {
        public static final Codec<InputSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("tag").forGetter(InputSpec::tag),
            Codec.STRING.optionalFieldOf("item").forGetter(InputSpec::item),
            Codec.INT.fieldOf("count").forGetter(InputSpec::count)
        ).apply(i, InputSpec::new));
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
                    .forEach(h -> out.add(new ItemStack(h.value(), count)));
            } else if (item.isPresent()) {
                Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item.get()));
                if (it != Items.AIR) out.add(new ItemStack(it, count));
            }
            return out;
        }
        public Ingredient ingredient() {
            if (tag.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(tag.get());
                if (id != null) return Ingredient.of(TagKey.create(Registries.ITEM, id));
            }
            if (item.isPresent()) {
                Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item.get()));
                if (it != Items.AIR) return Ingredient.of(it);
            }
            return Ingredient.EMPTY;
        }
    }
    public record OutputSpec(String id, int count) {
        public static final Codec<OutputSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(OutputSpec::id),
            Codec.INT.fieldOf("count").forGetter(OutputSpec::count)
        ).apply(i, OutputSpec::new));
        public ItemStack stack() {
            Item it = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            return it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it, count);
        }
    }
    public record FluidSpec(String fluid, int amount) {
        public static final Codec<FluidSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("fluid").forGetter(FluidSpec::fluid),
            Codec.INT.fieldOf("amount").forGetter(FluidSpec::amount)
        ).apply(i, FluidSpec::new));
        public Fluid fluidType() {
            return BuiltInRegistries.FLUID.get(ResourceLocation.parse(fluid));
        }
    }
    /** Readable validation errors; empty means the definition is sane.
     *  The serializer rejects invalid datapack recipes with these messages. */
    public List<String> validate() {
        return validateFields(input, output, energyPerTick, durationTicks,
            minRing, fluidInput, temperature, pressure, waste);
    }
    private static List<String> validateFields(InputSpec input, OutputSpec output,
            int energyPerTick, int durationTicks, int minRing,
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
        if (minRing != 7 && minRing != 11 && minRing != 16)
            errors.add("min_ring must be 7, 11 or 16");
        fluidInput.ifPresent(f -> {
            if (ResourceLocation.tryParse(f.fluid()) == null) errors.add("fluid_input.fluid is not a valid id");
            if (f.amount() <= 0 || f.amount() > 64000) errors.add("fluid_input.amount must be 1..64000"); var frl=ResourceLocation.tryParse(f.fluid()); if(frl!=null&&!BuiltInRegistries.FLUID.containsKey(frl))errors.add("fluid_input.fluid not found: "+f.fluid());
        });
        temperature.ifPresent(t -> {
            if (!Double.isFinite(t) || t < 0) errors.add("temperature must be a finite non-negative number");
        });
        pressure.ifPresent(p -> {
            if (!Double.isFinite(p) || p < 20 || p > 250) errors.add("pressure must be 20..250 bar");
        });
        waste.ifPresent(w -> {
            if (ResourceLocation.tryParse(w.id()) == null) errors.add("waste.id is not a valid id");
            if (w.count() <= 0 || w.count() > 128) errors.add("waste.count must be 1..128");
        });
        return errors;
    }
    /** Fixed chamber pressure this recipe needs (bar), minimum 20. */
    public double requiredPressure() { return Math.max(20.0, pressure.orElse(20.0)); }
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
    public static class Serializer implements RecipeSerializer<TransmutationRecipe> {
        private static final MapCodec<TransmutationRecipe> CODEC =
            RecordCodecBuilder.mapCodec(i -> i.group(
                Category.CODEC.fieldOf("category").forGetter(TransmutationRecipe::category),
                InputSpec.CODEC.fieldOf("input").forGetter(TransmutationRecipe::input),
                OutputSpec.CODEC.fieldOf("output").forGetter(TransmutationRecipe::output),
                Codec.INT.fieldOf("energy_per_tick").forGetter(TransmutationRecipe::energyPerTick),
                Codec.INT.fieldOf("duration_ticks").forGetter(TransmutationRecipe::durationTicks),
                Codec.INT.fieldOf("min_ring").forGetter(TransmutationRecipe::minRing),
                FluidSpec.CODEC.optionalFieldOf("fluid_input").forGetter(TransmutationRecipe::fluidInput),
                Codec.DOUBLE.optionalFieldOf("temperature").forGetter(TransmutationRecipe::temperature),
                Codec.DOUBLE.optionalFieldOf("pressure").forGetter(TransmutationRecipe::pressure),
                OutputSpec.CODEC.optionalFieldOf("waste").forGetter(TransmutationRecipe::waste),
                Codec.BOOL.optionalFieldOf("enabled", true).forGetter(TransmutationRecipe::enabled)
            ).apply(i, TransmutationRecipe::new));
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
            buf.writeVarInt(r.minRing());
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
            int fe = buf.readVarInt(), ticks = buf.readVarInt(), ring = buf.readVarInt();
            Optional<FluidSpec> fluid = buf.readBoolean()
                ? Optional.of(new FluidSpec(buf.readUtf(), buf.readVarInt())) : Optional.empty();
            Optional<Double> temp = buf.readBoolean() ? Optional.of(buf.readDouble()) : Optional.empty();
            Optional<Double> pressure = buf.readBoolean() ? Optional.of(buf.readDouble()) : Optional.empty();
            Optional<OutputSpec> waste = buf.readBoolean()
                ? Optional.of(new OutputSpec(buf.readUtf(), buf.readVarInt())) : Optional.empty();
            return new TransmutationRecipe(category, input, output, fe, ticks, ring,
                fluid, temp, pressure, waste, buf.readBoolean());
        }
    }
}
