package com.libra.repository;

import com.libra.exception.LibraryException;
import com.libra.model.Identifiable;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * One generic class stores every entity type (Book, Loan, Fine ...) in its own file.
 * All records are kept in memory for speed and written to disk on every change.
 * The file is written to a temporary name first and then moved, so a crash cannot leave a half-written file.
 */
public class Repository<T extends Identifiable & Serializable> {
    private final Path file;
    private final Map<Integer, T> items = new ConcurrentHashMap<>();
    private int lastId = 0;

    public Repository(Path directory, String name) {
        this.file = directory.resolve(name + ".dat");
        load();
    }

    @SuppressWarnings("unchecked")
    private void load() {
        if (!Files.exists(file)) return;
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            List<T> list = (List<T>) in.readObject();
            for (T item : list) {
                items.put(item.getId(), item);
                lastId = Math.max(lastId, item.getId());
            }
        } catch (IOException | ClassNotFoundException e) {
            throw new LibraryException("Could not read data file " + file.getFileName() + ": " + e.getMessage());
        }
    }

    public synchronized int nextId() { return ++lastId; }

    public synchronized T save(T item) {
        items.put(item.getId(), item);
        persist();
        return item;
    }

    public synchronized void delete(int id) {
        items.remove(id);
        persist();
    }

    public Optional<T> findById(int id) { return Optional.ofNullable(items.get(id)); }

    public List<T> findAll() {
        List<T> all = new ArrayList<>(items.values());
        all.sort(Comparator.comparingInt(Identifiable::getId));
        return all;
    }

    public List<T> find(Predicate<T> filter) { return findAll().stream().filter(filter).toList(); }
    public int count() { return items.size(); }

    private synchronized void persist() {
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                out.writeObject(new ArrayList<>(items.values()));
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new LibraryException("Could not save data file " + file.getFileName() + ": " + e.getMessage());
        }
    }
}
