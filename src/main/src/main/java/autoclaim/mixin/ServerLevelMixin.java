package autoclaim.mixin;

import autoclaim.WorkstationClaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "onBlockStateChange", at = @At("TAIL"))
    private void autoclaim$onBlockChange(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        if (oldState.getBlock() != newState.getBlock()) {
            WorkstationClaimer.queue((ServerLevel) (Object) this, pos.immutable());
        }
    }
}
