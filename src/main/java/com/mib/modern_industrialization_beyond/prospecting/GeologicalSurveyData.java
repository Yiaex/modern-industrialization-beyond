package com.mib.modern_industrialization_beyond.prospecting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Pure read-only geological survey log stored on {@link GeologicalSurveyReportItem}.
 * Records discovered 3x3-chunk vein and fluid reservoir coordinates & analytics; never
 * stores or duplicates physical ores or fluids.
 */
public record GeologicalSurveyData(List<SurveyEntry> entries) {
    public static final int MAX_ENTRIES = 32;
    public static final GeologicalSurveyData EMPTY = new GeologicalSurveyData(List.of());

    public record SurveyEntry(
            String dimension,
            int regionX,
            int regionZ,
            String veinId,
            int minY,
            int maxY,
            int richnessPct,
            String fluidId) {

        public static final Codec<SurveyEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("dimension").forGetter(SurveyEntry::dimension),
                Codec.INT.fieldOf("rx").forGetter(SurveyEntry::regionX),
                Codec.INT.fieldOf("rz").forGetter(SurveyEntry::regionZ),
                Codec.STRING.fieldOf("vein_id").forGetter(SurveyEntry::veinId),
                Codec.INT.fieldOf("min_y").forGetter(SurveyEntry::minY),
                Codec.INT.fieldOf("max_y").forGetter(SurveyEntry::maxY),
                Codec.INT.fieldOf("richness").forGetter(SurveyEntry::richnessPct),
                Codec.STRING.fieldOf("fluid_id").forGetter(SurveyEntry::fluidId))
                .apply(inst, SurveyEntry::new));

        public static final StreamCodec<ByteBuf, SurveyEntry> STREAM_CODEC = StreamCodec.of(
                (buf, e) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.dimension);
                    ByteBufCodecs.VAR_INT.encode(buf, e.regionX);
                    ByteBufCodecs.VAR_INT.encode(buf, e.regionZ);
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.veinId);
                    ByteBufCodecs.VAR_INT.encode(buf, e.minY);
                    ByteBufCodecs.VAR_INT.encode(buf, e.maxY);
                    ByteBufCodecs.VAR_INT.encode(buf, e.richnessPct);
                    ByteBufCodecs.STRING_UTF8.encode(buf, e.fluidId);
                },
                buf -> new SurveyEntry(
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf)));
    }

    public static final Codec<GeologicalSurveyData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            SurveyEntry.CODEC.listOf().fieldOf("entries").forGetter(GeologicalSurveyData::entries))
            .apply(inst, GeologicalSurveyData::new));

    public static final StreamCodec<ByteBuf, GeologicalSurveyData> STREAM_CODEC =
            SurveyEntry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(GeologicalSurveyData::new, GeologicalSurveyData::entries);

    public GeologicalSurveyData withUpserted(SurveyEntry entry) {
        List<SurveyEntry> next = new ArrayList<>();
        for (SurveyEntry existing : entries) {
            if (!(existing.dimension().equals(entry.dimension())
                    && existing.regionX() == entry.regionX()
                    && existing.regionZ() == entry.regionZ())) {
                next.add(existing);
            }
        }
        next.add(entry);
        while (next.size() > MAX_ENTRIES) {
            next.removeFirst();
        }
        return new GeologicalSurveyData(Collections.unmodifiableList(next));
    }
}
