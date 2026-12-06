package com.zhouk.realisticgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * 生长计时本体。
 *
 * <p>种下时在区块账本里开一条记录，同时排第一个计划刻。之后每次计划刻到期，
 * 用当前游戏时间减上次结算时间得到增量，季节可长才把增量加进账本，
 * 再按 {@code 累计时间 / 总时间 * 最大阶段} 直接算出该到第几阶。
 *
 * <p>随机刻只负责兜底注册（比如用命令直接放的方块），不参与推进。
 */
public final class GrowthLogic {
    /** 一游戏天的刻数。 */
    private static final long DAY_TICKS = 24000L;
    /** 最长多久结算一次，用来跟上季节切换。 */
    private static final long MAX_INTERVAL = DAY_TICKS;

    private GrowthLogic() {
    }

    /** 目标成熟时间，单位刻；没配置返回 -1。 */
    public static long targetTicks(ResourceLocation id) {
        double days = CropDays.cropDays(id);
        if (days <= 0.0D) {
            days = CropDays.saplingDays(id);
        }
        if (days <= 0.0D) {
            return -1L;
        }
        return Math.max(1L, Math.round(days * DAY_TICKS));
    }

    public static boolean isManaged(BlockState state) {
        return targetTicks(BuiltInRegistries.BLOCK.getKey(state.getBlock())) > 0L;
    }

    /** 有没有 age 属性。树苗没有，骨粉仍走原版。 */
    public static boolean hasAge(BlockState state) {
        return ageProperty(state) != null;
    }

    private static GrowthData dataOf(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        return chunk.getData(RealisticGrowth.GROWTH.get());
    }

    /**
     * 新种下一株作物：覆盖掉旧记录，从这一刻重新计时。
     *
     * <p>收割后留下的记录不会自动清，所以重种时必须重置，否则新苗会继承上一株的进度。
     */
    public static void begin(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isManaged(state)) {
            return;
        }
        GrowthData data = dataOf(level, pos);
        data.remove(pos.asLong());
        data.getOrCreate(pos.asLong(), level.getGameTime());
        scheduleNext(level, pos, state);
    }

    /**
     * 随机刻兜底：受管作物第一次被随机刻碰到时补一条记录。
     *
     * @return true 表示这是受管作物，调用方应当取消原版随机刻
     */
    public static boolean ensureRegistered(ServerLevel level, BlockPos pos, BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        long total = targetTicks(id);
        if (total <= 0L) {
            return false;
        }
        GrowthData data = dataOf(level, pos);
        long now = level.getGameTime();
        if (data.get(pos.asLong()) == null) {
            data.getOrCreate(pos.asLong(), now);
            scheduleNext(level, pos, state);
        }
        return true;
    }

    /**
     * 计划刻到期时的结算。
     *
     * @return true 表示这是受管作物，调用方应当取消原版 tick
     */
    public static boolean onScheduledTick(ServerLevel level, BlockPos pos, BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        long total = targetTicks(id);
        if (total <= 0L) {
            return false;
        }
        GrowthData data = dataOf(level, pos);
        long now = level.getGameTime();
        GrowthRecord record = data.get(pos.asLong());
        if (record == null) {
            record = data.getOrCreate(pos.asLong(), now);
        }

        long delta = now - record.lastCheck;
        record.lastCheck = now;
        if (delta > 0L && SeasonCompat.isFertile(level, pos, id)) {
            record.growTicks += delta;
        }

        IntegerProperty ageProperty = ageProperty(state);
        if (ageProperty == null) {
            // 树苗没有 age，到点直接长成整棵树
            if (state.getBlock() instanceof SaplingBlock sapling) {
                if (record.growTicks >= total) {
                    sapling.advanceTree(level, pos, state, level.getRandom());
                    data.remove(pos.asLong());
                } else {
                    scheduleNext(level, pos, state);
                }
            }
            return true;
        }
        int maxAge = maxAge(ageProperty);
        long step = Math.max(1L, total / Math.max(1, maxAge));
        int timeAge = (int) Math.min(maxAge, record.growTicks / step);
        int targetAge = Math.min(maxAge, timeAge + record.bonusAge);
        int currentAge = state.getValue(ageProperty);

        if (targetAge > currentAge) {
            level.setBlock(pos, state.setValue(ageProperty, targetAge), 2);
            state = level.getBlockState(pos);
        }
        if (targetAge < maxAge) {
            scheduleNext(level, pos, state);
        }
        return true;
    }

    /** 骨粉：不调用原版效果，直接加一阶，并且不占用季节时间。 */
    public static void applyBonemeal(ServerLevel level, BlockPos pos, BlockState state) {
        IntegerProperty ageProperty = ageProperty(state);
        if (ageProperty == null) {
            return;
        }
        GrowthData data = dataOf(level, pos);
        long now = level.getGameTime();
        GrowthRecord record = data.getOrCreate(pos.asLong(), now);
        record.lastCheck = now;
        int maxAge = maxAge(ageProperty);
        int currentAge = state.getValue(ageProperty);
        if (currentAge >= maxAge) {
            return;
        }
        record.bonusAge = Math.min(maxAge - currentAge, record.bonusAge + 1);
        level.setBlock(pos, state.setValue(ageProperty, currentAge + 1), 2);
    }

    /** 方块被破坏或收走时清掉记录。 */
    public static void forget(ServerLevel level, BlockPos pos) {
        dataOf(level, pos).remove(pos.asLong());
    }

    /**
     * 外部手段（浇水、肥料之类）给这株作物补一段有效生长时间。
     *
     * <p>不直接改 age，避免和计时器算出来的阶段打架；补完立刻结算一次。
     *
     * @return false 表示这个位置不是受管作物，调用方应当走自己的逻辑
     */
    public static boolean addGrowthTicks(ServerLevel level, BlockPos pos, long ticks) {
        BlockState state = level.getBlockState(pos);
        long total = targetTicks(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (total <= 0L || ticks <= 0L) {
            return false;
        }
        GrowthData data = dataOf(level, pos);
        GrowthRecord record = data.getOrCreate(pos.asLong(), level.getGameTime());
        record.growTicks = Math.min(total, record.growTicks + ticks);
        record.lastCheck = level.getGameTime();
        onScheduledTick(level, pos, state);
        return true;
    }

    private static void scheduleNext(ServerLevel level, BlockPos pos, BlockState state) {
        long total = targetTicks(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        if (total <= 0L) {
            return;
        }
        IntegerProperty ageProperty = ageProperty(state);
        long delay;
        if (ageProperty == null) {
            // 树苗这类没有阶段，按整天来查
            delay = Math.min(total, MAX_INTERVAL);
        } else {
            int maxAge = Math.max(1, maxAge(ageProperty));
            delay = Math.min(Math.max(1L, total / maxAge), MAX_INTERVAL);
        }
        level.scheduleTick(pos, state.getBlock(), (int) Math.max(1L, delay));
    }

    private static IntegerProperty ageProperty(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty integer && "age".equals(property.getName())) {
                return integer;
            }
        }
        return null;
    }

    private static int maxAge(IntegerProperty property) {
        int max = 0;
        for (int value : property.getPossibleValues()) {
            max = Math.max(max, value);
        }
        return max;
    }
}
