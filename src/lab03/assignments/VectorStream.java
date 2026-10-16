package lab03.assignments;

import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.function.IntBinaryOperator;

public class VectorStream {
    private static final int STREAM_LENGTH = 10;
    private static final int VECTOR_LENGTH = 100;
    private static int globalSum = 0;
    private static int noVector = 0;
    private static final int[] vector = new int[VECTOR_LENGTH];

    private static final CyclicBarrier barrier = new CyclicBarrier(VECTOR_LENGTH,
            VectorStream::sumAndPrint);
    /**
     * Function that defines how vectors are computed: the i-th element depends on
     * the previous sum and the index i.
     * The sum of elements in the previous vector is initially given as zero.
     */
    private final static IntBinaryOperator vectorDefinition = (previousSum, i) -> {
        int a = 2 * i + 1;
        return (previousSum / VECTOR_LENGTH + 1) * (a % 4 - 2) * a + 1;
    };

    private static void computeVectorStreamSequentially() {
        int[] vector = new int[VECTOR_LENGTH];
        int sum = 0;
        for (int vectorNo = 0; vectorNo < STREAM_LENGTH; ++vectorNo) {
            for (int i = 0; i < VECTOR_LENGTH; ++i) {
                vector[i] = vectorDefinition.applyAsInt(sum, i);
            }
            sum = 0;
            for (int x : vector) {
                sum += x;
            }
            System.out.println(vectorNo + " -> " + sum);
        }
    }

    private static void sumAndPrint() {
        int sum = 0;
        for (int i = 0; i < VECTOR_LENGTH; i++) {
            sum += vector[i];
        }

        System.out.println(noVector + " -> " + sum);
        ++noVector;
        globalSum = sum;
    }

    private static class Doer implements Runnable {
        private final int id;
        public Doer(int id) {
            this.id = id;
        }

        @Override
        public void run() {
            for (int i = 0; i < STREAM_LENGTH; i++) {
                vector[id] = vectorDefinition.applyAsInt(globalSum, id);
                try {
                    barrier.await();
                } catch (InterruptedException | BrokenBarrierException e) {
                    System.err.println("Thread " + id + " interrupted.");
                    return;
                }
            }
        }
    }

    private static void computeVectorStreamInParallel() throws InterruptedException {
        Thread[] threads = new Thread[VECTOR_LENGTH];

        for (int i = 0; i < VECTOR_LENGTH; i++) {
            threads[i] = new Thread(new Doer(i));
        }

        for (int i = 0; i < VECTOR_LENGTH; i++) {
            threads[i].start();
        }

        for (int i = 0; i < VECTOR_LENGTH; i++) {
            threads[i].join();
        }
    }

    public static void main(String[] args) {
        try {
            System.out.println("-- Sequentially --");
            computeVectorStreamSequentially();
            System.out.println("-- Parallel --");
            computeVectorStreamInParallel();
            System.out.println("-- End --");
        } catch (InterruptedException e) {
            System.err.println("Main interrupted.");
        }
    }
}
