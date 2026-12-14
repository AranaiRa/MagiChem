package com.aranaira.magichem.block.entity;

import com.aranaira.magichem.config.ServerConfig;
import com.aranaira.magichem.recipe.ColorationRecipe;
import com.aranaira.magichem.recipe.ColorationNbtHelper;
import com.aranaira.magichem.registry.BlockEntitiesRegistry;
import com.aranaira.magichem.util.render.ColorUtils;
import com.mna.api.particles.MAParticleType;
import com.mna.api.particles.ParticleInit;
import com.mna.particles.types.movers.ParticleLerpMover;
import com.mna.tools.math.Vector3;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

public class ColoringCauldronBlockEntity extends BlockEntity {

    private static final float
        PROCESSING_TIME_COEFFICIENT = 0.90625f;
    public static final int
        BITPACK_RED = 1, BITPACK_ORANGE = 2, BITPACK_YELLOW = 4, BITPACK_LIME = 8,
        BITPACK_GREEN = 16, BITPACK_CYAN = 32, BITPACK_LIGHT_BLUE = 64, BITPACK_BLUE = 128,
        BITPACK_PURPLE = 256, BITPACK_MAGENTA = 512, BITPACK_PINK = 1024, BITPACK_BROWN = 2048,
        BITPACK_BLACK = 4096, BITPACK_GRAY = 8192, BITPACK_LIGHT_GRAY = 16384, BITPACK_WHITE = 32768;
    private int
            bitpackedColors, operationsRemaining, progress;
    private boolean readyToCollect;
    private ItemStack containedItem = ItemStack.EMPTY;
    private ColorationRecipe recipe = null;
    private static final Random r = new Random();
    private static final int EVENT_CRAFT_COMPLETE = 1;

    private LazyOptional<IItemHandler> lazyInsertionItemHandler = LazyOptional.empty();
    private LazyOptional<IItemHandler> lazyExtractionItemHandler = LazyOptional.empty();
    //Top face. Slot 0 takes the item to color. Slot 1 takes dye, and always looks empty because
    //hoppers won't insert into a slot that already holds a different item.
    private final ItemStackHandler insertionItemHandler = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            boolean isDye = stack.getItem() instanceof DyeItem;
            return isDye == (slot == 1) && canInsertItemStack(stack);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if(!isItemValid(slot, stack)) return stack;
            if(!simulate) insertItemStack(stack);
            return stack.copyWithCount(stack.getCount() - 1);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if(slot == 1) return ItemStack.EMPTY;

