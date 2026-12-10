package com.aranaira.magichem.item;

import com.aranaira.magichem.registry.FluidRegistry;
import com.aranaira.magichem.registry.ItemRegistry;
import com.mna.blocks.BlockInit;
import com.mna.blocks.tileentities.FluidJugTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FluidConvertingItem extends Item {
    public FluidConvertingItem(Properties pProperties) {
        super(pProperties);
    }

    @Override
    public void appendHoverText(ItemStack pStack, @Nullable Level pLevel, List<Component> pTooltipComponents, TooltipFlag pIsAdvanced) {

        if(pStack.getItem() == ItemRegistry.ARISTOSE.get()) {
            pTooltipComponents.add(
                    Component.translatable("tooltip.magichem.aristose")
                            .withStyle(ChatFormatting.DARK_GRAY)
            );
        }

        super.appendHoverText(pStack, pLevel, pTooltipComponents, pIsAdvanced);
    }

    @Override
    public InteractionResult useOn(UseOnContext pContext) {
        final ItemStack stackInHand = pContext.getItemInHand();
        if(stackInHand.getItem() == ItemRegistry.ARISTOSE.get() && !stackInHand.isEmpty()) {
            final BlockPos pos = pContext.getClickedPos();
            final BlockState state = pContext.getLevel().getBlockState(pos);
            final BlockEntity entity = pContext.getLevel().getBlockEntity(pos);

            if(state.getBlock() == BlockInit.FLUID_JUG.get() && entity instanceof FluidJugTile urn) {
                final FluidStack fluidInTank = urn.getFluidInTank(0);
                if(!fluidInTank.isEmpty() && fluidInTank.getFluid() == Fluids.WATER) {
                    int itemsNeeded = fluidInTank.getAmount() / 1000;
                    if(stackInHand.getCount() >= itemsNeeded) {
                        urn.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
                        urn.fill(new FluidStack(FluidRegistry.SIMPLE_ACID.get(), itemsNeeded * 1000), IFluidHandler.FluidAction.EXECUTE);
                        stackInHand.shrink(itemsNeeded);
                        return InteractionResult.CONSUME;
                    }
                }
            }
        }
        return super.useOn(pContext);
    }
}
