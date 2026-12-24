package com.arzh.atomicforge.compat.jei;
import com.arzh.atomicforge.menu.AcceleratorMenu;
import com.arzh.atomicforge.network.SelectRecipePayload;
import com.arzh.atomicforge.recipe.TransmutationRecipe;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import java.util.Optional;
/**
 * JEI "+" button: moves ingredients with JEI's basic handler and sets
 * the accelerator's target recipe (server re-validates the packet).
 */
public class TransmutationTransferHandler implements
        IRecipeTransferHandler<AcceleratorMenu, RecipeHolder<TransmutationRecipe>> {
    private final IRecipeTransferHandler<AcceleratorMenu,
        RecipeHolder<TransmutationRecipe>> basic;
    public TransmutationTransferHandler(IRecipeTransferHandlerHelper helper) {
        var info = helper.createBasicRecipeTransferInfo(AcceleratorMenu.class,
            com.arzh.atomicforge.registry.ModRegistries.ACCELERATOR_MENU.get(),
            TransmutationCategory.TYPE, 0, 2, 4, 36);
        this.basic = helper.createUnregisteredRecipeTransferHandler(info);
    }
    @Override public Class<? extends AcceleratorMenu> getContainerClass() {
        return AcceleratorMenu.class;
    }
    @Override public Optional<MenuType<? extends AcceleratorMenu>> getMenuType() {
        return Optional.of(
            com.arzh.atomicforge.registry.ModRegistries.ACCELERATOR_MENU.get());
    }
    @Override public RecipeType<RecipeHolder<TransmutationRecipe>> getRecipeType() {
        return TransmutationCategory.TYPE;
    }
    @Override @Nullable public IRecipeTransferError transferRecipe(
            AcceleratorMenu menu, RecipeHolder<TransmutationRecipe> recipe,
            IRecipeSlotsView slots, Player player, boolean maxTransfer,
            boolean doTransfer) {
        IRecipeTransferError error = basic.transferRecipe(
            menu, recipe, slots, player, maxTransfer, doTransfer);
        if (doTransfer)
            PacketDistributor.sendToServer(
                new SelectRecipePayload(menu.pos(), recipe.id()));
        return error;
    }
}
