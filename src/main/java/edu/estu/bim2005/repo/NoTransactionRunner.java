package edu.estu.bim2005.repo;

import java.util.function.Supplier;

public class NoTransactionRunner implements TransactionRunner {
    @Override
    public <R> R inTransaction(Supplier<R> supplier) {
        return supplier.get();
    }
}
