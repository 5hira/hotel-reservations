package edu.estu.bim2005.repo;

import edu.estu.bim2005.exceptions.StorageException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.function.Supplier;

public class Database implements AutoCloseable, TransactionRunner {
    private final Connection connection;

    Connection connection() {
        return connection;
    }

    public Database(Path dataDir) {
        Connection connection;
        try {
            Class.forName("org.h2.Driver");
            Files.createDirectories(dataDir);
            String location = dataDir.toAbsolutePath().resolve("hotel").toString();
            connection = DriverManager.getConnection("jdbc:h2:file:" + location);

        } catch (ClassNotFoundException | IOException | SQLException e) {
            throw new StorageException("Could not connect to Database: ", e);
        }
        this.connection = connection;
    }

    void execute(String sql){
        synchronized (this){
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.execute();
            } catch (SQLException e) {
                throw new StorageException("Database command failed: "
                        + e.getMessage(), e);
            }
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException e) {
            System.err.println("Rollback failed: " + e.getMessage());
        }
    }

    private void restoreAutoCommit() {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            System.err.println("Cannot restore auto-commit: " + e.getMessage());
        }
    }


    @Override
    public <R> R inTransaction(Supplier<R> supplier) {
        synchronized (this){
            try {
                if (!connection.getAutoCommit()) return supplier.get();
                connection.setAutoCommit(false);
            } catch (Exception e) {
                throw new StorageException("Could not start a transaction: "
                        + e.getMessage(), e);
            }
            try {
                R result = supplier.get();
                connection.commit();
                return result;
            } catch (SQLException e) {
                rollbackQuietly();
                throw new StorageException("Transaction failed, rolling back: "
                       + e.getMessage(), e);
            } catch (RuntimeException e) {
                rollbackQuietly();
                throw e;
            } finally {
                restoreAutoCommit();
            }
        }
    }



    @Override
    public void close() throws Exception {
        synchronized (this){
            try {
                connection.close();
            } catch (SQLException e) {
                throw new StorageException("Could not close the Database: "
                + e.getMessage(), e);
            }
        }
    }
}
