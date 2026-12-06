package br.com.devleo.partecerta.security;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limitador por "janela fixa": no máximo N requisições por chave a cada janela (ex.: 1 min).
 * Fica em memória, o que basta para uma instância só. Com várias instâncias, o limite passaria a valer
 * por instância; aí seria preciso guardar os contadores no Postgres ou num Redis.
 */
public class FixedWindowRateLimiter {

    private record Window(long id, AtomicInteger count) {}

    private final int limit;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public FixedWindowRateLimiter(int limit, Duration window, Clock clock) {
        this.limit = limit;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /** Registra uma tentativa; devolve false se a chave passou do limite nesta janela. */
    public boolean tryAcquire(String key) {
        long current = clock.millis() / windowMillis;
        Window w = windows.compute(key,
                (k, old) -> old == null || old.id() != current ? new Window(current, new AtomicInteger()) : old);
        boolean allowed = w.count().incrementAndGet() <= limit;
        if (windows.size() > 10_000) {
            windows.values().removeIf(x -> x.id() != current);   // limpeza preguiçosa das janelas antigas
        }
        return allowed;
    }

    /** Segundos até a janela atual acabar (vai no cabeçalho Retry-After). */
    public long secondsUntilReset() {
        long now = clock.millis();
        return Math.max(1, (windowMillis - now % windowMillis + 999) / 1000);
    }
}
