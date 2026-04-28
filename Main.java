import java.util.*;

/**
 * Main.java
 * Main Thread - starts Thread 1 and Thread 2, prompts the user to choose a
 * scheduling algorithm, runs the simulation, and prints the results.
 *
 * Supported algorithms:
 *   1. Shortest Job First (SJF) - non-preemptive
 *   2. Round Robin (RR)         - time quantum = 5 ms
 *   3. Priority Scheduling      - non-preemptive, with aging for starvation
 */
public class Main {

    // Gantt chart entries: each int[] holds {processID, startTime, endTime}
    private static final List<int[]> gantt = new ArrayList<>();

    public static void main(String[] args) throws InterruptedException {

        // --- prompt user to select a scheduling algorithm ---
        Scanner scanner = new Scanner(System.in);
        System.out.println("========================================");
        System.out.println("   CPU Scheduling Simulator - CSC 227  ");
        System.out.println("========================================");
        System.out.println("Choose Scheduling Algorithm:");
        System.out.println("  1. Shortest Job First (SJF)");
        System.out.println("  2. Round Robin (RR) - q=5ms");
        System.out.println("  3. Priority Scheduling (Non-Preemptive)");
        System.out.print("Enter choice (1/2/3): ");
        int choice = scanner.nextInt();

        // --- create shared queues ---
        JobQueue   jobQueue   = new JobQueue();
        ReadyQueue readyQueue = new ReadyQueue();

        // --- Thread 1: read job.txt and populate the job queue ---
        SchedulerThread schedulerTask = new SchedulerThread("job.txt", jobQueue);
        Thread thread1 = new Thread(schedulerTask, "Thread-1-Reader");
        thread1.start();

        // wait for Thread 1 to finish so we know the total process count
        thread1.join();
        int totalProcesses = jobQueue.size();

        // --- Thread 2: admit processes from job queue to ready queue ---
        AdmitterThread admitterTask = new AdmitterThread(jobQueue, readyQueue, totalProcesses);
        Thread thread2 = new Thread(admitterTask, "Thread-2-Admitter");
        thread2.start();

        // brief pause to let Thread 2 begin admitting before scheduling starts
        Thread.sleep(100);

        // --- Main Thread: run the selected scheduling algorithm ---
        List<PCB> allProcesses = new ArrayList<>();

        System.out.println("\n[Main] Starting scheduling...\n");

        switch (choice) {
            case 1 -> allProcesses = runSJF(readyQueue, admitterTask);
            case 2 -> allProcesses = runRoundRobin(readyQueue, admitterTask);
            case 3 -> allProcesses = runPriority(readyQueue, admitterTask);
            default -> {
                System.out.println("Invalid choice. Exiting.");
                System.exit(1);
            }
        }

        thread2.join(); // wait for Thread 2 to finish before printing results

        // --- print results ---
        printGanttChart();
        printTable(allProcesses);
        printMetrics(allProcesses);
        if (choice == 3) printStarvedProcesses(allProcesses);

        scanner.close();
    }

    // =========================================================
    // Algorithm 1: Shortest Job First (SJF) - Non-Preemptive
    // Selects the process with the smallest burst time.
    // Ties are broken by arrival order (order read from file).
    // =========================================================
    private static List<PCB> runSJF(ReadyQueue readyQueue, AdmitterThread admitter)
            throws InterruptedException {

        List<PCB> completed = new ArrayList<>();
        int currentTime = 0;

        while (true) {
            // wait until at least one process is ready or the admitter is done
            waitForProcess(readyQueue, admitter);

            if (readyQueue.isEmpty() && admitter.isDone()) break;
            if (readyQueue.isEmpty()) continue;

            // pick the process with the shortest burst; break ties by arrival order
            List<PCB> all = readyQueue.getAll();
            PCB selected = all.stream()
                .min(Comparator.comparingInt((PCB p) -> p.burstTime)
                               .thenComparingInt(p -> p.arrivalOrder))
                .orElse(null);

            if (selected == null) continue;

            readyQueue.removeOnly(selected);
            selected.state = "running";
            if (selected.startTime == -1) selected.startTime = currentTime;

            System.out.println("[SJF] Running P" + selected.processID +
                    " | Time: " + currentTime + " -> " + (currentTime + selected.burstTime));

            // record gantt entry
            gantt.add(new int[]{selected.processID, currentTime, currentTime + selected.burstTime});

            // execute the process to completion (non-preemptive)
            currentTime += selected.burstTime;

            // update process statistics
            selected.terminationTime = currentTime;
            selected.turnaroundTime  = selected.terminationTime - selected.arrivalTime;
            selected.waitingTime     = selected.turnaroundTime - selected.burstTime;
            selected.state           = "terminated";

            readyQueue.freeMemory(selected);
            completed.add(selected);
        }

        return completed;
    }

