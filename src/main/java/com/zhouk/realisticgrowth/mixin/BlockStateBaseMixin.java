package com.zhouk.realisticgrowth.mixin;

import com.zhouk.realisticgrowth.GrowthLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 两个入口：随机刻只用来补注册漏网作物，计划刻负责真正的推进。
 *
 * <p>受管作物的原版处理一律取消，生长全部由 {@link GrowthLogic} 接管。
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void realisticgrowth$randomTick(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        BlockState state = (BlockState) (Object) this;
        if (GrowthLogic.ensureRegistered(level, pos, state)) {
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void realisticgrowth$tick(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        BlockState state = (BlockState) (Object) this;
        if (GrowthLogic.onScheduledTick(level, pos, state)) {
            callback.cancel();
        }
    }
}
