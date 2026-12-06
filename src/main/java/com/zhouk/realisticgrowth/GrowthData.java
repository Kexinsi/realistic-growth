package com.zhouk.realisticgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.common.util.INBTSerializable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * 挂在区块上的生长账本，一个区块里所有受管作物共用一份。
 *
 * <p>键是 {@link net.minecraft.core.BlockPos#asLong()}，值是那株作物的账本。
 * 几百株的量级，HashMap 足够。
 */
public final class GrowthData implements INBTSerializable<CompoundTag> {
    private final Map<Long, GrowthRecord> records = new HashMap<>();

    public GrowthRecord get(long packedPos) {
        return records.get(packedPos);
    }

    public GrowthRecord getOrCreate(long packedPos, long now) {
        return records.computeIfAbsent(packedPos, key -> new GrowthRecord(now));
    }

    public void remove(long packedPos) {
        records.remove(packedPos);
    }

    public int size() {
        return records.size();
    }

    /**
     * 区块加载时清扫一遍：位置上已经不是受管作物的记录直接删掉。
     *
     * <p>方块被炸掉、被活塞推走、被命令替换这些情况不会触发破坏事件，
     * 记录会一直留着，靠这次清扫兜底。
     */
    public void prune(ChunkAccess chunk) {
        Iterator<Map.Entry<Long, GrowthRecord>> iterator = records.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, GrowthRecord> entry = iterator.next();
            BlockPos pos = BlockPos.of(entry.getKey());
            if (!GrowthLogic.isManaged(chunk.getBlockState(pos))) {
                iterator.remove();
            }
        }
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, GrowthRecord> entry : records.entrySet()) {
            GrowthRecord record = entry.getValue();
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", entry.getKey());
            tag.putLong("grow", record.growTicks);
            tag.putInt("bonus", record.bonusAge);
            tag.putLong("last", record.lastCheck);
            list.add(tag);
        }
        CompoundTag root = new CompoundTag();
        root.put("records", list);
        return root;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag root) {
        records.clear();
        ListTag list = root.getList("records", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            GrowthRecord record = new GrowthRecord();
            record.growTicks = tag.getLong("grow");
            record.bonusAge = tag.getInt("bonus");
            record.lastCheck = tag.getLong("last");
            records.put(tag.getLong("pos"), record);
        }
    }
}
