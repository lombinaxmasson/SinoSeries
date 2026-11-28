package games.moegirl.sinocraft.sinobrush.block;

import com.mojang.serialization.MapCodec;
import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.gui.menu.WritingDeskMenu;
import games.moegirl.sinocraft.sinobrush.item.BrushItem;
import games.moegirl.sinocraft.sinocore.gui.menu.IExtraDataMenuProvider;
import games.moegirl.sinocraft.sinocore.gui.menu.MenuHelper;
import games.moegirl.sinocraft.sinocore.helper.shape.BlockShapeHelper;
import games.moegirl.sinocraft.sinocore.helper.shape.VoxelShapeHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class WritingDeskBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<WritingDeskBlock> CODEC = simpleCodec(WritingDeskBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES;

    static {
        var top = box(0, 13, 0, 16, 16, 16);
        var frontLeft = box(2, 0, 2, 4, 13, 4);
        var frontRight = box(12, 0, 2, 14, 13, 4);
        var backLeft = box(2, 0, 12, 4, 13, 14);
        var backRight = box(12, 0, 12, 14, 13, 14);
        SHAPES = Map.of(
                Part.SINGLE, rotateShapes(VoxelShapeHelper.combine(top, frontLeft, frontRight, backLeft, backRight,
                        box(4, 10, 2, 12, 13, 14))),
                Part.LEFT, rotateShapes(VoxelShapeHelper.combine(top, frontLeft, backLeft,
                        box(4, 10, 2, 16, 13, 14))),
                Part.RIGHT, rotateShapes(VoxelShapeHelper.combine(top, frontRight, backRight,
                        box(0, 10, 2, 12, 13, 14))));
    }

    private static Map<Direction, VoxelShape> rotateShapes(VoxelShape north) {
        var east = BlockShapeHelper.rotateY(north);
        var south = BlockShapeHelper.rotateY(east);
        return Map.of(
                Direction.NORTH, north,
                Direction.EAST, east,
                Direction.SOUTH, south,
                Direction.WEST, BlockShapeHelper.rotateY(south));
    }

    public WritingDeskBlock() {
        this(Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK));
    }

    public WritingDeskBlock(Properties properties) {
        super(properties);
        // States from the original single-block desk have no part property.
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SINGLE));
    }

    @Override
    protected @NotNull MapCodec<WritingDeskBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos rightPos = context.getClickedPos().relative(facing.getClockWise());
        Level level = context.getLevel();
        var player = context.getPlayer();
        if (!level.getWorldBorder().isWithinBounds(rightPos) || (player != null && !level.mayInteract(player, rightPos))
                || !level.getBlockState(rightPos).canBeReplaced(context)) {
            return null;
        }

        BlockState left = defaultBlockState().setValue(FACING, facing).setValue(PART, Part.LEFT);
        var collisionContext = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        return level.isUnobstructed(left.setValue(PART, Part.RIGHT), rightPos, collisionContext) ? left : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && state.getValue(PART) == Part.LEFT) {
            level.setBlock(pos.relative(getPartnerDirection(state)), state.setValue(PART, Part.RIGHT), Block.UPDATE_ALL);
        }
    }

    private static Direction getPartnerDirection(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == Part.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
    }

    private boolean isPartner(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING)
                && other.getValue(PART) == state.getValue(PART).opposite();
    }

    @Override
    protected @NotNull BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(PART) != Part.SINGLE && direction == getPartnerDirection(state)
                && !isPartner(state, neighborState)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public @NotNull BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == Part.RIGHT) {
            BlockPos leftPos = pos.relative(getPartnerDirection(state));
            if (isPartner(state, level.getBlockState(leftPos))) {
                // A normal neighbor update would drop the left half when the right half disappears.
                level.setBlock(leftPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? mirrored : mirrored.setValue(PART, state.getValue(PART).opposite());
    }

    @Override
    protected @NotNull VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    protected @NotNull InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        if (state.getValue(PART) != Part.SINGLE
                && !isPartner(state, level.getBlockState(pos.relative(getPartnerDirection(state))))) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            int brushSlot;
            if (BrushItem.getProfile(player.getMainHandItem()) != null) {
                brushSlot = player.getInventory().selected;
            } else if (BrushItem.getProfile(player.getOffhandItem()) != null) {
                brushSlot = Inventory.SLOT_OFFHAND;
            } else {
                serverPlayer.displayClientMessage(Component.translatable(
                        SBRConstants.Translation.GUI_BRUSH_SAVE_FAILED_NO_BRUSH_ON_HAND), true);
                return InteractionResult.CONSUME;
            }

            var access = ContainerLevelAccess.create(level, pos);
            MenuHelper.openMenuWithData(serverPlayer, new IExtraDataMenuProvider() {
                @Override
                public @NotNull Component getDisplayName() {
                    return Component.translatable(getDescriptionId());
                }

                @Override
                public void writeExtraData(RegistryFriendlyByteBuf buf) {
                    buf.writeVarInt(brushSlot);
                }

                @Override
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                    return new WritingDeskMenu(id, inventory, brushSlot, access);
                }
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public enum Part implements StringRepresentable {
        SINGLE("single"),
        LEFT("left"),
        RIGHT("right");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        private Part opposite() {
            return switch (this) {
                case SINGLE -> SINGLE;
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
            };
        }

        @Override
        public @NotNull String getSerializedName() {
            return name;
        }
    }
}
