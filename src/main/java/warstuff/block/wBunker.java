package warstuff.block;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Идентификаторы трёх старых ящиков сохранены для загрузки миров до 3.7.0. */
public final class wBunker extends Block {
    public wBunker(Properties properties, int unusedColor) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return null;
    }
}
