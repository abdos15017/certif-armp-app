package mr.armp.certification.attempts;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "armp.sessions.expiry-enabled", matchIfMissing = true)
class AttemptExpiry {
    private static final Logger LOG = LoggerFactory.getLogger(AttemptExpiry.class);
    private final AttemptFinalization finalization;
    private final AttemptConnectivity connectivity;

    AttemptExpiry(AttemptFinalization finalization,AttemptConnectivity connectivity) {
        this.finalization = finalization;
        this.connectivity=connectivity;
    }

    @Scheduled(fixedDelayString = "${armp.sessions.expiry-delay-ms:5000}")
    void process() {
        for(String id:connectivity.overdue()) {
            try {connectivity.expire(id);} catch(RuntimeException failure){LOG.error("Annulation réseau à retenter ({})",failure.getClass().getSimpleName());}
        }
        for (String id : finalization.dueSessions()) {
            try {
                finalization.expire(id);
            } catch (RuntimeException failure) {
                LOG.error("La clôture de la session {} sera retentée ({})", id, failure.getClass().getSimpleName());
            }
        }
    }
}
