import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

/**
 * SchedulerThread.java
 * Thread 1 - Reads process information from job.txt, creates PCB objects,
 * and adds them to the JobQueue. Terminates after all processes are inserted.
 *
 * Input file format (one process per line):
 *   ID:burstTime:priority;memoryMB
 * Example:
 *   1:25:4;500
 */
public class SchedulerThread implements Runnable {

    // Path to the input file
    private final String filePath;

    // Shared job queue written to by this thread
    private final JobQueue jobQueue;

    /**
     * Constructor.
     *
     * @param filePath path to job.txt
     * @param jobQueue shared job queue
     */
    public SchedulerThread(String filePath, JobQueue jobQueue) {
        this.filePath = filePath;
        this.jobQueue = jobQueue;
    }

    /**
     * Reads each line from the input file, parses the process attributes,
     * creates a PCB, and adds it to the JobQueue.
     * Signals the queue when all jobs have been loaded.
     */
    @Override
    public void run() {
        System.out.println("[Thread 1] Started - Reading from: " + filePath);

        int order = 0; // tracks the arrival order from the file

        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;

            while ((line = reader.readLine()) != null) {
                line = line.trim();

                // skip empty lines
                if (line.isEmpty()) continue;

                try {
                    // split on semicolon to separate memory from the rest
                    String[] semicolonParts = line.split(";");
                    int memory = Integer.parseInt(semicolonParts[1].trim());

                    // split on colon to get ID, burst time, and priority
                    String[] colonParts = semicolonParts[0].split(":");
                    int id       = Integer.parseInt(colonParts[0].trim());
                    int burst    = Integer.parseInt(colonParts[1].trim());
                    int priority = Integer.parseInt(colonParts[2].trim());

                    // create PCB and add to job queue
                    PCB pcb = new PCB(id, burst, priority, memory, order++);
                    jobQueue.addJob(pcb);

                    System.out.println("[Thread 1] Added: " + pcb);

                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    System.err.println("[Thread 1] Skipping invalid line: " + line);
                }
            }

        } catch (IOException e) {
            System.err.println("[Thread 1] ERROR reading file: " + e.getMessage());
        }

        // notify Thread 2 that no more jobs will be added
        jobQueue.setDoneLoading();
        System.out.println("[Thread 1] Finished - All jobs loaded to JobQueue.");
    }
}
