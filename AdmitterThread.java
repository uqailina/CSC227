/**
 * AdmitterThread.java
 * Thread 2 - Continuously reads processes from the JobQueue and attempts
 * to load them into the ReadyQueue. A process is only admitted if enough
 * main memory is available. Terminates after all processes have been admitted
 * and their execution has completed.
 */
public class AdmitterThread implements Runnable {

    // Shared queues
    private final JobQueue   jobQueue;
    private final ReadyQueue readyQueue;

    // Total number of processes expected
    private final int totalProcesses;

    // Number of processes successfully admitted so far
    private int admittedCount = 0;

    // Set to true when this thread has finished its work
    private volatile boolean done = false;

    /**
     * Constructor.
     *
     * @param jobQueue       shared job queue (read by this thread)
     * @param readyQueue     shared ready queue (written by this thread)
     * @param totalProcesses total number of processes to admit
     */
    public AdmitterThread(JobQueue jobQueue, ReadyQueue readyQueue, int totalProcesses) {
        this.jobQueue       = jobQueue;
        this.readyQueue     = readyQueue;
        this.totalProcesses = totalProcesses;
    }

    /**
     * Main loop: pulls processes from the JobQueue one at a time and
     * tries to place them in the ReadyQueue. If memory is insufficient,
     * waits briefly and retries until space becomes available.
     */
    @Override
    public void run() {
        System.out.println("[Thread 2] Started - Admitting jobs to ReadyQueue.");

        PCB pending = null; // process waiting for a free memory slot

        while (true) {

            // fetch the next process if we do not have one pending
            if (pending == null) {
                try {
                    pending = jobQueue.removeJob();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }

                // null means the queue is empty and Thread 1 has finished
                if (pending == null) break;
            }

            // attempt to admit the process into the ready queue
            if (readyQueue.addProcess(pending)) {
                admittedCount++;
                pending = null; // successfully admitted, move to next process
            } else {
                // memory is full; wait briefly before retrying
                System.out.println("[Thread 2] Memory full! Waiting for P"
                        + pending.processID + " (" + pending.memoryRequired + " MB needed)...");
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        done = true;
        System.out.println("[Thread 2] Finished - " + admittedCount + " jobs admitted.");
    }

    /**
     * Returns true when Thread 2 has finished admitting all processes.
     * The Main Thread polls this to know when scheduling can end.
     */
    public boolean isDone() {
        return done;
    }

    /** Returns the number of processes admitted so far. */
    public int getAdmittedCount() {
        return admittedCount;
    }
}
