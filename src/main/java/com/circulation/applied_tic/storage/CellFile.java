package com.circulation.applied_tic.storage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.zip.CRC32;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;

public class CellFile {

    private static final int MAGIC = 0x41544332;
    private static final int HEADER = Integer.BYTES + CellStats.MAX_TYPES * Long.BYTES;
    private static final int MAX_BYTES = 64 * 1024 * 1024;

    private final Path path;
    private final CRC32 checksum = new CRC32();
    private ByteBuffer image;

    public CellFile(Path path) {
        this.path = path;
    }

    public NBTTagCompound read() throws IOException {
        if (Files.notExists(path)) return null;
        long size = Files.size(path);
        if (size <= HEADER + Integer.BYTES || size > MAX_BYTES) throw new IOException("Invalid cell file size");
        var data = ByteBuffer.wrap(Files.readAllBytes(path));
        if (data.capacity() != size || data.getInt(0) != MAGIC
            || data.getInt(data.capacity() - Integer.BYTES) != crc(data)) {
            throw new IOException("Invalid cell header or checksum");
        }
        var definitions = decode(data);
        image = data;
        return definitions;
    }

    private static NBTTagCompound decode(ByteBuffer data) throws IOException {
        try (var in = new DataInputStream(
            new ByteArrayInputStream(data.array(), HEADER, data.capacity() - HEADER - Integer.BYTES))) {
            var definitions = CompressedStreamTools.func_152456_a(in, new NBTSizeTracker(MAX_BYTES));
            if (in.available() != 0) throw new IOException("Unexpected trailing cell data");
            return definitions;
        }
    }

    public int revision() {
        return image == null ? 0 : image.getInt(image.capacity() - Integer.BYTES);
    }

    public long amount(int slot) {
        return image.getLong(Integer.BYTES + slot * Long.BYTES);
    }

    private int crc(ByteBuffer data) {
        checksum.reset();
        checksum.update(data.array(), 0, data.capacity() - Integer.BYTES);
        return (int) checksum.getValue();
    }

    private ByteBuffer encode(NBTTagCompound definitions) throws IOException {
        var bytes = new ByteArrayOutputStream();
        CompressedStreamTools.write(definitions, new DataOutputStream(bytes));
        if (bytes.size() > MAX_BYTES - HEADER - Integer.BYTES) throw new IOException("Cell file too large");
        var data = ByteBuffer.allocate(HEADER + bytes.size() + Integer.BYTES);
        if (image != null) data.put(image.array(), 0, HEADER);
        data.putInt(0, MAGIC);
        data.position(HEADER);
        data.put(bytes.toByteArray());
        // The NBT reader also limits nesting and allocation overhead. Never commit an unreadable definition.
        decode(data);
        return data;
    }

    public void write(int slot, long amount, NBTTagCompound definitions) throws IOException {
        // Count-only edits reuse the encoded item definitions. The live file is never opened for writing.
        var next = definitions == null ? image : encode(definitions);
        int offset = Integer.BYTES + slot * Long.BYTES;
        long previous = next.getLong(offset);
        int previousCrc = revision();
        next.putLong(offset, amount);
        next.putInt(next.capacity() - Integer.BYTES, crc(next));
        next.rewind();
        try {
            replace(next);
            image = next;
        } catch (IOException | RuntimeException e) {
            next.putLong(offset, previous);
            next.putInt(next.capacity() - Integer.BYTES, previousCrc);
            throw e;
        }
    }

    private void replace(ByteBuffer data) throws IOException {
        if (image == null) Files.createDirectories(path.getParent());
        var temporary = path.resolveSibling(path.getFileName() + "." + UUID.randomUUID() + ".tmp");
        var writer = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try {
            try (writer) {
                while (data.hasRemaining()) {
                    if (writer.write(data) == 0) throw new IOException("Cell file write made no progress");
                }
                writer.force(true);
            }
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }
}
