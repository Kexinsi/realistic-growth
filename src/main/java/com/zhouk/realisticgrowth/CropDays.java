package com.zhouk.realisticgrowth;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 从 jar 内置的 {@code data/realistic_growth/crop_days.json} 读目标生长天数。
 *
 * <p>键是方块 ID，值是目标游戏天数。现实天数按 96/365 换算成游戏天
 * （Serene Seasons 一年 96 天）。
 */
public final class CropDays {
    private static final Logger LOGGER = LoggerFactory.getLogger("realistic-growth");
    private static final String RESOURCE = "/data/realistic_growth/crop_days.json";

    private static final Map<ResourceLocation, Double> CROPS = new HashMap<>();
    private static final Map<ResourceLocation, Double> SAPLINGS = new HashMap<>();

    private CropDays() {
    }

    public static void load() {
        CROPS.clear();
        SAPLINGS.clear();
        try (InputStream stream = CropDays.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                LOGGER.warn("找不到 {}，模组不会生效", RESOURCE);
                return;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            readSection(root, "crops", CROPS);
            readSection(root, "saplings", SAPLINGS);
            LOGGER.info("载入作物 {} 个、树苗 {} 个", CROPS.size(), SAPLINGS.size());
        } catch (Exception exception) {
            LOGGER.error("读取 {} 失败", RESOURCE, exception);
        }
    }

    private static void readSection(JsonObject root, String name, Map<ResourceLocation, Double> target) {
        JsonObject section = root.getAsJsonObject(name);
        if (section == null) {
            return;
        }
        for (Map.Entry<String, com.google.gson.JsonElement> entry : section.entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
            if (id == null) {
                continue;
            }
            double days = entry.getValue().getAsDouble();
            if (days > 0) {
                target.put(id, days);
            }
        }
    }

    /** 目标游戏天数，没配置返回 -1 */
    public static double cropDays(ResourceLocation id) {
        return CROPS.getOrDefault(id, -1.0D);
    }

    /** 目标游戏天数，没配置返回 -1 */
    public static double saplingDays(ResourceLocation id) {
        return SAPLINGS.getOrDefault(id, -1.0D);
    }
}