            ItemStack out = containedItem;
            if(!simulate) {
                containedItem = ItemStack.EMPTY;
                recipe = null;
                readyToCollect = false;
                syncAndSave();
            }
            return out;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot == 0 ? containedItem : ItemStack.EMPTY;
        }

        @Override
        protected void onContentsChanged(int slot) {
            super.onContentsChanged(slot);
            setChanged();
            syncAndSave();
        }
    };
    private final ItemStackHandler extractionItemHandler = new ItemStackHandler(1) {
        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return readyToCollect ? containedItem : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if(!readyToCollect) return ItemStack.EMPTY;

            ItemStack out = containedItem;
            if(!simulate) {
                containedItem = ItemStack.EMPTY;
                recipe = null;
                readyToCollect = false;
                syncAndSave();
            }
            return out;
        }

        @Override
        protected void onContentsChanged(int slot) {
            super.onContentsChanged(slot);
            setChanged();
            syncAndSave();
        }
    };

    public ColoringCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntitiesRegistry.COLORING_CAULDRON_BE.get(), pos, state);
    }

    public ColoringCauldronBlockEntity(BlockEntityType<?> pType, BlockPos pPos, BlockState pBlockState) {
        super(pType, pPos, pBlockState);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if(cap == ForgeCapabilities.ITEM_HANDLER) {
            if(side == Direction.UP) {
                return lazyInsertionItemHandler.cast();
            } else {
                return lazyExtractionItemHandler.cast();
            }
        }

        return super.getCapability(cap, side);
    }


    /** Whether insertItemStack would accept this stack. Changes nothing, so pipes and hoppers can ask first. */
    public boolean canInsertItemStack(ItemStack pStack) {
        if(pStack.getItem() instanceof DyeItem) {
            int bitpackID = getBitpackIDFromColor(DyeColor.getColor(pStack));
            if(getBlockState().getValue(LIT))
                return (bitpackedColors & bitpackID) == 0 && getTotalColors() < 15;
            return bitpackedColors == 0 || bitpackedColors == ~bitpackID;
        }
        return containedItem.isEmpty() && ColorationRecipe.getFilteredColorationRecipe(getLevel(), pStack, false) != null;
    }

    public boolean insertItemStack(ItemStack pStack) {
        if(pStack.getItem() instanceof DyeItem) {
            if(getBlockState().getValue(LIT)) {
                int bitpackID = getBitpackIDFromColor(DyeColor.getColor(pStack));
                if ((bitpackedColors & bitpackID) == 0 && getTotalColors() < 15) {
                    float remaining = getRemainingFraction();
                    bitpackedColors = bitpackedColors | bitpackID;
                    progress = Math.round(getOperationTicks() * remaining);
                    operationsRemaining += ServerConfig.coloringCauldronNegativeCharges;
                    syncAndSave();
                    return true;
                }
                return false;
            } else {
                int bitpackID = ~getBitpackIDFromColor(DyeColor.getColor(pStack));
                if (bitpackedColors == bitpackID) {
                    operationsRemaining += ServerConfig.coloringCauldronPositiveCharges;
                    syncAndSave();
                    return true;
                } else if (bitpackedColors == 0) {
                    bitpackedColors = bitpackID;
                    progress = getOperationTicks();
                    operationsRemaining += ServerConfig.coloringCauldronPositiveCharges;
                    syncAndSave();
                    return true;
                }
                return false;
            }
        }

        if(containedItem.isEmpty()) {
            final ColorationRecipe recipeQuery = ColorationRecipe.getFilteredColorationRecipe(getLevel(), pStack, false);
            if (recipeQuery != null) {
                containedItem = pStack.copy();
                containedItem.setCount(1);
                recipe = recipeQuery;
                if(bitpackedColors != 0)
                    progress = getOperationTicks();
                syncAndSave();
                return true;
            }
        }
        return false;
    }

    private int getBitpackIDFromColor(DyeColor pColor) {
        return switch(pColor) {
            case RED -> BITPACK_RED;
            case ORANGE -> BITPACK_ORANGE;
            case YELLOW -> BITPACK_YELLOW;
            case LIME -> BITPACK_LIME;
            case GREEN -> BITPACK_GREEN;
            case CYAN -> BITPACK_CYAN;
            case LIGHT_BLUE -> BITPACK_LIGHT_BLUE;
            case BLUE -> BITPACK_BLUE;
            case PURPLE -> BITPACK_PURPLE;
            case MAGENTA -> BITPACK_MAGENTA;
            case PINK -> BITPACK_PINK;
            case BROWN -> BITPACK_BROWN;
            case BLACK -> BITPACK_BLACK;
            case GRAY -> BITPACK_GRAY;
            case LIGHT_GRAY -> BITPACK_LIGHT_GRAY;
            case WHITE -> BITPACK_WHITE;
        };
    }

    private int getTotalColors() {
        int total = 0;

        if((bitpackedColors & BITPACK_RED) == BITPACK_RED) total++;
        if((bitpackedColors & BITPACK_ORANGE) == BITPACK_ORANGE) total++;
        if((bitpackedColors & BITPACK_YELLOW) == BITPACK_YELLOW) total++;
        if((bitpackedColors & BITPACK_LIME) == BITPACK_LIME) total++;
        if((bitpackedColors & BITPACK_GREEN) == BITPACK_GREEN) total++;
        if((bitpackedColors & BITPACK_CYAN) == BITPACK_CYAN) total++;
        if((bitpackedColors & BITPACK_LIGHT_BLUE) == BITPACK_LIGHT_BLUE) total++;
        if((bitpackedColors & BITPACK_BLUE) == BITPACK_BLUE) total++;
        if((bitpackedColors & BITPACK_PURPLE) == BITPACK_PURPLE) total++;
        if((bitpackedColors & BITPACK_MAGENTA) == BITPACK_MAGENTA) total++;
        if((bitpackedColors & BITPACK_PINK) == BITPACK_PINK) total++;
        if((bitpackedColors & BITPACK_BROWN) == BITPACK_BROWN) total++;
        if((bitpackedColors & BITPACK_BLACK) == BITPACK_BLACK) total++;
        if((bitpackedColors & BITPACK_GRAY) == BITPACK_GRAY) total++;
        if((bitpackedColors & BITPACK_LIGHT_GRAY) == BITPACK_LIGHT_GRAY) total++;
        if((bitpackedColors & BITPACK_WHITE) == BITPACK_WHITE) total++;

        return total;
    }

    public float getProgressPercent() {
        return (float)(getOperationTicks() - progress) / (float)getOperationTicks();
    }

    /** How much of the current item's coloring is left: 1 if it hasn't started, down to 0. */
    private float getRemainingFraction() {
        if(!hasColors() || containedItem.isEmpty() || readyToCollect) return 1;
        return 1 - getProgressPercent();
    }

    public void syncAndSave() {
        this.setChanged();
        this.level.sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), 3);
    }

    @Override
    public void invalidateCaps() {
        lazyInsertionItemHandler.invalidate();
        lazyExtractionItemHandler.invalidate();
        super.invalidateCaps();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        lazyInsertionItemHandler = LazyOptional.of(() -> insertionItemHandler);
        lazyExtractionItemHandler = LazyOptional.of(() -> extractionItemHandler);
    }

    @Override
    protected void saveAdditional(CompoundTag nbt) {
        nbt.put("inventory", containedItem.serializeNBT());
        nbt.putInt("craftingProgress", this.progress);
        nbt.putInt("bitpackedColors", this.bitpackedColors);
        nbt.putInt("operationsRemaining", this.operationsRemaining);
        nbt.putBoolean("readyToCollect", this.readyToCollect);
        super.saveAdditional(nbt);
    }

    @Override
    public void load(CompoundTag nbt) {
        super.load(nbt);
        containedItem = ItemStack.of(nbt.getCompound("inventory"));
        progress = nbt.getInt("craftingProgress");
        bitpackedColors = nbt.getInt("bitpackedColors");
        operationsRemaining = nbt.getInt("operationsRemaining");
        readyToCollect = nbt.getBoolean("readyToCollect");
        recipe = null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag nbt = new CompoundTag();
        nbt.put("inventory", containedItem.serializeNBT());
        nbt.putInt("craftingProgress", this.progress);
        nbt.putInt("bitpackedColors", this.bitpackedColors);
        nbt.putInt("operationsRemaining", this.operationsRemaining);
        nbt.putBoolean("readyToCollect", this.readyToCollect);
        return nbt;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public boolean hasItem() {
        return !containedItem.isEmpty();
    }

    public int getBitpackedColors() {
        return bitpackedColors;
    }

    public ItemStack getItem() {
        return containedItem;
    }

    public boolean hasColors() {
        return bitpackedColors != 0;
    }

    public boolean isReadyToCollect() {
        return readyToCollect;
    }

    public int getOperationsRemaining() {
        return operationsRemaining;
    }

    public static <E extends BlockEntity> void tick(Level pLevel, BlockPos pPos, BlockState pBlockState, ColoringCauldronBlockEntity pBlockEntity) {
        if(pBlockEntity.bitpackedColors != 0) {
            if(pBlockEntity.recipe == null && !pBlockEntity.readyToCollect && !pBlockEntity.containedItem.isEmpty()) {
                pBlockEntity.recipe = ColorationRecipe.getFilteredColorationRecipe(pLevel, pBlockEntity.containedItem, false);
            }

            boolean sync = false;
            if(pBlockEntity.recipe != null && !pBlockEntity.readyToCollect && pBlockEntity.hasValidColor()) {
                pBlockEntity.progress--;

                if (!pLevel.isClientSide() && pBlockEntity.progress <= 0) {
                    pBlockEntity.operationsRemaining--;
                    pBlockEntity.readyToCollect = true;

                    final HashMap<DyeColor, ItemStack> resultsAsMap = pBlockEntity.recipe.getResultsAsMap(false);
                    DyeColor color = pBlockEntity.pickRandomColorFromInverseBitpack(resultsAsMap.keySet());
                    ItemStack target = resultsAsMap.get(color);
                    ItemStack result = ColorationNbtHelper.createResult(
                            pBlockEntity.recipe, pBlockEntity.containedItem, color);
                    pBlockEntity.containedItem = result == null ? target.copy() : result;

                    pBlockEntity.recipe = null;
                    pLevel.blockEvent(pPos, pBlockState.getBlock(), EVENT_CRAFT_COMPLETE, color.getId());
                    sync = true;
                }
            }

            if(pBlockEntity.operationsRemaining <= 0) {
                pBlockEntity.bitpackedColors = 0;
                pBlockEntity.operationsRemaining = 0;
                sync = true;
            }

            if(!pLevel.isClientSide() && sync)
                pBlockEntity.syncAndSave();
        }
    }

    @Override
    public boolean triggerEvent(int pId, int pType) {
        if(pId == EVENT_CRAFT_COMPLETE) {
            if(level.isClientSide()) generateCompletionParticles(this, DyeColor.byId(pType));
            return true;
        }
        return super.triggerEvent(pId, pType);
    }

    public static void generateCompletionParticles(ColoringCauldronBlockEntity pBlockEntity, DyeColor pColor) {
        Vector3 origin = new Vector3(pBlockEntity.getBlockPos()).add(new Vector3(0.5, 0.75, 0.5));
        int[] tint = ColorUtils.getRGBIntTint(pColor);

        int count = 20;
        for(int i=0; i<count; i++) {
            double spreadRadius = 0.175d;

            double x = Math.cos(Math.toRadians((360d / count) * i)) * spreadRadius;
            double z = Math.sin(Math.toRadians((360d / count) * i)) * spreadRadius;

            Vector3 pos = origin.add(new Vector3(x, 0, z));

            pBlockEntity.getLevel().addParticle(new MAParticleType(ParticleInit.DUST_LERP.get())
                            .setScale(0.0875f).setMaxAge(72 + r.nextInt(196))
                            .setMover(new ParticleLerpMover(pos.x, pos.y, pos.z, pos.x, pos.y + 0.75, pos.z))
                            .setColor(tint[0], tint[1], tint[2], 64),
                    pos.x, pos.y, pos.z,
                    0, 0, 0);
        }

        count = 40;
        for (int i = 0; i < count; ++i) {
            double sx = (-0.5D + Math.random()) * 0.075D;
            double sy = 0.03D + ((double) i / 20.0D) * 0.02D;
            double sz = (-0.5D + Math.random()) * 0.075D;

            Vector3 pos = origin.add(new Vector3(0, 0.5f, 0));

            pBlockEntity.getLevel().addParticle(new MAParticleType(ParticleInit.BLUE_SPARKLE_GRAVITY.get())
                            .setColor(tint[0], tint[1], tint[2], 255),
                    pos.x, pos.y, pos.z,
                    sx, sy, sz);
        }

        Vector3 pos = origin.add(new Vector3(0, 0.5f, 0));
        pBlockEntity.getLevel().addParticle(new MAParticleType(ParticleInit.BLUE_SPARKLE_STATIONARY.get())
                        .setColor(tint[0], tint[1], tint[2], 64).setScale(0.625f).setMaxAge(60),
                pos.x, pos.y, pos.z,
                0, 0, 0);
    }

    public void collectItem(Level pLevel, Player pPlayer) {
        ItemEntity ie = new ItemEntity(pLevel, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), containedItem.copy());
        pLevel.addFreshEntity(ie);
        containedItem = ItemStack.EMPTY;
        readyToCollect = false;
        recipe = null;
        syncAndSave();
    }

    private int getOperationTicks() {
        if(getBlockState().getValue(LIT)) {
            return Math.round(0.5f * ServerConfig.coloringCauldronBaseOperationTime * (float) Math.pow(PROCESSING_TIME_COEFFICIENT, getTotalColors() - 1));
        } else {
            return Math.round(ServerConfig.coloringCauldronBaseOperationTime);
        }
    }

    public void checkForColorVoid(boolean pNewStateIsLit) {
        boolean currentState = getBlockState().getValue(LIT);

        if(currentState != pNewStateIsLit) {
            progress = 0;
            bitpackedColors = 0;
            operationsRemaining = 0;
        }
    }

    private DyeColor pickRandomColorFromInverseBitpack(Set<DyeColor> validColors) {
        ArrayList<DyeColor> colorOptions = getColorsFromInverseBitpack();

        colorOptions.removeIf(color -> !validColors.contains(color));

        if(colorOptions.size() == 0)
            return null;

        int index = r.nextInt(colorOptions.size());
        return colorOptions.get(index);
    }

    /** Whether the dyes inside allow at least one color that the current recipe has an output for. */
    public boolean hasValidColor() {
        if(recipe == null) return false;
        for(DyeColor color : recipe.getResultsAsMap(false).keySet()) {
            if((bitpackedColors & getBitpackIDFromColor(color)) == 0) return true;
        }
        return false;
    }

    @NotNull
    public ArrayList<DyeColor> getColorsFromInverseBitpack() {
        ArrayList<DyeColor> colorOptions = new ArrayList<>();

        if((bitpackedColors & BITPACK_RED) == 0)        colorOptions.add(DyeColor.RED);
        if((bitpackedColors & BITPACK_ORANGE) == 0)     colorOptions.add(DyeColor.ORANGE);
        if((bitpackedColors & BITPACK_YELLOW) == 0)     colorOptions.add(DyeColor.YELLOW);
        if((bitpackedColors & BITPACK_LIME) == 0)       colorOptions.add(DyeColor.LIME);
        if((bitpackedColors & BITPACK_GREEN) == 0)      colorOptions.add(DyeColor.GREEN);
        if((bitpackedColors & BITPACK_CYAN) == 0)       colorOptions.add(DyeColor.CYAN);
        if((bitpackedColors & BITPACK_LIGHT_BLUE) == 0) colorOptions.add(DyeColor.LIGHT_BLUE);
        if((bitpackedColors & BITPACK_BLUE) == 0)       colorOptions.add(DyeColor.BLUE);
        if((bitpackedColors & BITPACK_PURPLE) == 0)     colorOptions.add(DyeColor.PURPLE);
        if((bitpackedColors & BITPACK_MAGENTA) == 0)    colorOptions.add(DyeColor.MAGENTA);
        if((bitpackedColors & BITPACK_PINK) == 0)       colorOptions.add(DyeColor.PINK);
        if((bitpackedColors & BITPACK_BROWN) == 0)      colorOptions.add(DyeColor.BROWN);
        if((bitpackedColors & BITPACK_BLACK) == 0)      colorOptions.add(DyeColor.BLACK);
        if((bitpackedColors & BITPACK_GRAY) == 0)       colorOptions.add(DyeColor.GRAY);
        if((bitpackedColors & BITPACK_LIGHT_GRAY) == 0) colorOptions.add(DyeColor.LIGHT_GRAY);
        if((bitpackedColors & BITPACK_WHITE) == 0)      colorOptions.add(DyeColor.WHITE);

        return colorOptions;
    }

    @NotNull
    public ArrayList<DyeColor> getColorsFromBitpack() {
        ArrayList<DyeColor> colorOptions = new ArrayList<>();

        if((bitpackedColors & BITPACK_RED) == BITPACK_RED)               colorOptions.add(DyeColor.RED);
        if((bitpackedColors & BITPACK_ORANGE) == BITPACK_ORANGE)         colorOptions.add(DyeColor.ORANGE);
        if((bitpackedColors & BITPACK_YELLOW) == BITPACK_YELLOW)         colorOptions.add(DyeColor.YELLOW);
        if((bitpackedColors & BITPACK_LIME) == BITPACK_LIME)             colorOptions.add(DyeColor.LIME);
        if((bitpackedColors & BITPACK_GREEN) == BITPACK_GREEN)           colorOptions.add(DyeColor.GREEN);
        if((bitpackedColors & BITPACK_CYAN) == BITPACK_CYAN)             colorOptions.add(DyeColor.CYAN);
        if((bitpackedColors & BITPACK_LIGHT_BLUE) == BITPACK_LIGHT_BLUE) colorOptions.add(DyeColor.LIGHT_BLUE);
        if((bitpackedColors & BITPACK_BLUE) == BITPACK_BLUE)             colorOptions.add(DyeColor.BLUE);
        if((bitpackedColors & BITPACK_PURPLE) == BITPACK_PURPLE)         colorOptions.add(DyeColor.PURPLE);
        if((bitpackedColors & BITPACK_MAGENTA) == BITPACK_MAGENTA)       colorOptions.add(DyeColor.MAGENTA);
        if((bitpackedColors & BITPACK_PINK) == BITPACK_PINK)             colorOptions.add(DyeColor.PINK);
        if((bitpackedColors & BITPACK_BROWN) == BITPACK_BROWN)           colorOptions.add(DyeColor.BROWN);
        if((bitpackedColors & BITPACK_BLACK) == BITPACK_BLACK)           colorOptions.add(DyeColor.BLACK);
        if((bitpackedColors & BITPACK_GRAY) == BITPACK_GRAY)             colorOptions.add(DyeColor.GRAY);
        if((bitpackedColors & BITPACK_LIGHT_GRAY) == BITPACK_LIGHT_GRAY) colorOptions.add(DyeColor.LIGHT_GRAY);
        if((bitpackedColors & BITPACK_WHITE) == BITPACK_WHITE)           colorOptions.add(DyeColor.WHITE);

        return colorOptions;
    }

    public List<String> getInfoReadout() {
        List<String> output = new ArrayList<>();

        String itemName = containedItem.getDisplayName().getString();
//        output.add(containedItem.isEmpty() ? " " : itemName);

        if(readyToCollect)
            output.add(itemName + Component.translatable("hud.magichem.coloring_cauldron.current_item.waiting").getString());
        else if(containedItem.isEmpty())
            output.add(" ");
        else if(hasColors() && recipe != null && !hasValidColor())
            output.add(ChatFormatting.RED + itemName + Component.translatable("hud.magichem.coloring_cauldron.current_item.resisting").getString());
        else
            output.add(Component.translatable("hud.magichem.coloring_cauldron.current_item.processing").getString() + itemName);

        List<String> lineBreaker = new ArrayList<>();
        for (DyeColor color : getColorsFromInverseBitpack()) {
            lineBreaker.add(Component.translatable("item.minecraft.firework_star."+color.getName()).getString());

            if(lineBreaker.size() == 4) {
                String line = "";
                line += lineBreaker.get(0) + ",  " + lineBreaker.get(1) + ",  " + lineBreaker.get(2) + ",  " + lineBreaker.get(3) + ",";
                output.add(line);
                lineBreaker.clear();
            }
        }

        if(lineBreaker.size() == 1) {
            output.add(lineBreaker.get(0));
        } else if(lineBreaker.size() > 1) {
            String line = lineBreaker.get(0);
            for(int i=1; i<lineBreaker.size(); i++) {
                line += ",  " + lineBreaker.get(i);
            }
            output.add(line);
        }

        return output;
    }
}
