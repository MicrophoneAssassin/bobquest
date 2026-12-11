package dev.bobquest.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How many emeralds a player has sold at coin exchanges today. A day is 24000 game ticks
 * of world time that {@code /time set} can't rewind.
 */
public class ExchangeData {
    public static final Codec<ExchangeData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(d -> d.day),
            Codec.INT.optionalFieldOf("sold", 0).forGetter(d -> d.sold)
    ).apply(instance, ExchangeData::new));

    private long day;
    private int sold;

    public ExchangeData() {
    }

    private ExchangeData(long day, int sold) {
        this.day = day;
        this.sold = sold;
    }

    /** Emeralds sold on {@code today}. */
    public int soldOn(long today) {
        return today == day ? sold : 0;
    }

    public void recordSale(long today, int emeralds) {
        sold = soldOn(today) + emeralds;
        day = today;
    }
}
