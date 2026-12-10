package vn.tuyendung.backend.recommendation.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class ProfileVectorListener {

    private final ProfileEmbeddingService profileEmbeddingService;

    public ProfileVectorListener(ProfileEmbeddingService profileEmbeddingService) {
        this.profileEmbeddingService = profileEmbeddingService;
    }

    @Async("profileVectorExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProfileVectorRequested(ProfileVectorRequestedEvent event) {
        profileEmbeddingService.generate(event.profileId());
    }
}
