package pl.outlawrp.sheriff.storage;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class YamlStorage implements Storage {
    private final File folder;

    public YamlStorage(File folder) {
        this.folder = folder;
        folder.mkdirs();
    }

    @Override
    public Map<UUID, String> loadAll() throws IOException {
        Map<UUID, String> out = new HashMap<>();
        File[] files = folder.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) return out;
        for (File f : files) {
            out.put(UUID.fromString(f.getName().replace(".yml", "")), Files.readString(f.toPath(), StandardCharsets.UTF_8));
        }
        return out;
    }

    @Override
    public void save(UUID id, String data) throws IOException {
        // zapis przez plik tymczasowy, żeby pełny dysk nie wyzerował danych
        File tmp = new File(folder, id + ".tmp");
        Files.writeString(tmp.toPath(), data, StandardCharsets.UTF_8);
        Files.move(tmp.toPath(), new File(folder, id + ".yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public void close() {}
}
