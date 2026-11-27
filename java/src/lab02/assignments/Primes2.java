package lab02.assignments;

import java.util.ArrayList; // Concrete implementation of the List interface.
import java.util.List;

@SuppressWarnings("unused")
public class Primes2 {
    private static final int NO_DIVISOR = 0;
    private static volatile int foundDivisor;

    /**
     * Searches for a divisor of `n` of the form `start + i * step`, up to at most
     * `end` (inclusive). If any divisor is found, sets `foundDivisor` and stops.
     */
    private static class FindDivisor implements Runnable {
        private final int n;
        private final int start;
        private final int step;
        private final int end;

        public FindDivisor(int n, int start, int end, int step) {
            this.n = n;
            this.start = start;
            this.end = end;
            this.step = step;
        }

        @Override
        public void run() {
            for (int d = start; d <= end; d += step) {
                if (Thread.interrupted()) {
                    System.err.println("Thread interrupted");
                    return;
                }
                if (foundDivisor != NO_DIVISOR) {
                    return;
                }
                if (n % d == 0) {
                    foundDivisor = d;
                    return;
                }
            }
        }
    }

    public static boolean isPrime(int n) throws InterruptedException {
        if (n < 2) {
            return false;
        }

        final int STEP = 30;
        // Primes less than or equal to STEP.
        int[] smallPrimes = { 2, 3, 5, 7, 11, 13, 17, 19, 23, 29 };
        // Remainders mod 30 that don't have common factors with 30.
        int[] starts = { 31, 37, 41, 43, 47, 49, 53, 59 };

        for (int p : smallPrimes) {
            if (n == p) {
                return true;
            } else if (n % p == 0) {
                return false;
            }
        }
        List<Thread> threads = new ArrayList<>();

        int end = (int) Math.sqrt(n);
        foundDivisor = NO_DIVISOR;

        for (int start : starts) {
            threads.add(new Thread(new FindDivisor(n, start, end, STEP)));
        }
        for (Thread t : threads) {
            t.start();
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
        return foundDivisor == NO_DIVISOR;
    }

    public static void main(String[] args) {
        // A simple test: count how many numbers are prime, up to i=MAX_VALUE_TO_CHECK.
        final int MAX_VALUE_TO_CHECK = 100; // 10000;
        final int EXPECTED_N_PRIMES = 25; // 1229;

        try {
            int primesCount = 0;
            for (int i = 0; i <= MAX_VALUE_TO_CHECK; ++i) {
                if (isPrime(i)) {
                    System.out.println(i);
                    ++primesCount;
                }
            }
            if (primesCount == EXPECTED_N_PRIMES) {
                System.out.println("OK! Found exactly " + primesCount + " primes.");
            } else {
                System.out.println("Expected " + EXPECTED_N_PRIMES + " primes, but got " + primesCount + ".");
            }
        } catch (InterruptedException e) {
            System.err.println("Thread interrupted");
        }
    }
}
