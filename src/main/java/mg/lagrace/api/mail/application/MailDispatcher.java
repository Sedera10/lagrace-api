package mg.lagrace.api.mail.application;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Exécute les envois d'e-mails en arrière-plan pour que la requête HTTP n'attende pas
 * le dialogue SMTP (connexion, TLS, authentification), qui prend plusieurs secondes.
 */
@Component
public class MailDispatcher {
    private final ExecutorService executor = Executors.newFixedThreadPool(2, new MailThreadFactory());

    /**
     * Lance la tâche après la validation de la transaction en cours (le code est alors bien en base),
     * ou immédiatement s'il n'y a pas de transaction. Rien n'est envoyé si la transaction est annulée.
     */
    public void dispatchAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    executor.execute(task);
                }
            });
        } else {
            executor.execute(task);
        }
    }

    @PreDestroy
    void shutdown() throws InterruptedException {
        executor.shutdown();
        executor.awaitTermination(15, TimeUnit.SECONDS);
    }

    private static final class MailThreadFactory implements ThreadFactory {
        private final AtomicInteger counter = new AtomicInteger();

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "mail-sender-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
