package edu.estu.bim2005.repo;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import edu.estu.bim2005.exceptions.StorageException;
import edu.estu.bim2005.exceptions.ValidationException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;

public class FileRepository<T> implements Repository<T, Integer> {

    private final Path filePath;
    private final ObjectMapper objectMapper;
    private final JavaType listType;
    private final Function<T, Integer> idExtractor;
    private final BiFunction<T, Integer, T> idAssigner;

    private final Map<Integer, T> store = new ConcurrentHashMap<>();
    private final AtomicInteger idSequence = new AtomicInteger(0);
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public FileRepository(
            Path filePath, Class<T> entityClass,
            Function<T, Integer> idExtractor,
            BiFunction<T, Integer, T> idAssigner) {
        this.filePath = filePath;
        this.idExtractor = idExtractor;
        this.idAssigner = idAssigner;

        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(SerializationFeature.INDENT_OUTPUT);

        this.listType = objectMapper.getTypeFactory()
                .constructCollectionType(List.class, entityClass);

        loadFromFile();
    }

    private void loadFromFile() {
        try {
            if (filePath.getParent() != null) {
                Files.createDirectories(filePath.getParent());
            }
            if (Files.notExists(filePath) || Files.size(filePath) == 0) {
                return;
            }

            try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
                List<T> loaded = objectMapper.readValue(reader, listType);
                int maxId = 0;
                if (loaded != null) {
                    for (T entity : loaded) {
                        Integer id = idExtractor.apply(entity);
                        if (id == null || id <= 0) {
                            throw new StorageException("Invalid record in " + filePath
                                    + ": every stored record needs a positive id.");
                        }
                        store.put(id, entity);
                        if (id > maxId)
                            maxId = id;
                    }
                }
                idSequence.set(maxId);
            }
        } catch (IOException e) {
            throw new StorageException("Failed to load records from " + filePath, e);
        }
    }

    /** Writes all records to a temp file, then atomically moves it over the real file. */
    public synchronized void flush() {
        Path temp = null;
        try {
            Path directory = filePath.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            temp = Files.createTempFile(directory, filePath.getFileName() + "-", ".tmp");

            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                objectMapper.writeValue(writer, findAll());
            }

            try {
                Files.move(temp, filePath, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, filePath,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            temp = null; // moved successfully, nothing to clean up
        } catch (IOException e) {
            throw new StorageException("Failed to write records to " + filePath, e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // the original data file is untouched, so nothing more to do
                }
            }
        }
    }

    /** Writes the file only if something changed since the last successful write. */
    public synchronized void flushIfDirty() {
        if (dirty.compareAndSet(true, false)) {
            try {
                flush();
            } catch (StorageException e) {
                dirty.set(true); // keep the change pending so the next cycle retries
                throw e;
            }
        }
    }

    @Override
    public T save(T entity) {
        if (entity == null)
            throw new ValidationException("Cannot save a null record.");

        Integer currentId = idExtractor.apply(entity);

        T toStore;
        int finalId;

        if (currentId == null || currentId <= 0) {
            finalId = idSequence.incrementAndGet();
            toStore = idAssigner.apply(entity, finalId);
        }
        else {
            finalId = currentId;
            toStore = entity;
            idSequence.accumulateAndGet(finalId, Math::max);
        }

        store.put(finalId, toStore);
        dirty.set(true);
        return toStore;
    }

    @Override
    public Optional<T> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        List<T> list = new ArrayList<>(store.values());
        list.sort(Comparator.comparingInt(e -> {
            Integer id = idExtractor.apply(e);
            return id != null ? id : 0;
        }));
        return list;
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        boolean removed = store.remove(id) != null;
        if (removed) {
            dirty.set(true);
        }
        return removed;
    }

    @Override
    public boolean existsById(Integer id) {
        return id != null && store.containsKey(id);
    }

    @Override
    public long count() {
        return store.size();
    }
}