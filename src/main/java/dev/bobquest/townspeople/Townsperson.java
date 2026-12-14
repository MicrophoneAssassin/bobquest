package dev.bobquest.townspeople;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;

/**
 * Someone living in a claimed town, saved with the town.
 *
 * @param id   also the id of the entity standing in for them
 * @param home where they stand
 */
public record Townsperson(UUID id, TownJob job, String name, BlockPos home) {
    public static final Codec<Townsperson> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(Townsperson::id),
            TownJob.CODEC.fieldOf("job").forGetter(Townsperson::job),
            Codec.STRING.fieldOf("name").forGetter(Townsperson::name),
            BlockPos.CODEC.fieldOf("home").forGetter(Townsperson::home)).apply(i, Townsperson::new));

    public Townsperson withHome(BlockPos pos) {
        return new Townsperson(id, job, name, pos.immutable());
    }

    /** "Marta the Innkeeper". */
    public Component title() {
        return Component.translatable("bobquest.townsperson.title", name, job.displayName());
    }
}
