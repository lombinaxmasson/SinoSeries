package games.moegirl.sinocraft.sinobrush.drawing;

import games.moegirl.sinocraft.sinobrush.SBRConstants;
import games.moegirl.sinocraft.sinobrush.item.component.Drawing;
import games.moegirl.sinocraft.sinocore.data.migratable.IDataMigratable;
import games.moegirl.sinocraft.sinocore.data.serializable.ICompoundTagSerializable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;

public class MutableDrawing implements ICompoundTagSerializable, IDataMigratable<Void, Void> {
    public static final MutableDrawing EMPTY = new MutableDrawing();

    public static final StreamCodec<RegistryFriendlyByteBuf, MutableDrawing> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public @NotNull MutableDrawing decode(RegistryFriendlyByteBuf buf) {
            return new MutableDrawing(ByteBufCodecs.VAR_INT.decode(buf),
                    ComponentSerialization.STREAM_CODEC.decode(buf),
                    ComponentSerialization.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_LONG.decode(buf),
                    ByteBufCodecs.BYTE_ARRAY.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, MutableDrawing drawing) {
            ByteBufCodecs.VAR_INT.encode(buf, drawing.getVersion().getVersion());
            ComponentSerialization.STREAM_CODEC.encode(buf, drawing.getTitle());
            ComponentSerialization.STREAM_CODEC.encode(buf, drawing.getAuthor());
            ByteBufCodecs.VAR_LONG.encode(buf, drawing.getDate());
            ByteBufCodecs.BYTE_ARRAY.encode(buf, drawing.getPixels());
            ByteBufCodecs.VAR_INT.encode(buf, drawing.getWidth());
            ByteBufCodecs.VAR_INT.encode(buf, drawing.getHeight());
            ByteBufCodecs.VAR_INT.encode(buf, drawing.getPaperColor());
            ByteBufCodecs.VAR_INT.encode(buf, drawing.getInkColor());
        }
    };

    private DrawingVersion version = DrawingVersion.latest();

    private Component title = Component.translatable(SBRConstants.Translation.DRAWING_TITLE_UNKNOWN);
    private Component author = Component.translatable(SBRConstants.Translation.DRAWING_AUTHOR_UNKNOWN);

    private long date = 1680220800;   // 2023.3.31 8:00 by default.

    private byte[] pixels;

    private int width;
    private int height;

    private int paperColor = SBRConstants.COLOR_WHITE;
    private int inkColor = SBRConstants.COLOR_BLACK;

    public MutableDrawing() {
        this(SBRConstants.DRAWING_MIN_LENGTH, SBRConstants.DRAWING_MIN_LENGTH);
    }

