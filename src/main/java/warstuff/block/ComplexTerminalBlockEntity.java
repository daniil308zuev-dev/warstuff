package warstuff.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import warstuff.registry.WBlockEntities;

/** Хранит PIN-код связанного сейфа для терминала серверной или командного центра. */
public final class ComplexTerminalBlockEntity extends BlockEntity {
    private String safeCode = "0451";

    public ComplexTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(WBlockEntities.COMPLEX_TERMINAL.get(), pos, state);
    }

    public void setSafeCode(String code) {
        if (code != null && code.length() == 4) {
            this.safeCode = code;
            setChanged();
        }
    }

    public String safeCode() {
        return safeCode;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("SafeCode", safeCode);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        String loaded = tag.getString("SafeCode");
        if (loaded.length() == 4) {
            safeCode = loaded;
        }
    }
}
