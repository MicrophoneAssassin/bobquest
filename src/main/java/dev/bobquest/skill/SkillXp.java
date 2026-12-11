package dev.bobquest.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Data map value: breaking this block gives {@code xp} in {@code skill}. */
public record SkillXp(Skill skill, int xp) {
    public static final Codec<SkillXp> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Skill.CODEC.fieldOf("skill").forGetter(SkillXp::skill),
            Codec.intRange(0, 100_000).fieldOf("xp").forGetter(SkillXp::xp)
    ).apply(instance, SkillXp::new));
}
