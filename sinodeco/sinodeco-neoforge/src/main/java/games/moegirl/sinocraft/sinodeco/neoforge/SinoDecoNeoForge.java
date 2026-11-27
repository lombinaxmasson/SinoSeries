package games.moegirl.sinocraft.sinodeco.neoforge;

import games.moegirl.sinocraft.sinodeco.SinoDeco;
import games.moegirl.sinocraft.sinodeco.block.SDBlocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;

@Mod(SinoDeco.MODID)
public class SinoDecoNeoForge {
    public SinoDecoNeoForge(IEventBus bus, ModContainer modContainer) {
        SinoDeco.init();
        bus.addListener(this::addBlockEntityBlocks);
    }

    private void addBlockEntityBlocks(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.SIGN, SDBlocks.PEACH_SIGN.get(), SDBlocks.PEACH_WALL_SIGN.get());
        event.modify(BlockEntityType.HANGING_SIGN, SDBlocks.PEACH_HANGING_SIGN.get(), SDBlocks.PEACH_WALL_HANGING_SIGN.get());
    }
}