    // =========================================================
    // Algorithm 2: Round Robin (RR) - time quantum = 5 ms
    // Each process gets up to 5 ms of CPU time per turn.
    // If not finished, it is placed at the back of the ready queue.
    // =========================================================
    private static List<PCB> runRoundRobin(ReadyQueue readyQueue, AdmitterThread admitter)
            throws InterruptedException {

        List<PCB> completed = new ArrayList<>();
        int currentTime = 0;
        final int QUANTUM = 5;

        while (true) {
            waitForProcess(readyQueue, admitter);

            if (readyQueue.isEmpty() && admitter.isDone()) break;
            if (readyQueue.isEmpty()) continue;

            // always pick the first process in the queue (FIFO order)
            List<PCB> all = readyQueue.getAll();
            PCB selected = all.get(0);
            readyQueue.removeOnly(selected);
            selected.state = "running";
            if (selected.startTime == -1) selected.startTime = currentTime;

            // determine how long this process will run this turn
            int slice = Math.min(QUANTUM, selected.remainingTime);

            System.out.println("[RR] Running P" + selected.processID +
                    " | Time: " + currentTime + " -> " + (currentTime + slice) +
                    " | Remaining after: " + (selected.remainingTime - slice));

            gantt.add(new int[]{selected.processID, currentTime, currentTime + slice});

            currentTime            += slice;
            selected.remainingTime -= slice;

            if (selected.remainingTime == 0) {
                // process has completed
                selected.terminationTime = currentTime;
                selected.turnaroundTime  = selected.terminationTime - selected.arrivalTime;
                selected.waitingTime     = selected.turnaroundTime - selected.burstTime;
                selected.state           = "terminated";
                readyQueue.freeMemory(selected);
                completed.add(selected);
            } else {
                // time slice expired; return process to the back of the queue
                readyQueue.reAddProcess(selected);
            }
        }

        return completed;
    }

    // =========================================================
    // Algorithm 3: Priority Scheduling - Non-Preemptive + Aging
    // Selects the process with the highest priority (lowest number).
    // Ties are broken by arrival order.
    // Starvation: a process waiting > (N x 5) ms is flagged as starved.
    // Aging: every 4 ms, each waiting process has its priority raised by 1.
    // =========================================================
    private static List<PCB> runPriority(ReadyQueue readyQueue, AdmitterThread admitter)
            throws InterruptedException {

        List<PCB> completed = new ArrayList<>();
        int currentTime = 0;
        final int AGING_INTERVAL = 4; // apply aging every 4 ms

        while (true) {
            waitForProcess(readyQueue, admitter);

            if (readyQueue.isEmpty() && admitter.isDone()) break;

            // if CPU is idle, advance time and apply aging
            if (readyQueue.isEmpty()) {
                currentTime++;
                applyAging(readyQueue, currentTime, AGING_INTERVAL);
                continue;
            }

            // pick the highest-priority process (lowest priority number)
            List<PCB> all = readyQueue.getAll();
            PCB selected = all.stream()
                .min(Comparator.comparingInt((PCB p) -> p.priority)
                               .thenComparingInt(p -> p.arrivalOrder))
                .orElse(null);

            if (selected == null) continue;

            readyQueue.removeOnly(selected);
            selected.state = "running";
            if (selected.startTime == -1) selected.startTime = currentTime;

            System.out.println("[Priority] Running P" + selected.processID +
                    " (priority=" + selected.priority + ") | Time: " +
                    currentTime + " -> " + (currentTime + selected.burstTime));

            gantt.add(new int[]{selected.processID, currentTime, currentTime + selected.burstTime});

            // apply aging to waiting processes during this process's execution
            int endTime = currentTime + selected.burstTime;
            while (currentTime < endTime) {
                currentTime++;
                applyAging(readyQueue, currentTime, AGING_INTERVAL);
            }

            // update process statistics
            selected.terminationTime = currentTime;
            selected.turnaroundTime  = selected.terminationTime - selected.arrivalTime;
            selected.waitingTime     = selected.turnaroundTime - selected.burstTime;
            selected.state           = "terminated";

            readyQueue.freeMemory(selected);
            completed.add(selected);
        }

        return completed;
    }

