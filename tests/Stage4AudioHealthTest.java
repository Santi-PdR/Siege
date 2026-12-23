import uy.santipdr.siege.client.SiegeAudioHealth;

/** Deterministic retry-timing checks for a Java runner; no OpenAL involved. */
public final class Stage4AudioHealthTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        SiegeAudioHealth health = new SiegeAudioHealth();
        health.begin(0);
        check(!health.recover(5000, false), "debounce begins");
        check(health.recover(8000, false), "first retry");
        check(!health.recover(13000, false), "second debounce begins");
        check(health.recover(16000, false), "second retry");
        check(!health.recover(75999, false), "cooldown bounds retries");
        check(health.recover(76000, false), "device can recover later");
        check(!health.recover(76001, false), "no tight retry loop");
        check(!health.recover(77000, true), "observed playing needs no retry");
    }
}
