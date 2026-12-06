package dev.sixik.sdmshop2.libs.platform.utils.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Несжатая бинарная форма {@link CompoundTag} для полей {@code byte[]} в пакетах SDMAL
 * (без ограничения размера NBT — аналог прежнего {@code readAnySizeNbt}).
 */
public final class NbtBytes {

    private NbtBytes() {
    }

    public static byte[] write(CompoundTag tag) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            NbtIo.write(tag, output);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return bytes.toByteArray();
    }

    public static CompoundTag read(byte[] data) {
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(data))) {
            //? if >=1.20.2 {
            /*return NbtIo.read(input, NbtAccounter.unlimitedHeap());
            *///?} else {
            return NbtIo.read(input, NbtAccounter.UNLIMITED);
            //?}
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
