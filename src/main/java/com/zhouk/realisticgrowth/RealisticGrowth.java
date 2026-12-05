package com.zhouk.realisticgrowth;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * 更加真实的生长周期。
 *
 * <p>把作物的成熟时间拉到现实周期（按 96/365 折算成游戏天）。
 * 做法是概率放行：原版每次随机 tick 决定要长的时候，这里再掷一次骰子，
 * 掷不中就不长。目标天数是 N，放行概率就是 1/N。
 *
 * <p>树苗没有 age，走不到这个事件，由 {@code SaplingBlockMixin} 单独处理。
 */
@Mod(RealisticGrowth.MOD_ID)
public final class RealisticGrowth {
    public static final String MOD_ID = "realistic_growth";

    public RealisticGrowth(IEventBus modBus) {
        CropDays.load();
        NeoForge.EVENT_BUS.addListener(this::onCropGrow);
    }

    private void onCropGrow(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        double days = CropDays.cropDays(id);
        if (days <= 0.0D) {
            return;
        }
        // 原版大约 1 游戏天成熟，目标 N 天，就只放行 1/N 次
        double chance = 1.0D / days;
        if (level.getRandom().nextDouble() > chance) {
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }
}
