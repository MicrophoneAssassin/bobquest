package dev.bobquest.journal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** What a player wrote in their own journal: map pins, and notes with the last edited first. */
public class PagesData {
    public static final int MAX_PINS = 100;
    public static final int MAX_NOTES = 50;
    public static final int MAX_PIN_NAME = 32;
    public static final int MAX_NOTE = 1000;

    public record Pin(int id, String name, PinColor color, ResourceKey<Level> dimension, BlockPos pos) {
        static final Codec<Pin> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Pin::id),
                Codec.STRING.fieldOf("name").forGetter(Pin::name),
                PinColor.CODEC.optionalFieldOf("color", PinColor.YELLOW).forGetter(Pin::color),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Pin::dimension),
                BlockPos.CODEC.fieldOf("pos").forGetter(Pin::pos)).apply(i, Pin::new));
    }

    public record Note(int id, String text) {
        static final Codec<Note> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Note::id),
                Codec.STRING.fieldOf("text").forGetter(Note::text)).apply(i, Note::new));
    }

    public static final Codec<PagesData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("next_id", 1).forGetter(d -> d.nextId),
            Pin.CODEC.listOf().optionalFieldOf("pins", List.of()).forGetter(d -> List.copyOf(d.pins)),
            Note.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(d -> List.copyOf(d.notes))).apply(i, PagesData::new));

    /** Pins and notes share ids, which start at 1 and are never used again. */
    private int nextId;
    private final List<Pin> pins;
    private final List<Note> notes;

    public PagesData() {
        this(1, List.of(), List.of());
    }

    private PagesData(int nextId, List<Pin> pins, List<Note> notes) {
        this.nextId = nextId;
        this.pins = new ArrayList<>(pins);
        this.notes = new ArrayList<>(notes);
    }

    public List<Pin> pins() {
        return Collections.unmodifiableList(pins);
    }

    public List<Note> notes() {
        return Collections.unmodifiableList(notes);
    }

    void addPin(String name, PinColor color, ResourceKey<Level> dimension, BlockPos pos) {
        pins.add(new Pin(nextId++, name, color, dimension, pos.immutable()));
    }

    boolean editPin(int id, String name, PinColor color) {
        for (int i = 0; i < pins.size(); i++) {
            Pin pin = pins.get(i);
            if (pin.id() == id) {
                pins.set(i, new Pin(id, name.isEmpty() ? pin.name() : name, color, pin.dimension(), pin.pos()));
                return true;
            }
        }
        return false;
    }

    boolean removePin(int id) {
        return pins.removeIf(p -> p.id() == id);
    }

    void addNote(String text) {
        notes.addFirst(new Note(nextId++, text));
    }

    boolean editNote(int id, String text) {
        if (!removeNote(id)) {
            return false;
        }
        notes.addFirst(new Note(id, text));
        return true;
    }

    boolean removeNote(int id) {
        return notes.removeIf(n -> n.id() == id);
    }
}
