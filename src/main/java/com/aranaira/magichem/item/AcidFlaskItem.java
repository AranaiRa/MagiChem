package com.aranaira.magichem.item;

import com.aranaira.magichem.entities.ThrownAcidFlaskEntity;
import com.aranaira.magichem.entities.ThrownThunderstoneEntity;
import com.aranaira.magichem.fluid.AcidFluidType;
import com.aranaira.magichem.registry.EntitiesRegistry;
import com.aranaira.magichem.registry.FluidRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.apache.commons.lang3.mutable.MutableInt;
import org.jetbrains.annotations.NotNull;

public class AcidFlaskItem extends TooltipLoreItem {
    private final int acidStrength;

    public AcidFlaskItem(Properties pProperties, int pAcidStrength) {
        super(pProperties);
        acidStrength = pAcidStrength;
    }

    public int getAcidStrength() {
        return acidStrength;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pHand) {
        pLevel.playSound((Player)null, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (pLevel.getRandom().nextFloat() * 0.4F + 0.8F));ItemStack itemstack = pPlayer.getItemInHand(pHand);
        if (!pLevel.isClientSide) {
            ThrownAcidFlaskEntity afe = new ThrownAcidFlaskEntity(EntitiesRegistry.THROWN_ACID_FLASK_ENTITY.get(), pLevel);
            afe.setItem(itemstack);
            afe.shootFromRotation(pPlayer, pPlayer.getXRot(), pPlayer.getYRot(), 0.0F, 1.5F, 1.0F);
            afe.setPos(pPlayer.getX(), pPlayer.getEyeY(), pPlayer.getZ());
            afe.configure(pPlayer, acidStrength);
            pLevel.addFreshEntity(afe);
        }

        pPlayer.awardStat(Stats.ITEM_USED.get(this));
        if (!pPlayer.getAbilities().instabuild) {
            itemstack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(itemstack, pLevel.isClientSide());
    }

    // TODO: Uncomment this once the MnA FluidJugBlock bug is addressed
//    @Override
//    public InteractionResult useOn(UseOnContext pContext) {
//        if(!pContext.getLevel().isClientSide() && !pContext.getItemInHand().isEmpty()) {
//            final BlockPos pos = pContext.getClickedPos();
//            final BlockEntity entity = pContext.getLevel().getBlockEntity(pos);
//
//            if(entity != null) {
//                MutableBoolean execute = new MutableBoolean(false);
//
//                entity.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(cap -> {
//                    final FluidStack fluidInTank = cap.getFluidInTank(0);
//                    Fluid fluid = FluidRegistry.SIMPLE_ACID.get();
//                    if(acidStrength == 2) fluid = FluidRegistry.AQUA_FORTIS.get();
//                    else if(acidStrength == 3) fluid = FluidRegistry.AQUA_REGIA.get();
//                    else if(acidStrength == 4) fluid = FluidRegistry.OIL_OF_VITRIOL.get();
//                    else if(acidStrength == 5) fluid = FluidRegistry.AZOTH.get();
//
//                    final FluidStack operation = new FluidStack(fluid, 125);
//                    if (fluidInTank.isEmpty()) {
//                        execute.setValue(true);
//                        cap.fill(operation, IFluidHandler.FluidAction.EXECUTE);
//                    }
//                    else if (fluidInTank.getFluid().getFluidType() instanceof AcidFluidType fluidType && fluidType.getAcidStrength() == acidStrength) {
//                        int query = cap.fill(operation, IFluidHandler.FluidAction.SIMULATE);
//
//                        if (query == 125) {
//                            if(cap.getTankCapacity(0) - cap.getFluidInTank(0).getAmount() >= 125) {
//                                execute.setValue(true);
//                                cap.fill(operation, IFluidHandler.FluidAction.EXECUTE);
//                            }
//                        }
//                    }
//                });
//
//                if(execute.booleanValue()) {
//                    pContext.getItemInHand().shrink(1);
//                    return InteractionResult.CONSUME;
//                }
//            }
//        }
//
//        return super.useOn(pContext);
//    }
}
