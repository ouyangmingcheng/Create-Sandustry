package com.minechai.create_sandustry.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.neoforged.fml.loading.LoadingModList;

/** The upstream 2.1.4b release reports 2.1.4. in its metadata. Pin the actual distribution. */
final class DroneShaftSupport {
    private static final String SHA256 = "4aee9a1af2754609ab31bfebf13dc0d7d648e61e440232dbf9bb3459941e23d5";
    private static Boolean available;

    private DroneShaftSupport() {}

    static synchronized boolean isAvailable() {
        if (available == null) {
            available = matchesDistribution();
        }
        return available;
    }

    private static boolean matchesDistribution() {
        var file = LoadingModList.get().getModFileById("create_sa");
        if (file == null) {
            return false;
        }
        try (InputStream input = Files.newInputStream(file.getFile().getFilePath())) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (DigestInputStream stream = new DigestInputStream(input, digest)) {
                stream.transferTo(OutputStream.nullOutputStream());
            }
            return SHA256.equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException exception) {
            return false;
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
