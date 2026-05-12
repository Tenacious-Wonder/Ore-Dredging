package org.oredredging.config;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.jetbrains.annotations.NotNull;
import org.oredredging.OreDredging;
import org.oredredging.config.framework.ConfigMigrator;
import org.oredredging.registry.ModItems;

import java.util.*;

public record LootPoolData(List<PoolEntry> entries) {
    public static final Codec<LootPoolData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.list(PoolEntry.CODEC).fieldOf("entries").forGetter(LootPoolData::entries)
            ).apply(instance, LootPoolData::new)
    );

    public static final LootPoolData DEFAULT = new LootPoolData(List.of(
            new PoolEntry(new ItemStack(ModItems.GOLDEN_BALL), 0.01F, minToTick(60)),
            new PoolEntry(new ItemStack(ModItems.NEPHRITE), 0.02F, minToTick(50)),
            new PoolEntry(new ItemStack(Items.DIAMOND), 0.04F, minToTick(20)),
            new PoolEntry(new ItemStack(Items.EMERALD), 0.033F, minToTick(16)),
            new PoolEntry(new ItemStack(Items.AMETHYST_SHARD), 0.023F, minToTick(10)),
            new PoolEntry(new ItemStack(Items.RAW_COPPER), 0.1F, minToTick(3)),
            new PoolEntry(new ItemStack(Items.RAW_IRON), 0.125F, minToTick(3)),
            new PoolEntry(new ItemStack(Items.RAW_GOLD), 0.05F, minToTick(10)),
            new PoolEntry(new ItemStack(Items.LAPIS_LAZULI), 0.08F, minToTick(7))
    ));

    public LootPoolData(List<PoolEntry> entries) {
        List<PoolEntry> valid = entries.stream()
                .filter(PoolEntry::isValid)
                .toList();
        if (valid.isEmpty()) {
            throw new RuntimeException("Pool entry all are invalid");
        }

        this.entries = valid;
    }

    public static int minToTick(int min) {
        return min * 60 * 20;
    }

    /**
     * 表示一个抽奖池的条目。
     *
     * @param item 条目的目标物品堆栈
     * @param probability 成功选中条目的概率
     * @param cost 完成条目需要花费的成本
     */
    public record PoolEntry(ItemStack item, float probability, int cost) {
        public static final Codec<PoolEntry> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ItemStack.CODEC.fieldOf("item").forGetter(PoolEntry::item),
                        Codec.FLOAT.fieldOf("probability").forGetter(PoolEntry::probability),
                        Codec.INT.fieldOf("cost").forGetter(PoolEntry::cost)
                ).apply(instance, PoolEntry::new)
        );

        /**
         * 验证概率是否合法（0 < probability <= 1）
         *
         * @return 如果概率有效，则为 true，否则为 false
         */
        public boolean isValid() {
            return probability > 0.0f && probability <= 1.0f && cost > 0;
        }

        @Override
        public @NotNull String toString() {
            return item.toString() + "|" + probability + "|" + cost;
        }
    }

    public static ConfigMigrator<LootPoolData> migrator() {
        return (oldJson, oldVersion) -> {
            // 1. 确保旧配置是一个 JSON 对象
            if (!oldJson.isJsonObject()) {
                return DataResult.error(() -> "Expected JSON object, got: " + oldJson);
            }
            JsonObject obj = oldJson.getAsJsonObject();

            // 2. 解析旧条目列表（若字段缺失或解析失败则视为空列表）
            List<PoolEntry> oldEntries = List.of();
            if (obj.has("entries")) {
                DataResult<List<PoolEntry>> parseResult =
                        Codec.list(PoolEntry.CODEC).parse(JsonOps.INSTANCE, obj.get("entries"));
                if (parseResult.result().isPresent()) {
                    oldEntries = parseResult.result().get();
                } else if (parseResult.error().isPresent()) {
                    OreDredging.LOGGER.warn("Failed to parse old LootPool entries: {}",
                            parseResult.error().get().message());
                }
            }

            // 3. 过滤有效条目（概率合法且 cost > 0）
            List<PoolEntry> validOld = oldEntries.stream()
                    .filter(PoolEntry::isValid)
                    .toList();

            // 4. 获取默认条目列表
            List<PoolEntry> defaultEntries = DEFAULT.entries();

            // 5. 合并：保留旧条目的顺序和数值，追加默认中不存在的物品
            //    使用 LinkedHashMap 保证插入顺序，键为物品（Item），值为 PoolEntry
            Map<Item, PoolEntry> mergedMap = new LinkedHashMap<>();
            for (PoolEntry entry : validOld) {
                mergedMap.putIfAbsent(entry.item().getItem(), entry);
            }
            for (PoolEntry entry : defaultEntries) {
                mergedMap.putIfAbsent(entry.item().getItem(), entry);
            }

            List<PoolEntry> mergedEntries = List.copyOf(mergedMap.values());

            // 6. 构建新的 LootPoolData（若合并后为空则回退到默认）
            LootPoolData migrated;
            if (mergedEntries.isEmpty()) {
                migrated = DEFAULT;
            } else {
                migrated = new LootPoolData(mergedEntries);
            }

            return DataResult.success(migrated);
        };
    }
}