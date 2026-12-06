package com.zhouk.realisticgrowth;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.common.util.INBTSerializable;

import java.util.HashMap;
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
