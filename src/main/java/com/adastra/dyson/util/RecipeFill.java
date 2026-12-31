package com.adastra.dyson.util;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.blockentity.MachineBlockEntity;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.SlotFillPayload;
import com.adastra.dyson.recipe.CrushingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared recipe-fill logic for the optional JEI / EMI integrations.
 *
 * <p>Machine recipes (frame cutter, lava furnace, fluid transposer, electrolyzer) fill the single
 * input slot of the matching machine screen; multiblock assembler recipes (frame assembler, solar
 * sail assembler) fill the 27 slots of an open item input hatch / orbital docking port.</p>
 */
public final class RecipeFill {
    public static final String FRAME_CUTTER = "frame_cutter";
    public static final String LAVA_FURNACE = "lava_furnace";
    public static final String FLUID_TRANSPOSER = "fluid_transposer";
    public static final String ELECTROLYZER = "electrolyzer";
    public static final String FRAME_ASSEMBLER = "frame_assembler";
    public static final String SAIL_ASSEMBLER = "sail_assembler";
    /** Crusher recipes are the data-driven {@code ad_astra_dyson:crushing} recipes (same as the hammer). */
    public static final String CRUSHER = "crusher";

    private RecipeFill() {
    }

    /** Recipe list for a recipe id, or {@code null} for an unknown id. */
    @Nullable
    public static List<IntegrationContent.MachineProcess> recipes(String recipeId) {
        if (recipeId == null) {
            return null;
        }
        return switch (recipeId) {
            case FRAME_CUTTER -> IntegrationContent.frameCutterRecipes();
            case LAVA_FURNACE -> IntegrationContent.lavaFurnaceRecipes();
            case FLUID_TRANSPOSER -> IntegrationContent.fluidTransposerRecipes();
            case ELECTROLYZER -> IntegrationContent.electrolyzerRecipes();
            case FRAME_ASSEMBLER -> IntegrationContent.frameAssemblerRecipes();
            case SAIL_ASSEMBLER -> IntegrationContent.sailAssemblerRecipes();
            default -> null;
        };
    }

    public static int indexOf(String recipeId, IntegrationContent.MachineProcess recipe) {
        List<IntegrationContent.MachineProcess> list = recipes(recipeId);
        if (list == null || recipe == null) {
            return -1;
        }
        for (int i = 0; i < list.size(); i++) {
            if (sameProcess(list.get(i), recipe)) {
                return i;
            }
        }
        return -1;
    }

    /** Content comparison: the recipe tables are rebuilt on each call, so ItemStack identity differs. */
    private static boolean sameProcess(IntegrationContent.MachineProcess a, IntegrationContent.MachineProcess b) {
        return sameItems(a.itemInputs(), b.itemInputs())
                && sameItems(a.itemOutputs(), b.itemOutputs())
                && sameFluids(a.fluidInputs(), b.fluidInputs())
                && sameFluids(a.fluidOutputs(), b.fluidOutputs());
    }

