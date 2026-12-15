package edu.estu.bim2005.repo;

import edu.estu.bim2005.exceptions.StorageException;
import edu.estu.bim2005.exceptions.ValidationException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;


public class JdbcRepository<T> implements Repository<T, Integer> {

    @FunctionalInterface
    public interface RowMapper<E> {
        E map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface ParameterBinder<E> {
        void bind(PreparedStatement ps, E entity) throws SQLException;
    }

    private final Database database;
    private final String table;
    private final int columnCount;
    private final RowMapper<T> rowMapper;
    private final ParameterBinder<T> binder;
    private final Function<T, Integer> idExtractor;
    private final BiFunction<T, Integer, T> idAssigner;
    private final AtomicInteger idSequence = new AtomicInteger(0);

    private final String selectByIdSql;
    private final String selectAllSql;
    private final String insertSql;
    private final String updateSql;
    private final String deleteSql;
    private final String existsSql;
    private final String countSql;

    public JdbcRepository(
            Database database,
            String table,
            List<String> columns,
            String createTableSql,
            RowMapper<T> rowMapper,
            ParameterBinder<T> binder,
            Function<T, Integer> idExtractor,
            BiFunction<T, Integer, T> idAssigner) {
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("At least one non-ID column is needed.");
        }
        this.database = database;
        this.table = table;
        this.columnCount = columns.size();
        this.rowMapper = rowMapper;
        this.binder = binder;
        this.idExtractor = idExtractor;
        this.idAssigner = idAssigner;

        String columnList = String.join(", ", columns);
        String placeholders = String.join(", ", Collections.nCopies(columnCount, "?"));
        String assignments = columns.stream().map(c -> c + " = ?").collect(Collectors.joining(", "));

        this.selectByIdSql = "SELECT id, " + columnList + " FROM " + table + " WHERE id = ?";
        this.selectAllSql = "SELECT id, " + columnList + " FROM " + table + " ORDER BY id";
        this.insertSql = "INSERT INTO " + table + " (" + columnList + ", id) VALUES (" + placeholders + ", ?)";
        this.updateSql = "UPDATE " + table + " SET " + assignments + " WHERE id = ?";
        this.deleteSql = "DELETE FROM " + table + " WHERE id = ?";
        this.existsSql = "SELECT 1 FROM " + table + " WHERE id = ?";
        this.countSql = "SELECT COUNT(*) FROM " + table;

        database.execute(createTableSql);
        this.idSequence.set(loadMaxId());
    }

    private int loadMaxId() {
        synchronized (database) {
            try (PreparedStatement ps = prepare("SELECT COALESCE(MAX(id), 0) FROM " + table);
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            } catch (SQLException e) {
                throw failure("reading the highest id", e);
            }
        }
    }

    private PreparedStatement prepare(String sql) throws SQLException {
        return database.connection().prepareStatement(sql);
    }

    private StorageException failure(String action, SQLException e) {
        return new StorageException("Database error while " + action + " (" + table + "): " + e.getMessage(), e);
    }

    @Override
    public T save(T entity) {
        if (entity == null) {
            throw new ValidationException("Cannot save a null record.");
        }

        Integer currentId = idExtractor.apply(entity);
        boolean isNew = currentId == null || currentId <= 0;
        T toStore;
        int finalId;

        if (isNew) {
            finalId = idSequence.incrementAndGet();
            toStore = idAssigner.apply(entity, finalId);
        } else {
            finalId = currentId;
            toStore = entity;
            idSequence.accumulateAndGet(finalId, Math::max);
        }

        synchronized (database) {
            try {
                if (isNew || update(toStore, finalId) == 0) {
                    insert(toStore, finalId);
                }
            } catch (SQLException e) {
                throw failure("saving a record", e);
            }
        }
        return toStore;
    }

    private int update(T entity, int id) throws SQLException {
        try (PreparedStatement ps = prepare(updateSql)) {
            binder.bind(ps, entity);
            ps.setInt(columnCount + 1, id);
            return ps.executeUpdate();
        }
    }

    private void insert(T entity, int id) throws SQLException {
        try (PreparedStatement ps = prepare(insertSql)) {
            binder.bind(ps, entity);
            ps.setInt(columnCount + 1, id);
            ps.executeUpdate();
        }
    }

    @Override
    public Optional<T> findById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        synchronized (database) {
            try (PreparedStatement ps = prepare(selectByIdSql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(rowMapper.map(rs)) : Optional.empty();
                }
            } catch (SQLException e) {
                throw failure("finding a record", e);
            }
        }
    }

    @Override
    public List<T> findAll() {
        synchronized (database) {
            try (PreparedStatement ps = prepare(selectAllSql);
                 ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(rowMapper.map(rs));
                }
                return result;
            } catch (SQLException e) {
                throw failure("listing records", e);
            }
        }
    }

    @Override
    public boolean deleteById(Integer id) {
        if (id == null) {
            return false;
        }
        synchronized (database) {
            try (PreparedStatement ps = prepare(deleteSql)) {
                ps.setInt(1, id);
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                throw failure("deleting a record", e);
            }
        }
    }

    @Override
    public boolean existsById(Integer id) {
        if (id == null) {
            return false;
        }
        synchronized (database) {
            try (PreparedStatement ps = prepare(existsSql)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            } catch (SQLException e) {
                throw failure("checking a record", e);
            }
        }
    }

    @Override
    public long count() {
        synchronized (database) {
            try (PreparedStatement ps = prepare(countSql);
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            } catch (SQLException e) {
                throw failure("counting records", e);
            }
        }
    }
}
