import java.util.LinkedList;
import java.util.List;

/**
 * ReadyQueue.java
 * Holds processes that have been admitted into main memory and are
 * waiting to be scheduled on the CPU.
 * Thread 2 adds processes here; the Main Thread reads and removes them.
 * All methods are synchronized to ensure thread safety.
 */
public class ReadyQueue {

    // List of processes currently in the ready queue
    private final List<PCB> queue = new LinkedList<>();

    // Total memory currently in use (in MB)
    private int usedMemory = 0;

    // Total available main memory as per project specs
    public static final int TOTAL_MEMORY = 2048;

    /**
     * Attempts to admit a process into the ready queue.
     * Checks whether enough memory is available before adding.
     * Called by Thread 2.
     *
     * @param pcb the process to admit
     * @return true if the process was admitted; false if memory is insufficient
     */
    public synchronized boolean addProcess(PCB pcb) {
        if (usedMemory + pcb.memoryRequired <= TOTAL_MEMORY) {
            queue.add(pcb);
            usedMemory += pcb.memoryRequired;
            pcb.state = "ready";
            System.out.println("  [Memory] P" + pcb.processID + " admitted | Used: "
                    + usedMemory + "/" + TOTAL_MEMORY + " MB");
            notifyAll();
            return true;
        }
        return false; // not enough memory available
    }

    /**
     * Releases the memory used by a terminated process.
     * Called by the Main Thread after a process finishes execution.
     *
     * @param pcb the process whose memory should be freed
     */
    public synchronized void freeMemory(PCB pcb) {
        usedMemory -= pcb.memoryRequired;
        if (usedMemory < 0) usedMemory = 0;
        notifyAll(); // wake up Thread 2 so it can admit the next job
    }

    /**
     * Removes a process from the list without freeing its memory.
     * Used by the scheduler to pick a process for execution.
     *
     * @param pcb the process to remove
     */
    public synchronized void removeOnly(PCB pcb) {
        queue.remove(pcb);
    }

    /**
     * Re-adds a process to the end of the ready queue without reserving
     * additional memory. Used by Round Robin after a time slice expires.
     *
     * @param pcb the process to re-queue
     */
    public synchronized void reAddProcess(PCB pcb) {
        queue.add(pcb);
        pcb.state = "ready";
    }

    /**
     * Returns a snapshot of all processes currently in the ready queue.
     * The Main Thread uses this to select the next process to run.
     *
     * @return a copy of the current ready queue list
     */
    public synchronized List<PCB> getAll() {
        return new LinkedList<>(queue);
    }

    /** Returns true if the ready queue is empty. */
    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    /** Returns the number of processes currently in the ready queue. */
    public synchronized int size() {
        return queue.size();
    }

    /** Returns the amount of memory currently in use in MB. */
    public synchronized int getUsedMemory() {
        return usedMemory;
    }

    /**
     * Checks whether a process requiring the given amount of memory can be admitted.
     *
     * @param required memory needed in MB
     * @return true if enough free memory exists
     */
    public synchronized boolean hasEnoughMemory(int required) {
        return (usedMemory + required) <= TOTAL_MEMORY;
    }
}
