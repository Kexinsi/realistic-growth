package com.zhouk.realisticgrowth;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * 更加真实的生长周期。
 *
 * <p>作物和树苗的目标天数写在 jar 内置的 {@code crop_days.json} 里。
 * 种下时按目标天数排计划刻，之后按游戏时间推进阶段，不再靠随机刻掷骰子；
 * 季节不可长的那段时间不计入有效生长期，所以冬天是停表的。
 */
@Mod(RealisticGrowth.MOD_ID)
public final class RealisticGrowth {
    public static final String MOD_ID = "realistic_growth";

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);

    /** 挂在每个区块上的生长账本。 */
    public static final Supplier<AttachmentType<GrowthData>> GROWTH =
            ATTACHMENTS.register("growth", () -> AttachmentType.serializable(GrowthData::new).build());

    public RealisticGrowth(IEventBus modBus) {
        CropDays.load();
        ATTACHMENTS.register(modBus);

        NeoForge.EVENT_BUS.addListener(this::onPlace);
        NeoForge.EVENT_BUS.addListener(this::onBonemeal);
        NeoForge.EVENT_BUS.addListener(this::onBlockBreak);
    }

    private void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GrowthLogic.begin(level, event.getPos(), event.getPlacedBlock());
        }
    }

    private void onBonemeal(BonemealEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!GrowthLogic.isManaged(event.getState())) {
            return;
        }
        // 原版骨粉会随机跳 2 到 5 阶，这里接管成固定一阶，避免绕过计时
        event.setCanceled(true);
        GrowthLogic.applyBonemeal(level, event.getPos(), event.getState());
    }

    private void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            GrowthLogic.forget(level, event.getPos());
        }
    }
}
