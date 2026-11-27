package games.moegirl.sinocraft.sinodeco.fabric;

import games.moegirl.sinocraft.sinodeco.SinoDeco;
import games.moegirl.sinocraft.sinodeco.block.SDBlocks;
import games.moegirl.sinocraft.sinodeco.fabric.mixin.BlockEntityTypeAccessor;
import net.fabricmc.api.ModInitializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class SinoDecoFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        SinoDeco.init();
        addValidBlocks(BlockEntityType.SIGN, SDBlocks.PEACH_SIGN.get(), SDBlocks.PEACH_WALL_SIGN.get());
        addValidBlocks(BlockEntityType.HANGING_SIGN, SDBlocks.PEACH_HANGING_SIGN.get(), SDBlocks.PEACH_WALL_HANGING_SIGN.get());
    }

    private static void addValidBlocks(BlockEntityType<?> type, Block... blocks) {
        BlockEntityTypeAccessor accessor = (BlockEntityTypeAccessor) type;
        Set<Block> validBlocks = new HashSet<>(accessor.sino$getValidBlocks());
        Collections.addAll(validBlocks, blocks);
        accessor.sino$setValidBlocks(validBlocks);
    }
}
