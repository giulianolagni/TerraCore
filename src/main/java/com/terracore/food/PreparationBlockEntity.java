package com.terracore.food;

import com.terracore.config.ServerConfig;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Ingredientes, recipientes e andamento de um preparo. */
public abstract class PreparationBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    static final int INGREDIENTS = 4;
    /** Tigelas, garrafas ou potes em que o preparo é servido. */
    public static final int CONTAINER_SLOT = INGREDIENTS;
    public static final int OUTPUT_SLOT = INGREDIENTS + 1;
    static final int SIZE = INGREDIENTS + 2;

    static final int DATA_PROGRESS = 0;
    static final int DATA_STATUS = 1;
    static final int DATA_CONTAINER = 2;
    static final int DATA_COUNT = 3;
    /** O menu só envia números pequenos, e uma fermentação dura dias. */
    static final int FULL_PROGRESS = 1000;

    protected static final int INTERVAL_TICKS = 10;
    private static final int FRESHNESS_INTERVAL_TICKS = 200;
    private static final long UNKNOWN = -1;

    private static final int[] INPUT_SLOTS = IntStream.range(0, OUTPUT_SLOT).toArray();
    private static final int[] OUTPUT_SLOTS = {OUTPUT_SLOT};

    private final Set<PreparationMethod> methods;
    private final RecipeManager.CachedCheck<PreparationRecipe.Input, PreparationRecipe> recipes =
            RecipeManager.createCheck(KitchenContent.PREPARATION.get());
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int progress;
    private int total;
    private long lastUpdate = UNKNOWN;
    /** Receita a que o andamento se refere. É nula logo depois de carregar, quando os ingredientes ainda são os mesmos. */
    private @Nullable ResourceKey<Recipe<?>> current;
    private PreparationStatus status = PreparationStatus.EMPTY;
    private ItemStack wantedContainer = ItemStack.EMPTY;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> PreparationBlockEntity.this.total == 0 ? 0
                        : (int) ((long) PreparationBlockEntity.this.progress * FULL_PROGRESS / PreparationBlockEntity.this.total);
                case DATA_STATUS -> PreparationBlockEntity.this.status.ordinal();
                case DATA_CONTAINER -> BuiltInRegistries.ITEM.getId(PreparationBlockEntity.this.wantedContainer.getItem());
                default -> 0;
            };
        }

        /** Só o cliente recebe os valores, e a cópia dele não é esta. */
        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected PreparationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Set<PreparationMethod> methods) {
        super(type, pos, state);
        this.methods = methods;
    }

    /** Tempo de trabalho desde a última atualização. */
    protected abstract long workedTicks(long elapsed);

    /** Se o lugar permite o método agora: o que falta, ou {@link PreparationStatus#WORKING}. */
    protected abstract PreparationStatus conditionsFor(PreparationMethod method, ServerLevel level, BlockPos pos);

    public final PreparationStatus status() {
        return this.status;
    }

    /** O recipiente que falta quando o estado é {@link PreparationStatus#NEEDS_CONTAINER}. */
    public final ItemStack wantedContainer() {
        return this.wantedContainer;
    }

    /** O preparo em andamento, ou nulo se ele está parado. */
    public final @Nullable Process process() {
        return this.status != PreparationStatus.WORKING || this.total == 0 ? null
                : new Process((double) this.progress / this.total, this.ticksFor(this.total - this.progress));
    }

    /** Tempo de jogo que este trabalho leva com o ritmo da config. */
    protected long ticksFor(int work) {
        return work;
    }

    final void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        long now = level.getGameTime();
        if (now % INTERVAL_TICKS != 0) {
            return;
        }
        long elapsed = this.lastUpdate == UNKNOWN ? INTERVAL_TICKS : Math.max(0, now - this.lastUpdate);
        this.lastUpdate = now;
        boolean enabled = ServerConfig.INSTANCE.food.isEnabled();
        if (enabled) {
            // O preparo vem antes: o que ficou pronto com o chunk descarregado não chegou a estragar cru.
            this.advance(level, this.workedTicks(elapsed));
            if (now % FRESHNESS_INTERVAL_TICKS == 0) {
                FoodStorage.refresh(this, FoodStorage.placeAt(level, pos), SpoilageClock.now(level));
            }
        }
        boolean working = enabled && this.status == PreparationStatus.WORKING;
        if (state.getValue(PreparationBlock.WORKING) != working) {
            level.setBlockAndUpdate(pos, state.setValue(PreparationBlock.WORKING, working));
        }
    }

    /** Passa o tempo do preparo e serve o que ficar pronto. Os testes também o usam, para não esperar dias. */
    public final void advance(ServerLevel level, long ticks) {
        long left = ticks;
        while (true) {
            PreparationRecipe.Input input = new PreparationRecipe.Input(this.methods, this.items.subList(0, INGREDIENTS));
            Optional<RecipeHolder<PreparationRecipe>> found = input.isEmpty() ? Optional.empty() : this.recipes.getRecipeFor(input, level);
            if (found.isEmpty()) {
                this.status = input.isEmpty() ? PreparationStatus.EMPTY : PreparationStatus.NO_RECIPE;
                this.progress = 0;
                this.total = 0;
                this.current = null;
                return;
            }
            PreparationRecipe recipe = found.get().value();
            if (this.current != null && this.current != found.get().id()) {
                this.progress = 0;
            }
            this.current = found.get().id();
            this.total = recipe.time();
            this.status = this.check(recipe, level);
            if (this.status != PreparationStatus.WORKING || left <= 0) {
                return;
            }
            this.setChanged();
            int needed = Math.max(0, recipe.time() - this.progress);
            if (left < needed) {
                this.progress += (int) left;
                return;
            }
            left -= needed;
            this.progress = 0;
            this.serve(level, recipe, input);
        }
    }

    private PreparationStatus check(PreparationRecipe recipe, ServerLevel level) {
        ItemStack containers = this.items.get(CONTAINER_SLOT);
        if (!recipe.container().test(containers) || containers.getCount() < recipe.result().count()) {
            this.wantedContainer = recipe.container().items().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
            return PreparationStatus.NEEDS_CONTAINER;
        }
        PreparationStatus conditions = this.conditionsFor(recipe.method(), level, this.worldPosition);
        if (conditions != PreparationStatus.WORKING) {
            return conditions;
        }
        ItemStack served = this.items.get(OUTPUT_SLOT);
        ItemStack result = recipe.result().create();
        boolean fits = served.isEmpty() || served.getCount() + result.getCount() <= served.getMaxStackSize()
                && (FoodStacks.isSameFood(served, result) || ItemStack.isSameItemSameComponents(served, result));
        return fits ? PreparationStatus.WORKING : PreparationStatus.OUTPUT_FULL;
    }

    private void serve(ServerLevel level, PreparationRecipe recipe, PreparationRecipe.Input input) {
        int @Nullable [] portions = recipe.portions(input);
        if (portions == null) {
            return;
        }
        this.items.get(CONTAINER_SLOT).shrink(recipe.result().count());
        for (int slot = 0; slot < INGREDIENTS; slot++) {
            ItemStack ingredient = this.items.get(slot);
            @Nullable ItemStackTemplate remainder = portions[slot] == 0 ? null : ingredient.getCraftingRemainder();
            ingredient.shrink(portions[slot]);
            for (int i = 0; remainder != null && i < portions[slot]; i++) {
                this.giveBack(level, remainder.create());
            }
        }
        ItemStack result = recipe.assemble(input);
        ItemStack served = this.items.get(OUTPUT_SLOT);
        long now = SpoilageClock.now(level);
        if (FoodStacks.isPerishable(result)) {
            FoodStacks.setRate(result, FoodStorage.placeAt(level, this.worldPosition).rateOf(result), now);
        }
        if (served.isEmpty()) {
            this.items.set(OUTPUT_SLOT, result);
        } else {
            if (FoodStacks.isPerishable(served)) {
                FoodStacks.equalize(served, result, now);
            }
            served.grow(result.getCount());
        }
        this.setChanged();
    }

    /** A garrafa que sobra do mel serve para o próximo preparo. */
    private void giveBack(ServerLevel level, ItemStack remainder) {
        ItemStack containers = this.items.get(CONTAINER_SLOT);
        if (containers.isEmpty() && remainder.is(FoodTags.SERVING_CONTAINERS)) {
            this.items.set(CONTAINER_SLOT, remainder);
        } else if (ItemStack.isSameItemSameComponents(containers, remainder) && containers.getCount() < containers.getMaxStackSize()) {
            containers.grow(1);
        } else {
            Containers.dropItemStack(level, this.worldPosition.getX(), this.worldPosition.getY() + 1, this.worldPosition.getZ(), remainder);
        }
    }

    /** O que cada espaço aceita, no menu e nos funis. */
    static boolean accepts(int slot, ItemStack stack) {
        return slot != OUTPUT_SLOT && stack.is(FoodTags.SERVING_CONTAINERS) == (slot == CONTAINER_SLOT);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return accepts(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUTPUT_SLOTS : INPUT_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return accepts(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == OUTPUT_SLOT;
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new PreparationMenu(containerId, inventory, this, this.data);
    }

    @Override
    protected Component getDefaultName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.progress = input.getIntOr("progress", 0);
        this.lastUpdate = input.getLongOr("last_update", UNKNOWN);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt("progress", this.progress);
        output.putLong("last_update", this.lastUpdate);
    }
}
