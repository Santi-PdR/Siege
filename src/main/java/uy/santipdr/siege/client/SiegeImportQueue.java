package uy.santipdr.siege.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Cola de importacion de musica personal.
 *
 * Antes solo se podia bajar un link por vez y, si el primero fallaba (red caida
 * a mitad de la descarga, YouTube devolviendo un 429, ffmpeg cortado), el
 * jugador tenia que acordarse de volver a pegarlo. Peor: mientras tanto la
 * pantalla decia "ya hay una descarga en curso" y no lo dejaba encolar el resto
 * de su lista.
 *
 * Esta clase es el estado de esa espera, sin hilos ni red: guarda los links en
 * orden, decide cual toca, reintenta con espera creciente y deja un historial
 * corto de lo que salio bien para que la pantalla lo pueda decir.
 *
 * Reglas:
 * - Un link repetido no se encola dos veces (el mismo tema dos veces es un
 *   pedido, no una cola).
 * - Tres intentos como maximo, con 10 s y 60 s de espera. Un fallo permanente
 *   no bloquea a los demas: se salta y sigue el siguiente.
 * - La cola se puede reconstruir desde la libreta guardada, asi cerrar el juego
 *   no deja temas a medio bajar sin recordatorio.
 */
public final class SiegeImportQueue {
    public static final int MAX_ATTEMPTS = 3;
    private static final long FIRST_RETRY_MS = 10_000L;
    private static final long SECOND_RETRY_MS = 60_000L;
    private static final int MAX_ENTRIES = SiegePersonalLibrary.MAX_TRACKS;
    private static final int HISTORY = 6;

    public enum State { WAITING, RUNNING, DONE, FAILED }

    /** Un link en la cola. Se copia fuera para que nadie lo mutile desde la UI. */
    public record Entry(String link, String title, int attempts, State state, long dueAt, String reason) {
        public boolean retryable() { return state == State.WAITING && attempts > 0; }
    }

    private final List<Entry> entries = new ArrayList<>();

    /** Encola un link. Devuelve false si ya estaba o si la cola esta llena. */
    public synchronized boolean enqueue(String title, String link, long now) {
        if (link == null || link.isBlank()) return false;
        if (entries.size() >= MAX_ENTRIES) return false;
        for (Entry entry : entries) {
            if (entry.link().equals(link) && entry.state() != State.FAILED) return false;
        }
        entries.add(new Entry(link, title == null ? "" : title, 0, State.WAITING, now, ""));
        return true;
    }

    /** Cola un link que ya estaba en la libreta y nunca se bajo. */
    public synchronized int enqueueMissing(List<String> links, List<String> titles, long now) {
        int added = 0;
        for (int i = 0; i < links.size(); i++) {
            String title = i < titles.size() ? titles.get(i) : "";
            if (enqueue(title, links.get(i), now)) added++;
        }
        return added;
    }

    public synchronized boolean hasWork(long now) {
        return nextDue(now) != null;
    }

    public synchronized int pending() {
        int count = 0;
        for (Entry entry : entries) {
            if (entry.state() == State.WAITING || entry.state() == State.RUNNING) count++;
        }
        return count;
    }

    public synchronized int running() {
        int count = 0;
        for (Entry entry : entries) if (entry.state() == State.RUNNING) count++;
        return count;
    }

    public synchronized int failed() {
        int count = 0;
        for (Entry entry : entries) if (entry.state() == State.FAILED) count++;
        return count;
    }

    public synchronized int size() { return entries.size(); }

    /** El proximo trabajo vencido, ya marcado como en curso. Null si no hay. */
    public synchronized Entry takeNext(long now) {
        Entry next = nextDue(now);
        if (next == null) return null;
        int index = entries.indexOf(next);
        Entry running = new Entry(next.link(), next.title(), next.attempts(), State.RUNNING, next.dueAt(), "");
        entries.set(index, running);
        return running;
    }

    /**
     * El proximo trabajo vencido, si no hay uno corriendo.
     *
     * La cola no entrega un segundo trabajo mientras el primero esta en curso:
     * la descarga comparte un solo hilo de trabajo y dos yt-dlp a la vez sobre
     * la misma carpeta se pelean por los nombres. Es una regla de la cola, no
     * de quien la usa.
     */
    private Entry nextDue(long now) {
        for (Entry entry : entries) {
            if (entry.state() == State.RUNNING) return null;
        }
        for (Entry entry : entries) {
            if (entry.state() == State.WAITING && entry.dueAt() <= now) return entry;
        }
        return null;
    }

    /**
     * Cierra un trabajo. Un fallo se reintenta con espera creciente hasta
     * {@link #MAX_ATTEMPTS}; despues queda fallado y deja de estorbar.
     */
    public synchronized void complete(Entry entry, boolean ok, String reason, long now) {
        if (entry == null) return;
        int index = indexOf(entry.link());
        if (index < 0) return;
        Entry current = entries.get(index);
        if (ok) {
            entries.set(index, new Entry(current.link(), current.title(), current.attempts(),
                    State.DONE, now, ""));
            trimHistory();
            return;
        }
        int attempts = current.attempts() + 1;
        if (attempts >= MAX_ATTEMPTS) {
            entries.set(index, new Entry(current.link(), current.title(), attempts,
                    State.FAILED, now, reason == null ? "" : reason));
            return;
        }
        long delay = attempts == 1 ? FIRST_RETRY_MS : SECOND_RETRY_MS;
        entries.set(index, new Entry(current.link(), current.title(), attempts,
                State.WAITING, now + delay, reason == null ? "" : reason));
    }

    /** Vuelve a poner un fallado al final de la cola para intentarlo de nuevo. */
    public synchronized boolean retry(String link, long now) {
        int index = indexOf(link);
        if (index < 0) return false;
        Entry current = entries.get(index);
        if (current.state() != State.FAILED) return false;
        entries.set(index, new Entry(current.link(), current.title(), 0, State.WAITING, now, ""));
        return true;
    }

    /** Reintenta de una vez todo lo que quedo fallado. */
    public synchronized int retryAll(long now) {
        int retried = 0;
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.state() != State.FAILED) continue;
            entries.set(i, new Entry(entry.link(), entry.title(), 0, State.WAITING, now, ""));
            retried++;
        }
        return retried;
    }

    public synchronized List<Entry> snapshot() {
        return List.copyOf(entries);
    }

    /** Quita los terminados: la pantalla solo conserva lo que tiene que hacer. */
    public synchronized int clearFinished() {
        int before = entries.size();
        entries.removeIf(entry -> entry.state() == State.DONE);
        return before - entries.size();
    }

    public synchronized void clear() { entries.clear(); }

    private int indexOf(String link) {
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).link().equals(link)) return i;
        return -1;
    }

    /** Deja como mucho {@link #HISTORY} completados, los mas nuevos al final. */
    private void trimHistory() {
        int done = 0;
        for (Entry entry : entries) if (entry.state() == State.DONE) done++;
        while (done > HISTORY) {
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).state() == State.DONE) {
                    entries.remove(i);
                    break;
                }
            }
            done--;
        }
    }
}