    private static boolean sameItems(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).is(b.get(i).getItem()) || a.get(i).getCount() != b.get(i).getCount()) {
                return false;
            }
        }
        return true;
    }

    private static boolean sameFluids(List<net.neoforged.neoforge.fluids.FluidStack> a,
                                      List<net.neoforged.neoforge.fluids.FluidStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).is(b.get(i).getFluid()) || a.get(i).getAmount() != b.get(i).getAmount()) {
                return false;
            }
        }
        return true;
    }

    /** Machine kind that runs this recipe id, or {@code null} for hatch (assembler) recipes. */
    @Nullable
    public static MachineBlock.Kind machineKind(String recipeId) {
        if (recipeId == null) {
            return null;
        }
        return switch (recipeId) {
            case FRAME_CUTTER -> MachineBlock.Kind.FRAME_CUTTER;
            case LAVA_FURNACE -> MachineBlock.Kind.LAVA_FURNACE;
            case FLUID_TRANSPOSER -> MachineBlock.Kind.FLUID_TRANSPOSER;
            case ELECTROLYZER -> MachineBlock.Kind.ELECTROLYZER;
            case CRUSHER -> MachineBlock.Kind.CRUSHER;
            default -> null;
        };
    }

    /** True for recipes fed through item input hatches of a multiblock controller. */
    public static boolean isHatchRecipe(String recipeId) {
        return FRAME_ASSEMBLER.equals(recipeId) || SAIL_ASSEMBLER.equals(recipeId);
    }

    /** True if the hatch kind accepts item insertion and can therefore be filled. */
    public static boolean isFillableHatch(HatchKind kind) {
        return kind == HatchKind.ITEM_INPUT || kind == HatchKind.ORBITAL_DOCKING_PORT;
    }

    /** All crushing recipes in a stable order (sorted by recipe id) so client and server indices match. */
    public static List<RecipeHolder<CraftingRecipe>> sortedCrushingHolders(RecipeManager manager) {
        List<RecipeHolder<CraftingRecipe>> list = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (holder.value() instanceof CrushingRecipe) {
                list.add(holder);
            }
        }
        list.sort(Comparator.comparing(holder -> holder.id().toString()));
        return list;
    }

    /** Index of a crushing recipe in {@link #sortedCrushingHolders}, or -1 if not found. */
    public static int crushingIndex(Level level, CrushingRecipe recipe) {
        if (level == null || recipe == null) {
            return -1;
        }
        List<RecipeHolder<CraftingRecipe>> holders = sortedCrushingHolders(level.getRecipeManager());
        for (int i = 0; i < holders.size(); i++) {
            if (holders.get(i).value() == recipe) {
                return i;
            }
        }
        return -1;
    }

    /** True if the player's inventory holds at least one item matching the ingredient. */
    public static boolean canSupply(Player player, Ingredient ingredient) {
        if (player == null || ingredient == null) {
            return false;
        }
        for (ItemStack stack : pool(player)) {
            if (stack != null && !stack.isEmpty() && ingredient.test(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Display name of the first ingredient item, used in "missing ingredient" tooltips. */
    public static String ingredientName(Ingredient ingredient) {
        if (ingredient == null) {
            return "";
        }
        ItemStack[] items = ingredient.getItems();
        return items.length == 0 ? "" : items[0].getHoverName().getString();
    }

    /** Player inventory slots (main + hotbar + offhand) as a flat pool of stack references. */
    public static List<ItemStack> pool(Player player) {
        List<ItemStack> pool = new ArrayList<>();
        pool.addAll(player.getInventory().items);
        pool.addAll(player.getInventory().offhand);
        return pool;
    }

    /** Number of complete recipe sets the player's inventory can supply (0 if not enough). */
    public static int availableSets(Player player, List<ItemStack> inputs) {
        return player == null ? 0 : availableSets(pool(player), inputs);
    }

    public static int availableSets(List<ItemStack> pool, List<ItemStack> inputs) {
        if (pool == null || inputs.isEmpty()) {
            return 0;
        }
        Map<Item, Integer> perSet = requiredPerSet(inputs);
        int sets = Integer.MAX_VALUE;
        for (Map.Entry<Item, Integer> entry : perSet.entrySet()) {
            int have = countItem(pool, entry.getKey());
            sets = Math.min(sets, have / entry.getValue());
        }
        return sets == Integer.MAX_VALUE ? 0 : sets;
    }

    /** Display name of the first missing ingredient, or an empty string if nothing is missing. */
    public static String missingName(Player player, List<ItemStack> inputs) {
        return player == null ? "" : missingName(pool(player), inputs);
    }

    public static String missingName(List<ItemStack> pool, List<ItemStack> inputs) {
        if (pool == null || inputs.isEmpty()) {
            return "";
        }
        for (Map.Entry<Item, Integer> entry : requiredPerSet(inputs).entrySet()) {
            if (countItem(pool, entry.getKey()) < entry.getValue()) {
                return new ItemStack(entry.getKey()).getHoverName().getString();
            }
        }
        return "";
    }

    private static Map<Item, Integer> requiredPerSet(List<ItemStack> inputs) {
        Map<Item, Integer> perSet = new LinkedHashMap<>();
        for (ItemStack stack : inputs) {
            if (!stack.isEmpty()) {
                perSet.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return perSet;
    }

    private static int countItem(List<ItemStack> pool, Item item) {
        int count = 0;
        for (ItemStack stack : pool) {
            if (stack != null && !stack.isEmpty() && stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /**
     * Moves the recipe's item inputs from {@code pool} into the allowed slots of {@code handler}.
     * One recipe set is moved, or as many complete sets as fit when {@code maxTransfer} is true.
     */
    public static boolean fill(List<ItemStack> pool, ItemStackHandler handler, int[] slots,
                               List<ItemStack> inputs, boolean maxTransfer) {
        if (pool == null || handler == null || slots.length == 0 || inputs.isEmpty()) {
            return false;
        }
        int available = availableSets(pool, inputs);
        if (available <= 0) {
            return false;
        }
        int want = maxTransfer ? Math.min(available, 512) : 1;
        int sets = 0;
        for (int candidate = want; candidate >= 1; candidate--) {
            if (fits(handler, slots, inputs, candidate)) {
                sets = candidate;
                break;
            }
        }
        if (sets <= 0) {
            return false;
        }
        for (ItemStack req : inputs) {
            takeFromPool(pool, req.getItem(), req.getCount() * sets);
        }
        for (ItemStack req : inputs) {
            ItemStack remaining = insertInto(handler, slots, new ItemStack(req.getItem(), req.getCount() * sets));
            if (!remaining.isEmpty()) {
                // Capacity was verified by fits(); this is only a safety net to never void items.
                ItemHandlerHelper.insertItem(handler, remaining, false);
            }
        }
        return true;
    }

    /**
     * Server-side entry point: validates the open container and moves the recipe's item inputs from
     * the player inventory into the machine input slot / hatch slots.
     */
    public static boolean apply(ServerPlayer player, BlockPos pos, String recipeId, int recipeIndex,
                                boolean maxTransfer) {
        if (CRUSHER.equals(recipeId)) {
            return applyCrusher(player, pos, recipeIndex, maxTransfer);
        }
        List<IntegrationContent.MachineProcess> list = recipes(recipeId);
        if (list == null || recipeIndex < 0 || recipeIndex >= list.size()) {
            return false;
        }
        List<ItemStack> inputs = list.get(recipeIndex).itemInputs();
        if (inputs.isEmpty()) {
            return false;
        }
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
            return false;
        }
        AbstractContainerMenu menu = player.containerMenu;
        ItemStackHandler handler;
        int[] slots;
        MachineBlock.Kind machineKind = machineKind(recipeId);
        if (machineKind != null) {
            if (!(menu instanceof MachineMenu machineMenu) || !machineMenu.pos().equals(pos)
                    || machineMenu.kind() != machineKind || !machineMenu.stillValid(player)) {
                return false;
            }
            if (!(player.level().getBlockEntity(pos) instanceof MachineBlockEntity be)) {
                return false;
            }
            Slot inputSlot = machineMenu.getSlot(0);
            for (ItemStack req : inputs) {
                if (!inputSlot.mayPlace(req)) {
                    return false;
                }
            }
            handler = be.items();
            slots = new int[]{0};
        } else if (isHatchRecipe(recipeId)) {
            if (!(menu instanceof HatchMenu hatchMenu) || !hatchMenu.pos().equals(pos)
                    || !hatchMenu.stillValid(player) || !isFillableHatch(hatchMenu.kind())) {
                return false;
            }
            if (!(player.level().getBlockEntity(pos) instanceof HatchBlockEntity be)) {
                return false;
            }
            handler = be.items();
            slots = new int[HatchBlockEntity.ITEM_SLOTS];
            for (int i = 0; i < slots.length; i++) {
                slots[i] = i;
            }
        } else {
            return false;
        }

        boolean filled = fill(pool(player), handler, slots, inputs, maxTransfer);
        if (filled) {
            player.getInventory().setChanged();
            menu.broadcastChanges();
        }
        return filled;
    }

    /** Crusher fill: moves one item type matching the crushing recipe ingredient into machine input slot 0. */
    private static boolean applyCrusher(ServerPlayer player, BlockPos pos, int recipeIndex, boolean maxTransfer) {
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
            return false;
        }
        if (!(player.containerMenu instanceof MachineMenu menu) || !menu.pos().equals(pos)
                || menu.kind() != MachineBlock.Kind.CRUSHER || !menu.stillValid(player)) {
            return false;
        }
        if (!(player.level().getBlockEntity(pos) instanceof MachineBlockEntity be)) {
            return false;
        }
        List<RecipeHolder<CraftingRecipe>> holders = sortedCrushingHolders(player.level().getRecipeManager());
        if (recipeIndex < 0 || recipeIndex >= holders.size()
                || !(holders.get(recipeIndex).value() instanceof CrushingRecipe recipe)) {
            return false;
        }
        Ingredient ingredient = recipe.ingredient();
        ItemStack existing = be.items().getStackInSlot(0);
        Item item = null;
        if (!existing.isEmpty()) {
            if (!ingredient.test(existing)) {
                return false;
            }
            item = existing.getItem();
        } else {
            for (ItemStack stack : pool(player)) {
                if (stack != null && !stack.isEmpty() && ingredient.test(stack)) {
                    item = stack.getItem();
                    break;
                }
            }
        }
        if (item == null || !menu.getSlot(0).mayPlace(new ItemStack(item))) {
            return false;
        }
        boolean filled = fill(pool(player), be.items(), new int[]{0}, List.of(new ItemStack(item)), maxTransfer);
        if (filled) {
            player.getInventory().setChanged();
            menu.broadcastChanges();
        }
        return filled;
    }

    /** Client side: asks the server to move matching items into the open machine/hatch. */
    public static void requestDragged(BlockPos pos, ItemStack dragged) {
        if (dragged == null || dragged.isEmpty()) {
            return;
        }
        ModNetwork.sendToServer(new SlotFillPayload(pos, dragged.copyWithCount(1)));
    }

    /**
     * Server-side entry point for drag-and-drop fill: validates the open container and moves up to
     * one stack of the dragged item from the player inventory into the machine input slot or the
     * fillable item hatch's slots.
     */
    public static boolean applyDragged(ServerPlayer player, BlockPos pos, ItemStack dragged) {
        if (dragged.isEmpty()) {
            return false;
        }
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
            return false;
        }
        AbstractContainerMenu menu = player.containerMenu;
        ItemStackHandler handler;
        int[] slots;
        if (menu instanceof MachineMenu machineMenu && machineMenu.pos().equals(pos)
                && machineMenu.stillValid(player)) {
            if (!(player.level().getBlockEntity(pos) instanceof MachineBlockEntity be)
                    || be.kind() != machineMenu.kind()) {
                return false;
            }
            if (!machineMenu.getSlot(0).mayPlace(dragged)) {
                return false;
            }
            handler = be.items();
            slots = new int[]{0};
        } else if (menu instanceof HatchMenu hatchMenu && hatchMenu.pos().equals(pos)
                && hatchMenu.stillValid(player) && isFillableHatch(hatchMenu.kind())) {
            if (!(player.level().getBlockEntity(pos) instanceof HatchBlockEntity be)
                    || be.kind() != hatchMenu.kind()) {
                return false;
            }
            handler = be.items();
            slots = new int[HatchBlockEntity.ITEM_SLOTS];
            for (int i = 0; i < slots.length; i++) {
                slots[i] = i;
            }
        } else {
            return false;
        }
        boolean moved = fillDragged(pool(player), handler, slots, dragged);
        if (moved) {
            player.getInventory().setChanged();
            menu.broadcastChanges();
        }
        return moved;
    }

    /** Moves up to one stack of the dragged item from {@code pool} into {@code slots}. */
    private static boolean fillDragged(List<ItemStack> pool, ItemStackHandler handler, int[] slots, ItemStack dragged) {
        int available = countItem(pool, dragged.getItem());
        if (available <= 0) {
            return false;
        }
        int room = 0;
        for (int slot : slots) {
            ItemStack existing = handler.getStackInSlot(slot);
            if (existing.isEmpty()) {
                room += 64;
            } else if (existing.is(dragged.getItem()) && ItemStack.isSameItemSameComponents(existing, dragged)) {
                room += Math.max(0, 64 - existing.getCount());
            }
        }
        int move = Math.min(Math.min(64, available), room);
        if (move <= 0) {
            return false;
        }
        takeFromPool(pool, dragged.getItem(), move);
        ItemStack remaining = insertInto(handler, slots, dragged.copyWithCount(move));
        if (!remaining.isEmpty()) {
            // Capacity was verified above; this is only a safety net to never void items.
            ItemHandlerHelper.insertItem(handler, remaining, false);
        }
        return true;
    }

    private static boolean fits(ItemStackHandler handler, int[] slots, List<ItemStack> inputs, int sets) {
        Map<Integer, ItemStack> simulated = new LinkedHashMap<>();
        for (int slot : slots) {
            simulated.put(slot, handler.getStackInSlot(slot).copy());
        }
        for (ItemStack req : inputs) {
            int remaining = req.getCount() * sets;
            for (int slot : slots) {
                if (remaining <= 0) {
                    break;
                }
                ItemStack existing = simulated.get(slot);
                if (existing.isEmpty()) {
                    int put = Math.min(64, remaining);
                    simulated.put(slot, new ItemStack(req.getItem(), put));
                    remaining -= put;
                } else if (existing.is(req.getItem())) {
                    int room = 64 - existing.getCount();
                    if (room > 0) {
                        int put = Math.min(room, remaining);
                        existing.grow(put);
                        remaining -= put;
                    }
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    private static void takeFromPool(List<ItemStack> pool, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : pool) {
            if (remaining <= 0) {
                break;
            }
            if (stack != null && !stack.isEmpty() && stack.is(item)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
    }

    private static ItemStack insertInto(ItemStackHandler handler, int[] slots, ItemStack stack) {
        for (int slot : slots) {
            if (stack.isEmpty()) {
                break;
            }
            ItemStack existing = handler.getStackInSlot(slot);
            if (existing.isEmpty()) {
                int put = Math.min(64, stack.getCount());
                handler.setStackInSlot(slot, stack.copyWithCount(put));
                stack.shrink(put);
            } else if (existing.is(stack.getItem()) && ItemStack.isSameItemSameComponents(existing, stack)) {
                int room = 64 - existing.getCount();
                if (room > 0) {
                    int put = Math.min(room, stack.getCount());
                    existing.grow(put);
                    handler.setStackInSlot(slot, existing);
                    stack.shrink(put);
                }
            }
        }
        return stack;
    }
}