    public MutableDrawing(int width, int height) {
        if (!SBRConstants.isValidDrawingSize(width, height)) {
            throw new IllegalArgumentException("Invalid drawing size: " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.pixels = new byte[width * height];
    }

    public MutableDrawing(int version, Component title, Component author,
                   long date, byte[] pixels,
                   int width, int height,
                   int paperColor, int inkColor) {
        replacePixels(width, height, pixels);
        this.version = DrawingVersion.from(version);
        this.title = title;
        this.author = author;
        this.date = date;
        this.paperColor = paperColor;
        this.inkColor = inkColor;
    }

    // <editor-fold desc="Getter and Setter.">

    public DrawingVersion getVersion() {
        return version;
    }

    public void setVersion(DrawingVersion version) {
        this.version = version;
    }

    public Component getTitle() {
        return title;
    }

    public void setTitle(Component title) {
        this.title = title;
    }

    public void setTitle(String title) {
        setTitle(Component.literal(title));
    }

    public Component getAuthor() {
        return author;
    }

    public void setAuthor(Component author) {
        this.author = author;
    }

    public void setAuthor(Player author) {
        setAuthor(author.getDisplayName());
    }

    public long getDate() {
        return date;
    }

    public ZonedDateTime getZonedDate() {
        var instant = Instant.ofEpochSecond(getDate());
        return ZonedDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    public void setDate(long date) {
        this.date = date;
    }

    public void setZonedDate(ZonedDateTime date) {
        setDate(date.toEpochSecond());
    }

    public byte[] getPixels() {
        return pixels;
    }

    public byte getPixel(int index) {
        if (index < 0 || index >= pixels.length) {
            return 0;
        }

        return pixels[index];
    }

    public byte getPixel(int x, int y) {
        return getPixel(DrawingPixels.index(x, y, width, height));
    }

    public void setPixels(byte[] pixels) {
        replacePixels(width, height, pixels);
    }

    public void setPixel(int index, byte value) {
        if (value > SBRConstants.DRAWING_COLOR_MAX) {
            throw new IllegalArgumentException("Value out of colors max bound: " + value);
        }

        if (value < SBRConstants.DRAWING_COLOR_MIN) {
            throw new IllegalArgumentException("Value out of colors min bound: " + value);
        }

        if (index < 0 || index >= pixels.length) {
            throw new IllegalArgumentException("Index out of pixels bound: " + index);
        }

        pixels[index] = value;
    }

    public void setPixel(int x, int y, byte value) {
        setPixel(DrawingPixels.index(x, y, width, height), value);
    }

    public boolean isEmpty() {
        for (var l : pixels) {
            if (l != 0) {
                return false;
            }
        }

        return true;
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int w) {
        resize(w, height);
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int h) {
        resize(width, h);
    }

    public void resize(int w, int h) {
        if (!SBRConstants.isValidDrawingSize(w, h)) {
            throw new IllegalArgumentException("Invalid drawing size: " + w + "x" + h);
        }
        if (w == width && h == height) {
            return;
        }

        var resized = new byte[w * h];
        int copyWidth = Math.min(w, width);
        int copyHeight = Math.min(h, height);
        for (int x = 0; x < copyWidth; x++) {
            System.arraycopy(pixels, DrawingPixels.index(x, 0, width, height),
                    resized, DrawingPixels.index(x, 0, w, h), copyHeight);
        }

        pixels = resized;
        width = w;
        height = h;
    }

    private void replacePixels(int width, int height, byte[] pixels) {
        if (!SBRConstants.isValidDrawingSize(width, height)) {
            throw new IllegalArgumentException("Invalid drawing size: " + width + "x" + height);
        }
        this.pixels = Arrays.copyOf(pixels, width * height);
        this.width = width;
        this.height = height;
    }

    public int getPaperColor() {
        return paperColor;
    }

    public void setPaperColor(int paperColor) {
        this.paperColor = paperColor;
    }

    public int getInkColor() {
        return inkColor;
    }

    public void setInkColor(int inkColor) {
        this.inkColor = inkColor;
    }

    public void clear() {
        Arrays.fill(pixels, (byte) 0);
    }

    // </editor-fold>

    @Override
    public void readFromCompound(CompoundTag tag, HolderLookup.Provider registries) {
        var version = tag.getInt(SBRConstants.TagName.DRAWING_VERSION);
        setVersion(DrawingVersion.from(version));

        var titleJson = tag.getString(SBRConstants.TagName.DRAWING_TITLE);
        var title = Component.Serializer.fromJson(titleJson, registries);
        if (title != null) {
            setTitle(title);
        }

        var authorJson = tag.getString(SBRConstants.TagName.DRAWING_AUTHOR);
        var author = Component.Serializer.fromJson(authorJson, registries);
        if (author != null) {
            setAuthor(author);
        }

        var date = tag.getLong(SBRConstants.TagName.DRAWING_DATE);
        if (date != 0) {
            setDate(date);
        }

        var size = tag.getCompound(SBRConstants.TagName.DRAWING_SIZE);
        var x = size.getInt(SBRConstants.TagName.DRAWING_SIZE_X);
        var y = size.getInt(SBRConstants.TagName.DRAWING_SIZE_Y);
        replacePixels(x == 0 ? width : x, y == 0 ? height : y,
                tag.getByteArray(SBRConstants.TagName.DRAWING_PIXELS));

        var color = tag.getCompound(SBRConstants.TagName.DRAWING_COLOR);
        var paper = color.getInt(SBRConstants.TagName.DRAWING_COLOR_PAPER);
        setPaperColor(paper);
        var ink = color.getInt(SBRConstants.TagName.DRAWING_COLOR_INK);
        setInkColor(ink);
    }

    @Override
    public CompoundTag writeToCompound(HolderLookup.Provider registries) {
        var tag = new CompoundTag();

        tag.putInt(SBRConstants.TagName.DRAWING_VERSION, getVersion().getVersion());
        tag.putString(SBRConstants.TagName.DRAWING_TITLE, Component.Serializer.toJson(getTitle(), registries));
        tag.putString(SBRConstants.TagName.DRAWING_AUTHOR, Component.Serializer.toJson(getAuthor(), registries));
        tag.putLong(SBRConstants.TagName.DRAWING_DATE, getDate());

        var size = new CompoundTag();
        size.putInt(SBRConstants.TagName.DRAWING_SIZE_X, getWidth());
        size.putInt(SBRConstants.TagName.DRAWING_SIZE_Y, getHeight());
        tag.put(SBRConstants.TagName.DRAWING_SIZE, size);

        tag.putByteArray(SBRConstants.TagName.DRAWING_PIXELS, pixels.clone());

        var color = new CompoundTag();
        color.putInt(SBRConstants.TagName.DRAWING_COLOR_PAPER, getPaperColor());
        color.putInt(SBRConstants.TagName.DRAWING_COLOR_INK, getInkColor());
        tag.put(SBRConstants.TagName.DRAWING_COLOR, color);

        return tag;
    }

    @Override
    public Void up() {
        return null;
    }

    @Override
    public Void down() {
        return null;
    }

    public Drawing toImmutable() {
        return new Drawing(version.getVersion(), title, author, date, pixels.clone(), width, height, paperColor, inkColor);
    }
}
