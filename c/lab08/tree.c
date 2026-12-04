#include <stdio.h>
#include <stdlib.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>

#include "err.h"

#define N_PROC 5

int child(int i)
{
    printf("Child: my pid is %d, my parent's pid is %d\n", getpid(), getppid());
    sleep((N_PROC - 1 - i) * 10);
    return i;
}

int main(void)
{
    // Create N_PROC children.
    for (int i = 0; i < N_PROC; ++i)
    {
        pid_t pid;
        ASSERT_SYS_OK(pid = fork());
        if (!pid)
            return child(i);

        printf("Parent: my pid is %d, created child with pid %d\n", getpid(), pid);
    }

    // Wait for each child.
    for (int i = 0; i < N_PROC; ++i)
    {
        int stat_val;
        pid_t pid;
        ASSERT_SYS_OK(pid = wait(&stat_val));
        if (WIFEXITED(stat_val))
            printf("Parent: child %d exited with code %d\n", pid, WEXITSTATUS(stat_val));
        else
            printf("Parent: child %d died due to uncaught signal %d.\n", pid, WTERMSIG(stat_val));
    }

    return 0;
}
