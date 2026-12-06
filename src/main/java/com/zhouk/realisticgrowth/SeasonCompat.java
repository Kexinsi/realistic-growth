package com.zhouk.realisticgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/**
 * 软依赖静谧四季：装了就用它的季节判定，没装就当全年都能长。
 *
 * <p>直接反射调 {@code sereneseasons.init.ModFertility.isCropFertile(String, Level, BlockPos)}，
 * 第一个参数是方块 ID 字符串，和它自己 {@code onCropGrowth} 里的写法一致。
 */
public final class SeasonCompat {
    private static boolean resolved;
    private static Method isCropFertile;

    private SeasonCompat() {
    }

    public static boolean isFertile(Level level, BlockPos pos, ResourceLocation id) {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> type = Class.forName("sereneseasons.init.ModFertility");
                isCropFertile = type.getMethod("isCropFertile", String.class, Level.class, BlockPos.class);
            } catch (Throwable ignored) {
                isCropFertile = null;
            }
        }
        if (isCropFertile == null) {
            return true;
        }
        try {
            Object result = isCropFertile.invoke(null, id.toString(), level, pos);
            return !(result instanceof Boolean value) || value;
        } catch (Throwable throwable) {
            return true;
        }
    }
}
