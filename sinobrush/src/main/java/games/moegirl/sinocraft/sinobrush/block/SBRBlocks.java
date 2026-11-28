package games.moegirl.sinocraft.sinobrush.block;

import games.moegirl.sinocraft.sinobrush.SinoBrush;
import games.moegirl.sinocraft.sinocore.registry.IRegRef;
import games.moegirl.sinocraft.sinocore.registry.IRegistry;
import games.moegirl.sinocraft.sinocore.registry.RegistryManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;

public class SBRBlocks {
    public static final IRegistry<Block> BLOCKS = RegistryManager.create(SinoBrush.MODID, Registries.BLOCK);

    public static final IRegRef<WritingDeskBlock> WRITING_DESK = BLOCKS.register("writing_desk", WritingDeskBlock::new);

    public static void register() {
        BLOCKS.register();
    }
}
