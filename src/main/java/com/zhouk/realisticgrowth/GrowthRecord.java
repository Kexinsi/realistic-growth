package com.zhouk.realisticgrowth;

/**
 * 一株作物的生长账本。
 *
 * <p>{@code growTicks} 是累计的有效生长时间（只在当前季节可长时增加），
 * {@code bonusAge} 是骨粉之类的催熟加成的阶段数，
 * {@code lastCheck} 是上一次结算时的游戏时间，用来算增量。
 */
public final class GrowthRecord {
    public long growTicks;
    public int bonusAge;
    public long lastCheck;

    public GrowthRecord() {
    }

    public GrowthRecord(long now) {
        this.lastCheck = now;
    }
}
