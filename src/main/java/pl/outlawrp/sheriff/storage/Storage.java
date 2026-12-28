package pl.outlawrp.sheriff.storage;

import java.util.Map;
import java.util.UUID;

/** Wywoływane: loadAll przy starcie, save wyłącznie na wątku I/O. */
public interface Storage {
    Map<UUID, String> loadAll() throws Exception;
    void save(UUID id, String data) throws Exception;
    void close() throws Exception;
}
