package com.zhouk.realisticgrowth.mixin;

import com.zhouk.realisticgrowth.CropDays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 树苗没有 age 属性，原版随机 tick 里直接生成整棵树，
 * 拦不到 CropGrowEvent，只能在这里压概率。
 */
@Mixin(SaplingBlock.class)
public abstract class SaplingBlockMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void realisticgrowth$slowGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo callback) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        double days = CropDays.saplingDays(id);
        if (days <= 0.0D) {
            return;
        }
        // 原版树苗大约 0.25 游戏天（几分钟）长成，按同样比例压
        double chance = 0.25D / days;
        if (random.nextDouble() > chance) {
            callback.cancel();
        }
    }
}
