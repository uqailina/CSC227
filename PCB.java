/**
 * PCB.java
 * Process Control Block - holds all information about a process.
 */
public class PCB {

    // Unique process identifier
    public int processID;

    // Total CPU burst time in milliseconds
    public int burstTime;

    // Remaining burst time (used in Round Robin)
    public int remainingTime;

    // Priority number: 1 = highest priority, 30 = lowest priority
    public int priority;

    // Original priority saved before aging is applied
    public int originalPriority;

    // Memory required by this process in MB
    public int memoryRequired;

    // Current process state: "new", "ready", "running", "terminated"
    public String state;

    // Time the process first started executing on the CPU
    public int startTime;

    // Time the process finished execution
    public int terminationTime;

    // Total time the process spent waiting in the ready queue
    public int waitingTime;

    // Turnaround time = terminationTime - arrivalTime
    public int turnaroundTime;

    // Arrival time (all processes arrive at time 0 per project specs)
    public int arrivalTime;

    // Order in which the process was read from file (used for tie-breaking)
    public int arrivalOrder;

    // Last time this process entered the ready queue (used for starvation detection)
    public int lastReadyTime;

    // Flag indicating whether this process suffered from starvation
    public boolean starved;

    // Counter used to track aging intervals (incremented each ms)
    public int agingTimer;

    /**
     * Constructor - creates a new PCB with the given parameters.
     *
     * @param processID      unique process ID
     * @param burstTime      CPU burst time in ms
     * @param priority       priority number (1-30)
     * @param memoryRequired memory needed in MB
     * @param arrivalOrder   order read from file (for tie-breaking)
     */
    public PCB(int processID, int burstTime, int priority, int memoryRequired, int arrivalOrder) {
        this.processID        = processID;
        this.burstTime        = burstTime;
        this.remainingTime    = burstTime;
        this.priority         = priority;
        this.originalPriority = priority;
        this.memoryRequired   = memoryRequired;
        this.state            = "new";
        this.arrivalTime      = 0;
        this.arrivalOrder     = arrivalOrder;
        this.startTime        = -1;
        this.terminationTime  = 0;
        this.waitingTime      = 0;
        this.turnaroundTime   = 0;
        this.lastReadyTime    = 0;
        this.starved          = false;
        this.agingTimer       = 0;
    }

    @Override
    public String toString() {
        return "P" + processID + " [burst=" + burstTime + ", priority=" + priority +
               ", memory=" + memoryRequired + "MB]";
    }
}
