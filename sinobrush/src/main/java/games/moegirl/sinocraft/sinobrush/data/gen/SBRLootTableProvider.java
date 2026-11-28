package games.moegirl.sinocraft.sinobrush.data.gen;

import games.moegirl.sinocraft.sinobrush.block.SBRBlocks;
import games.moegirl.sinocraft.sinobrush.block.WritingDeskBlock;
import games.moegirl.sinocraft.sinocore.data.gen.DataGenContext;
import games.moegirl.sinocraft.sinocore.data.gen.delegate.LootTableProviderDelegateBase;
import games.moegirl.sinocraft.sinocore.data.gen.loot.AbstractLootTableProvider;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public class SBRLootTableProvider extends AbstractLootTableProvider {
    public SBRLootTableProvider(DataGenContext context) {
        super(context);
    }

    @Override
    public void generateData(LootTableProviderDelegateBase delegate) {
        var desk = SBRBlocks.WRITING_DESK.get();
        var blocks = delegate.getBlocks();
        var rightHalf = blocks.ifBlockIs(desk, WritingDeskBlock.PART, WritingDeskBlock.Part.RIGHT);
        var drop = LootItem.lootTableItem(desk).when(blocks.ifNot(rightHalf));
        LootPool.Builder pool = blocks.applyExplosionCondition(desk, LootPool.lootPool());
        delegate.addBlock(desk, LootTable.lootTable()
                .withPool(pool.setRolls(ConstantValue.exactly(1)).add(drop)));
    }
}
