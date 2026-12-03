package com.aranaira.magichem.block;

import com.aranaira.magichem.util.MathHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public class SpellwroughtOrnamentBlock extends Block {
    public static final VoxelShape
        VOXEL_SHAPE_BASE, VOXEL_SHAPE_GEM, VOXEL_SHAPE_ERROR, VOXEL_SHAPE_WALL_BASE, VOXEL_SHAPE_WALL_GEM,
            VOXEL_SHAPE_AGGREGATE_WALL_N, VOXEL_SHAPE_AGGREGATE_WALL_E, VOXEL_SHAPE_AGGREGATE_WALL_S, VOXEL_SHAPE_AGGREGATE_WALL_W,
        VOXEL_SHAPE_AGGREGATE_FLOOR_NS, VOXEL_SHAPE_AGGREGATE_FLOOR_EW, VOXEL_SHAPE_AGGREGATE_CEIL_NS, VOXEL_SHAPE_AGGREGATE_CEIL_EW;

    @Override
    public float getEnchantPowerBonus(BlockState state, LevelReader level, BlockPos pos) {
        return 4.0F;
    }

    public SpellwroughtOrnamentBlock(Properties pProperties) {
        super(pProperties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> pBuilder) {
        pBuilder.add(HORIZONTAL_FACING);
        pBuilder.add(ATTACH_FACE);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext pContext) {
        for(Direction direction : pContext.getNearestLookingDirections()) {
            BlockState blockstate;
            if (direction.getAxis() == Direction.Axis.Y) {
                blockstate = this.defaultBlockState().setValue(ATTACH_FACE, direction == Direction.UP ? AttachFace.CEILING : AttachFace.FLOOR).setValue(HORIZONTAL_FACING, pContext.getHorizontalDirection());
            } else {
                blockstate = this.defaultBlockState().setValue(ATTACH_FACE, AttachFace.WALL).setValue(HORIZONTAL_FACING, direction.getOpposite());
            }

            if (blockstate.canSurvive(pContext.getLevel(), pContext.getClickedPos())) {
                return blockstate;
            }
        }

        return null;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState pState, BlockGetter pLevel, BlockPos pPos) {
        return true;
    }

    @Override
    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.MODEL;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return 15;
    }

    @Override
    public VoxelShape getShape(BlockState pState, BlockGetter pGetter, BlockPos pos, CollisionContext context) {
        AttachFace attachFace = pState.getValue(ATTACH_FACE);
        Direction facing = pState.getValue(HORIZONTAL_FACING);

        if(attachFace == AttachFace.WALL) {
            if(facing == Direction.NORTH) return VOXEL_SHAPE_AGGREGATE_WALL_N;
            else if(facing == Direction.EAST) return VOXEL_SHAPE_AGGREGATE_WALL_E;
            else if(facing == Direction.SOUTH) return VOXEL_SHAPE_AGGREGATE_WALL_S;
            else if(facing == Direction.WEST) return VOXEL_SHAPE_AGGREGATE_WALL_W;
        }
        else if(attachFace == AttachFace.CEILING) {
            if(facing == Direction.NORTH || facing == Direction.SOUTH) return VOXEL_SHAPE_AGGREGATE_CEIL_NS;
            else if(facing == Direction.EAST || facing == Direction.WEST) return VOXEL_SHAPE_AGGREGATE_CEIL_EW;
        }
        else if(attachFace == AttachFace.FLOOR) {
            if(facing == Direction.NORTH || facing == Direction.SOUTH) return VOXEL_SHAPE_AGGREGATE_FLOOR_NS;
            else if(facing == Direction.EAST || facing == Direction.WEST) return VOXEL_SHAPE_AGGREGATE_FLOOR_EW;
        }

        return VOXEL_SHAPE_ERROR;
    }

    static {
        VOXEL_SHAPE_BASE = Block.box(2, 0, 2, 14, 2, 14);
        VOXEL_SHAPE_GEM  = Block.box(4, 2, 4.535, 12, 8, 11.465);
        VOXEL_SHAPE_ERROR = Block.box(4,4,4,12,12,12);

        VOXEL_SHAPE_AGGREGATE_FLOOR_NS = Shapes.or(
                VOXEL_SHAPE_BASE,
                VOXEL_SHAPE_GEM
        );
        VOXEL_SHAPE_AGGREGATE_FLOOR_EW = Shapes.or(
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_BASE, 1),
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_GEM, 1)
        );

        VOXEL_SHAPE_AGGREGATE_CEIL_NS = Shapes.or(
                MathHelper.flipVoxelShapeY(VOXEL_SHAPE_BASE),
                MathHelper.flipVoxelShapeY(VOXEL_SHAPE_GEM)
        );
        VOXEL_SHAPE_AGGREGATE_CEIL_EW = Shapes.or(
                MathHelper.flipVoxelShapeY(MathHelper.rotateVoxelShape(VOXEL_SHAPE_BASE, 1)),
                MathHelper.flipVoxelShapeY(MathHelper.rotateVoxelShape(VOXEL_SHAPE_GEM, 1))
        );

        VOXEL_SHAPE_WALL_BASE = Block.box(2, 2, 0, 14, 14, 2);
        VOXEL_SHAPE_WALL_GEM  = Block.box(4, 4.535, 2, 12, 11.465, 8);

        VOXEL_SHAPE_AGGREGATE_WALL_N = Shapes.or(
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_BASE, 2),
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_GEM, 2)
        );
        VOXEL_SHAPE_AGGREGATE_WALL_E = Shapes.or(
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_BASE, 3),
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_GEM, 3)
        );
        VOXEL_SHAPE_AGGREGATE_WALL_S = Shapes.or(
                VOXEL_SHAPE_WALL_BASE,
                VOXEL_SHAPE_WALL_GEM
        );
        VOXEL_SHAPE_AGGREGATE_WALL_W = Shapes.or(
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_BASE, 1),
                MathHelper.rotateVoxelShape(VOXEL_SHAPE_WALL_GEM, 1)
        );
    }
}
