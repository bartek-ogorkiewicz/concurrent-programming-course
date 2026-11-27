#include <pthread.h>
#include <stdatomic.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <unistd.h>

#include "err.h"

struct ReadWriteLock {
    pthread_mutex_t mutex;
    pthread_cond_t readers;
    pthread_cond_t writers;
    int n_reading, n_writing;
    int n_readers_waiting, n_writers_waiting;
    bool signalling;
};

void read_write_lock_init(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_mutex_init(&rw->mutex, NULL));
    ASSERT_ZERO(pthread_cond_init(&rw->readers, NULL));
    ASSERT_ZERO(pthread_cond_init(&rw->writers, NULL));
    rw->n_reading = 0;
    rw->n_writing = 0;
    rw->n_readers_waiting = 0;
    rw->n_writers_waiting = 0;
    rw->signalling = false;
}

void read_write_lock_destroy(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_cond_destroy(&rw->readers));
    ASSERT_ZERO(pthread_cond_destroy(&rw->writers));
    ASSERT_ZERO(pthread_mutex_destroy(&rw->mutex));
}

void before_write(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_mutex_lock(&rw->mutex));
    if (rw->n_readers_waiting > 0 || rw->n_reading > 0 || rw->n_writing > 0 || rw->signalling == true) {
        rw->n_writers_waiting++;
        do {
            ASSERT_ZERO(pthread_cond_wait(&rw->writers, &rw->mutex));
        } while (rw->n_writing > 0 || rw->n_reading > 0 || rw->signalling == false);
        rw->signalling = false;
        rw->n_writers_waiting--;
    }
    rw->n_writing++;
    ASSERT_ZERO(pthread_mutex_unlock(&rw->mutex));
}

void after_write(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_mutex_lock(&rw->mutex));
    rw->n_writing--;
    if (rw->n_readers_waiting > 0) {
        rw->signalling = true;
        ASSERT_ZERO(pthread_cond_broadcast(&rw->readers));
    } else if (rw->n_writers_waiting > 0) {
        rw->signalling = true;
        ASSERT_ZERO(pthread_cond_signal(&rw->writers));
    }
    ASSERT_ZERO(pthread_mutex_unlock(&rw->mutex));
}

void before_read(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_mutex_lock(&rw->mutex));
    if (rw->n_writers_waiting > 0 || rw->n_writing > 0 || rw->signalling == true) {
        rw->n_readers_waiting++;
        do {
            ASSERT_ZERO(pthread_cond_wait(&rw->readers, &rw->mutex));
        } while (rw->n_writing > 0);
        rw->signalling = false;
        rw->n_readers_waiting--;
    }
    rw->n_reading++;
    ASSERT_ZERO(pthread_mutex_unlock(&rw->mutex));
}

void after_read(struct ReadWriteLock* rw)
{
    ASSERT_ZERO(pthread_mutex_lock(&rw->mutex));
    rw->n_reading--;
    if (rw->n_reading == 0) {
        if (rw->n_writers_waiting > 0) {
            rw->signalling = true;
            ASSERT_ZERO(pthread_cond_signal(&rw->writers));
        } else if (rw->n_readers_waiting > 0) {
            rw->signalling = true;
            ASSERT_ZERO(pthread_cond_broadcast(&rw->readers));
        }
    }
    ASSERT_ZERO(pthread_mutex_unlock(&rw->mutex));
}

/* ---------------------- Example program ---------------------- */
#define N_READERS 3
#define N_WRITERS 2
#define NAP_TIME_SECONDS 5

struct Library {
    char book[1024]; // A buffer which will be protected by a ReadWriteLock.
    struct ReadWriteLock rw_lock;
    atomic_bool is_working;
    atomic_long total_reads, total_writes, n_adjacent_writes;
    _Atomic pthread_t last_writer;
};

void* reader_main(void* data)
{
    int count = 0;
    struct Library* library = data;
    while (library->is_working) {
        before_read(&library->rw_lock);

        // printf("Reader read: %s\n", library->book);
        int n[6];
        sscanf(library->book, "%d %d %d %d %d %d", &n[0], &n[1], &n[2], &n[3], &n[4], &n[5]);
        for (int i = 1; i < 6; i++) {
            if (n[i] != n[0]) {
                fprintf(stderr, "Reader read inconsistent data: %s\n", library->book);
                after_read(&library->rw_lock);
                exit(1);
            }
        }

        library->last_writer = 0;

        after_read(&library->rw_lock);

        count++;
    }
    library->total_reads += count;
    usleep(100);
    printf("Reader read  %9d times\n", count);
    return 0;
}

void* writer_main(void* data)
{
    int count = 0;
    struct Library* library = data;
    while (library->is_working) {
        int n = rand() % 10;

        before_write(&library->rw_lock);

        if (library->last_writer && library->is_working) {
            // if (pthread_equal(library->last_writer, pthread_self()))
            //     fprintf(stderr, "Same writer entered twice in a row.\n");
            library->n_adjacent_writes++;
        }

        // fprintf(stderr, "Writer writing: %d\n", n);
        snprintf(library->book, sizeof(library->book), "%d %d %d %d %d %d", n, n, n, n, n, n);

        library->last_writer = pthread_self();

        after_write(&library->rw_lock);

        count++;
    }
    library->total_writes += count;
    usleep(200);
    printf("Writer wrote %9d times\n", count);
    return 0;
}

int main()
{
    srand((unsigned)time(0));

    struct Library library;
    snprintf(library.book, sizeof(library.book), "%d %d %d %d %d %d", 0, 0, 0, 0, 0, 0);
    read_write_lock_init(&library.rw_lock);
    library.total_reads = 0;
    library.n_adjacent_writes = 0;
    library.total_writes = 0;
    library.is_working = true;
    library.last_writer = 0;

    pthread_t threads[N_READERS + N_WRITERS];
    for (int i = 0; i < N_READERS + N_WRITERS; i++) {
        if (i == N_READERS)
            usleep(200); // Give readers a head start.
        if (i < N_READERS)
            ASSERT_ZERO(pthread_create(&threads[i], NULL, reader_main, &library));
        else
            ASSERT_ZERO(pthread_create(&threads[i], NULL, writer_main, &library));
    }

    sleep(NAP_TIME_SECONDS);
    printf("Waiting for threads to finish...\n");
    library.is_working = false;

    for (int i = 0; i < N_READERS + N_WRITERS; i++)
        ASSERT_ZERO(pthread_join(threads[i], NULL));

    read_write_lock_destroy(&library.rw_lock);

    long non_adjacent = library.total_writes - library.n_adjacent_writes;
    printf("Total reads:  %9ld\n", library.total_reads);
    printf("Total writes: %9ld\n", library.total_writes);
    printf("Adj.  writes: %9ld (%4.1lf %%)\n", library.n_adjacent_writes, (double)library.n_adjacent_writes / library.total_writes * 100.0);
    printf("Non-adj.:     %9ld (%4.1lf %%)\n", non_adjacent, (double)non_adjacent / library.total_writes * 100.0);
    return 0;
}
