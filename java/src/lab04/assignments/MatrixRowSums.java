package lab04.assignments;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.IntBinaryOperator;

public class MatrixRowSums {
    private static final int N_ROWS = 10;
    private static final int N_COLUMNS = 100;

    private static IntBinaryOperator matrixDefinition = (row, col) -> {
        int a = 2 * col + 1;
        return (row + 1) * (a % 4 - 2) * a;
    };

    private static void printRowSumsSequentially() {
        for (int r = 0; r < N_ROWS; ++r) {
            int sum = 0;
            for (int c = 0; c < N_COLUMNS; ++c) {
                sum += matrixDefinition.applyAsInt(r, c);
            }
            System.out.println(r + " -> " + sum);
        }
    }

    private static void printRowSumsInParallel() throws InterruptedException {
        List<Thread> threads = new ArrayList<>();
        ConcurrentHashMap<Integer, LinkedBlockingQueue<Integer>> rows = new ConcurrentHashMap<>();
        for (int c = 0; c < N_COLUMNS; ++c) {
            final int myColumn = c;
            threads.add(new Thread(() -> {
                for (int i = 0; i < N_ROWS; i++) {
                    try {
                        int value = matrixDefinition.applyAsInt(i, myColumn);
                        rows.computeIfAbsent(i, k -> new LinkedBlockingQueue<>(N_COLUMNS)).put(value);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }));
        }
        for (Thread t : threads) {
            t.start();
        }

        for (int i = 0; i < N_ROWS; ++i) {
            int sum = 0;
            LinkedBlockingQueue<Integer> q = rows.computeIfAbsent(i, k -> new LinkedBlockingQueue<>(N_COLUMNS));
            for (int j = 0; j < N_COLUMNS; ++j) {
                sum += q.take();
            }
            System.out.println(i + " -> " + sum);
            rows.remove(i);
        }

        try {
            for (Thread t : threads) {
                t.join();
            }
        } catch (InterruptedException e) {
            for (Thread t : threads) {
                t.interrupt();
            }
            throw e;
        }
    }

    public static void main(String[] args) {
        try {
            System.out.println("-- Sequentially --");
            printRowSumsSequentially();
            System.out.println("-- In parallel --");
            printRowSumsInParallel();
            System.out.println("-- End --");
        } catch (InterruptedException e) {
            System.err.println("Main interrupted.");
        }
    }
}
