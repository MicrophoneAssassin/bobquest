package dev.bobquest.bounty;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.bobquest.skill.Skill;

/** A player's jobs: the ones they're on, kept until done or given up, and the ones paid out today. */
public class BountyData {
    /**
     * A job someone is on.
     *
     * @param skill for jobs that take fighting, the skill of the weapon held when one last counted, which gets the XP
     */
    public record Active(BountyJob job, int progress, Optional<Skill> skill) {
        static final Codec<Active> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BountyJob.CODEC.fieldOf("job").forGetter(Active::job),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(Active::progress),
                Skill.CODEC.optionalFieldOf("skill").forGetter(Active::skill)
        ).apply(instance, Active::new));

        public boolean done() {
            return progress >= job.count();
        }
    }

    public static final Codec<BountyData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Active.CODEC.listOf().optionalFieldOf("active", List.of()).forGetter(d -> d.active),
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(d -> d.day),
            Codec.STRING.listOf().optionalFieldOf("paid", List.of()).forGetter(d -> d.paid)
    ).apply(instance, BountyData::new));

    private final List<Active> active;
    private final List<String> paid;
    private long day;

    public BountyData() {
        this(List.of(), 0, List.of());
    }

    private BountyData(List<Active> active, long day, List<String> paid) {
        this.active = new ArrayList<>(active);
        this.day = day;
        this.paid = new ArrayList<>(paid);
    }

    public List<Active> active() {
        return List.copyOf(active);
    }

    /** The job with this id if the player is on it, or null. */
    public Active find(String id) {
        for (Active a : active) {
            if (a.job().id().equals(id)) {
                return a;
            }
        }
        return null;
    }

    /** Whether the player is on this job, or on another day's job for the same place. */
    public boolean isOn(BountyJob job) {
        return active.stream().map(Active::job).anyMatch(a -> a.id().equals(job.id()) || a.place().isPresent() && a.place().equals(job.place()));
    }

    /** Ids of the jobs paid out on {@code today}. */
    public List<String> paidOn(long today) {
        return today == day ? List.copyOf(paid) : List.of();
    }

    public void add(BountyJob job) {
        active.add(new Active(job, 0, Optional.empty()));
    }

    /** Swaps a job for the same one with new progress. */
    void update(Active changed) {
        active.replaceAll(a -> a.job().id().equals(changed.job().id()) ? changed : a);
    }

    boolean remove(String id) {
        return active.removeIf(a -> a.job().id().equals(id));
    }

    void recordPaid(long today, String id) {
        if (today != day) {
            paid.clear();
            day = today;
        }
        paid.add(id);
    }
}
