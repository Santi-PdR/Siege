import uy.santipdr.siege.client.SiegeImportQueue;

/** Pure queue regression scenarios, prepared for a Java-capable test runner. */
public final class Stage4QueueTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        SiegeImportQueue q = new SiegeImportQueue();
        String a = "https://youtu.be/AAAA";
        String b = "https://youtu.be/BBBB";
        check(q.enqueue("A", a, 0) && q.enqueue("B", b, 0), "enqueue");
        var first = q.takeNext(0);
        check(first != null && q.takeNext(0) == null, "one active download");
        check(!q.removeSelected(first), "active job cannot be removed");
        q.complete(first, true, "", 1);
        var completed = q.snapshot().get(0);
        var selectedB = q.snapshot().get(1);
        q.clearFinished();
        check(q.snapshot().get(0).jobId().equals(selectedB.jobId()), "selection survives history trim");
        check(q.enqueue("A again", a, 2), "re-enqueue after history removal");
        check(!q.removeSelected(completed), "old selection cannot remove new job with same link");
        var runningB = q.takeNext(2);
        check(runningB.jobId().equals(selectedB.jobId()), "identity survives waiting to running");
        q.complete(runningB, false, "offline", 3);
        check(q.snapshot().get(0).jobId().equals(selectedB.jobId()), "identity survives retry delay");
        q.complete(runningB, true, "stale", 4);
        check(q.snapshot().get(0).state() == SiegeImportQueue.State.WAITING, "stale callback ignored");
        check(q.removeSelected(selectedB), "same job can be removed after running ends");
        check(q.size() == 1, "only re-enqueued job remains");
    }
}
