import java.util.LinkedList;
import java.util.Queue;

/**
 * JobQueue.java
 * Shared buffer between Thread 1 (producer) and Thread 2 (consumer).
 * Thread 1 reads processes from job.txt and adds them here.
 * Thread 2 reads from here and loads them into the ReadyQueue.
 * All methods are synchronized to ensure thread safety.
 */
public class JobQueue {

    // Internal FIFO queue holding PCBs
    private final Queue<PCB> queue = new LinkedList<>();

    // Flag set by Thread 1 when it finishes reading the file
    private boolean doneLoading = false;

    /**
     * Adds a process to the job queue.
     * Called by Thread 1 after reading each line from job.txt.
     *
     * @param pcb the process control block to add
     */
    public synchronized void addJob(PCB pcb) {
        queue.add(pcb);
        notifyAll(); // wake up Thread 2 if it is waiting
    }

    /**
     * Removes and returns the next process from the queue.
     * Blocks if the queue is empty and Thread 1 has not finished yet.
     * Returns null when the queue is empty and loading is complete.
     *
     * @return the next PCB, or null if no more jobs exist
     * @throws InterruptedException if the thread is interrupted while waiting
     */
    public synchronized PCB removeJob() throws InterruptedException {
        while (queue.isEmpty() && !doneLoading) {
            wait(); // wait until Thread 1 adds a job or signals done
        }
        return queue.poll(); // returns null if queue is empty and done
    }

    /**
     * Signals that Thread 1 has finished loading all jobs.
     * Wakes up Thread 2 so it can exit its waiting loop.
     */
    public synchronized void setDoneLoading() {
        doneLoading = true;
        notifyAll();
    }

    /** Returns true if the queue has no pending jobs. */
    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    /** Returns true if Thread 1 has finished loading. */
    public synchronized boolean isDoneLoading() {
        return doneLoading;
    }

    /** Returns the current number of jobs in the queue. */
    public synchronized int size() {
        return queue.size();
    }
}
