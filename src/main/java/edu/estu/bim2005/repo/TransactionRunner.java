package edu.estu.bim2005.repo;

import java.util.function.Supplier;

public interface TransactionRunner {
    <R> R inTransaction(Supplier<R> supplier);

    default void inTransactionRunnable(Runnable runnable) {
        inTransaction(()->{
            runnable.run();
            return null;
        });
    }
}