    /**
     * Applies aging to all processes currently in the ready queue.
     * A process is marked as starved if it has waited longer than (N x 5) ms,
     * where N is the current number of processes in the ready queue.
     * Every AGING_INTERVAL ms, the priority number of each waiting process
     * is decreased by 1 (effectively raising its priority).
     *
     * @param readyQueue     the ready queue containing waiting processes
     * @param currentTime    the current simulation time in ms
     * @param interval       aging interval in ms (4 ms per project specs)
     */
    private static void applyAging(ReadyQueue readyQueue, int currentTime, int interval) {
        List<PCB> all = readyQueue.getAll();
        int n = all.size();
        if (n == 0) return;

        int starvationThreshold = n * 5; // N x 5 ms

        for (PCB p : all) {
            p.agingTimer++;

            // check whether this process has been waiting too long
            int waitedSoFar = currentTime - p.lastReadyTime;
            if (waitedSoFar > starvationThreshold) {
                p.starved = true;
            }

            // raise priority every AGING_INTERVAL ms (decrease priority number)
            if (p.agingTimer % interval == 0 && p.priority > 1) {
                p.priority--;
                System.out.println("  [Aging] P" + p.processID +
                        " priority: " + (p.priority + 1) + " -> " + p.priority);
            }
        }
    }

    // =========================================================
    // Helper: block until the ready queue has at least one process
    // or the admitter thread has finished its work.
    // =========================================================
    private static void waitForProcess(ReadyQueue readyQueue, AdmitterThread admitter)
            throws InterruptedException {
        while (readyQueue.isEmpty() && !admitter.isDone()) {
            Thread.sleep(10);
        }
    }

    // =========================================================
    // Output: Gantt Chart
    // =========================================================
    private static void printGanttChart() {
        System.out.println("\n========================================");
        System.out.println("           GANTT CHART");
        System.out.println("========================================");

        StringBuilder bar   = new StringBuilder("|");
        StringBuilder times = new StringBuilder("0");

        for (int[] entry : gantt) {
            int pid   = entry[0];
            int start = entry[1];
            int end   = entry[2];
            int width = Math.max(4, (end - start) * 2);

            String label = " P" + pid + " ";
            while (label.length() < width) label += " ";
            bar.append(label).append("|");

            String timeStr = String.valueOf(end);
            int spaces = width + 1 - timeStr.length();
            for (int i = 0; i < spaces; i++) times.append(" ");
            times.append(timeStr);
        }

        System.out.println(bar);
        System.out.println(times);
    }

    // =========================================================
    // Output: Process Table
    // =========================================================
    private static void printTable(List<PCB> processes) {
        System.out.println("\n========================================");
        System.out.println("           PROCESS TABLE");
        System.out.println("========================================");
        System.out.printf("%-5s %-10s %-10s %-12s %-10s %-12s%n",
                "PID", "Burst(ms)", "Start(ms)", "Finish(ms)", "Wait(ms)", "TAT(ms)");
        System.out.println("---------------------------------------------------------------");

        for (PCB p : processes) {
            System.out.printf("%-5d %-10d %-10d %-12d %-10d %-12d%n",
                    p.processID, p.burstTime, p.startTime,
                    p.terminationTime, p.waitingTime, p.turnaroundTime);
        }
    }

    // =========================================================
    // Output: Performance Metrics
    // =========================================================
    private static void printMetrics(List<PCB> processes) {
        double avgWait = processes.stream()
                .mapToInt(p -> p.waitingTime).average().orElse(0);
        double avgTAT  = processes.stream()
                .mapToInt(p -> p.turnaroundTime).average().orElse(0);

        System.out.println("\n========================================");
        System.out.println("         PERFORMANCE METRICS");
        System.out.println("========================================");
        System.out.printf("  Average Waiting Time    : %.2f ms%n", avgWait);
        System.out.printf("  Average Turnaround Time : %.2f ms%n", avgTAT);
    }

    // =========================================================
    // Output: Starvation Report (Priority algorithm only)
    // =========================================================
    private static void printStarvedProcesses(List<PCB> processes) {
        System.out.println("\n========================================");
        System.out.println("         STARVATION REPORT");
        System.out.println("========================================");

        boolean anyStarved = false;
        for (PCB p : processes) {
            if (p.starved) {
                System.out.println("  P" + p.processID + " suffered from starvation!" +
                        " (Original priority: " + p.originalPriority +
                        " | Final priority after aging: " + p.priority + ")");
                anyStarved = true;
            }
        }
        if (!anyStarved) {
            System.out.println("  No process suffered from starvation.");
        }
    }
}
