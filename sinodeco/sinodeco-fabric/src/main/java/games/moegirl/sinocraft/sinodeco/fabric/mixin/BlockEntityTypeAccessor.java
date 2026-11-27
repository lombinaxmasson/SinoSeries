package games.moegirl.sinocraft.sinodeco.fabric.mixin;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

/**
 * Fabric 没有 BlockEntityTypeAddBlocksEvent，只能替换原版的不可变 validBlocks 集合。
 */
@Mixin(BlockEntityType.class)
public interface BlockEntityTypeAccessor {

    @Accessor("validBlocks")
    Set<Block> sino$getValidBlocks();

    @Mutable
    @Accessor("validBlocks")
    void sino$setValidBlocks(Set<Block> validBlocks);
}
