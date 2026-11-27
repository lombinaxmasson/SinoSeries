package games.moegirl.sinocraft.sinodeco.data.gen;

import games.moegirl.sinocraft.sinocore.data.gen.DataGenContext;
import games.moegirl.sinocraft.sinocore.data.gen.delegate.LootTableProviderDelegateBase;
import games.moegirl.sinocraft.sinocore.data.gen.loot.AbstractLootTableProvider;
import games.moegirl.sinocraft.sinocore.data.gen.loot.IBlockLootTableSubProvider;
import games.moegirl.sinocraft.sinodeco.block.SDBlocks;

public class SDLootTableProvider extends AbstractLootTableProvider {

    public SDLootTableProvider(DataGenContext context) {
        super(context);
    }

    @Override
    public void generateData(LootTableProviderDelegateBase delegate) {
        delegate.addBlocks(SDBlocks.BLOCKS);

        IBlockLootTableSubProvider blocks = delegate.getBlocks();
        delegate.addBlock(SDBlocks.MARBLE_SLAB.get(), blocks.createSlabItemTable(SDBlocks.MARBLE_SLAB.get()));
        delegate.addBlock(SDBlocks.SMOOTH_MARBLE_SLAB.get(), blocks.createSlabItemTable(SDBlocks.SMOOTH_MARBLE_SLAB.get()));
        delegate.addBlock(SDBlocks.PEACH_SLAB.get(), blocks.createSlabItemTable(SDBlocks.PEACH_SLAB.get()));
        delegate.addBlock(SDBlocks.PEACH_DOOR.get(), blocks.createDoorTable(SDBlocks.PEACH_DOOR.get()));
        delegate.addBlock(SDBlocks.PEACH_LEAVES.get(), blocks.createLeavesDrops(
                SDBlocks.PEACH_LEAVES.get(),
                SDBlocks.PEACH_SAPLING.get(),
                blocks.getNormalLeavesSaplingChanges()));
        blocks.dropOther(SDBlocks.PEACH_WALL_SIGN.get(), SDBlocks.PEACH_SIGN.get());
        blocks.dropOther(SDBlocks.PEACH_WALL_HANGING_SIGN.get(), SDBlocks.PEACH_HANGING_SIGN.get());
    }
}
