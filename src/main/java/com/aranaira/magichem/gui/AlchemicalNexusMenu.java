package com.aranaira.magichem.gui;

import com.aranaira.magichem.block.entity.AlchemicalNexusBlockEntity;
import com.aranaira.magichem.block.entity.CentrifugeBlockEntity;
import com.aranaira.magichem.foundation.InfusionStage;
import com.aranaira.magichem.recipe.SublimationRecipe;
import com.aranaira.magichem.registry.BlockRegistry;
import com.aranaira.magichem.registry.MenuRegistry;
import com.aranaira.magichem.util.BypassedItemHandler;
import com.aranaira.magichem.util.InventoryHelper;
import com.mna.items.ItemInit;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

import static com.aranaira.magichem.block.entity.AlchemicalNexusBlockEntity.*;

public class AlchemicalNexusMenu extends AbstractContainerMenu {
    public final AlchemicalNexusBlockEntity blockEntity;
    private final Level level;
    private final ContainerData data;

    public AlchemicalNexusMenu(int id, Inventory inv, FriendlyByteBuf extraData) {
        this(id, inv, inv.player.level().getBlockEntity(extraData.readBlockPos()), new SimpleContainerData(AlchemicalNexusBlockEntity.DATA_COUNT));
    }

    public AlchemicalNexusMenu(int id, Inventory inv, BlockEntity entity, ContainerData data) {
        super(MenuRegistry.ALCHEMICAL_NEXUS_MENU.get(), id);
        checkContainerSize(inv, 14);
        blockEntity = (AlchemicalNexusBlockEntity) entity;
        this.level = inv.player.level();
        this.data = data;

        addPlayerInventory(inv);
        addPlayerHotbar(inv);

        this.blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER).ifPresent(handler -> {
            BypassedItemHandler bypassed = new BypassedItemHandler.Extract(handler, AlchemicalNexusBlockEntity.SLOT_MARKS, AlchemicalNexusBlockEntity.SLOT_PROGRESS_HOLDER);

            //Mark slot
            this.addSlot(new SlotItemHandler(bypassed, AlchemicalNexusBlockEntity.SLOT_MARKS, 134, -5));

            //Processing slot
            this.addSlot(new SlotItemHandler(bypassed, AlchemicalNexusBlockEntity.SLOT_PROGRESS_HOLDER, 80, -5));

            //Input item slots
            for(int i = SLOT_INPUT_START; i< SLOT_INPUT_START + AlchemicalNexusBlockEntity.SLOT_INPUT_COUNT; i++)
            {
                this.addSlot(new SlotItemHandler(handler, i, 22, -5 + (i - SLOT_INPUT_START) * 18));
            }

            //Output item slots
            for(int i = AlchemicalNexusBlockEntity.SLOT_OUTPUT_START; i< AlchemicalNexusBlockEntity.SLOT_OUTPUT_START + CentrifugeBlockEntity.SLOT_OUTPUT_COUNT; i++)
            {
                int x = (i - AlchemicalNexusBlockEntity.SLOT_OUTPUT_START) % 3;
                int y = (i - AlchemicalNexusBlockEntity.SLOT_OUTPUT_START) / 3;

                this.addSlot(new SlotItemHandler(handler, i, 116 + (x) * 18, 31 + (y) * 18));
            }

            //Wisdom Stone slot
            this.addSlot(new SlotItemHandler(handler, SLOT_WISDOM, 188, 103));
        });
    }

    @Override
    public boolean stillValid(Player pPlayer) {
        return stillValid(ContainerLevelAccess.create(level, blockEntity.getBlockPos()), pPlayer, BlockRegistry.ALCHEMICAL_NEXUS.get());
    }

    private void addPlayerInventory(Inventory playerInventory) {
        for(int i=0; i<3; i++) {
            for(int l=0; l<9; l++) {
                this.addSlot((new Slot(playerInventory, l + i*9 + 9, 8 + l*18, 97 + i*18)));
            }
        }
    }

    private void addPlayerHotbar(Inventory playerInventory) {
        for(int i=0; i<9; i++) {
            this.addSlot((new Slot(playerInventory, i, 8 + i*18, 155 )));
        }
    }

    public float getReductionRate() {
        return blockEntity.reductionRate;
    }

    public int getSlurryInTank() {
        return blockEntity.getFluidInTank(0).getAmount();
    }

    public SublimationRecipe getCurrentRecipe() {
        return blockEntity.getCurrentRecipe();
    }

    @Nullable
    public InfusionStage getStage(int id) {
        if(id >= blockEntity.getCurrentRecipe().getStages(false).size()) return null;
        return blockEntity.getCurrentRecipe().getStages(false).get(id);
    }

    public int getCurrentStageID() {
        return blockEntity.getCraftingStage();//data.get(AlchemicalNexusBlockEntity.DATA_CRAFTING_STAGE);
    }

    public NonNullList<InfusionStage> getAllStages() {
        if(blockEntity.getCurrentRecipe() == null)
            return NonNullList.create();
        return blockEntity.getCurrentRecipe().getStages(false);
    }

    private static final int SLOT_INVENTORY_BEGIN = 0;
    private static final int SLOT_INVENTORY_COUNT = 36;

    private static final Pair<Item, Integer>[] DIRSPEC = new Pair[]{
            new Pair<>(ItemInit.BOOK_MARKS.get(), SLOT_INVENTORY_COUNT + SLOT_MARKS),
            new Pair<>(ItemInit.RUNE_MARKING.get(), SLOT_INVENTORY_COUNT + SLOT_MARKS)
    };
    private static final Vector2i[] SPEC_FROM_INVENTORY = new Vector2i[] {
            new Vector2i( //Input slots
                    SLOT_INVENTORY_COUNT + SLOT_INPUT_START - 1,
                    SLOT_INVENTORY_COUNT + SLOT_INPUT_START + AlchemicalNexusBlockEntity.SLOT_INPUT_COUNT),
            new Vector2i(SLOT_INVENTORY_BEGIN, SLOT_INVENTORY_COUNT)
    };
    private static final Vector2i[] SPEC_TO_INVENTORY = new Vector2i[] {
            new Vector2i(SLOT_INVENTORY_BEGIN, SLOT_INVENTORY_COUNT)
    };
    private static final Pair<Integer, Vector2i> SPEC_CONTAINER = null;

    @Override
    public void clicked(int pSlotId, int pButton, ClickType pClickType, Player pPlayer) {
        //The swap keys move the slot's own stack, so it needs the craft data first
        if(pSlotId == SLOT_INVENTORY_COUNT + SLOT_PROGRESS_HOLDER && pClickType == ClickType.SWAP)
            blockEntity.saveCraftToItem();

        super.clicked(pSlotId, pButton, pClickType, pPlayer);
    }

    @Override
    public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
        CompoundTag nbt = null;
        if(pIndex == SLOT_INVENTORY_COUNT + SLOT_PROGRESS_HOLDER) {
            nbt = blockEntity.packCraftDataToTag();
        }

        if(nbt != null) slots.get(pIndex).getItem().setTag(nbt);
        ItemStack result = InventoryHelper.quickMoveStackHandler(pIndex, slots, DIRSPEC, new Vector2i(SLOT_INVENTORY_BEGIN, SLOT_INVENTORY_COUNT), SPEC_FROM_INVENTORY, SPEC_TO_INVENTORY, SPEC_CONTAINER);

        slots.get(pIndex).set(result);

        return ItemStack.EMPTY;
    }
}
