package vn.tuyendung.backend.job.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class JobAnalysisListener {

    private final JobAnalysisService jobAnalysisService;

    public JobAnalysisListener(JobAnalysisService jobAnalysisService) {
        this.jobAnalysisService = jobAnalysisService;
    }

    @Async("jobAnalysisExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onJobAnalysisRequested(JobAnalysisRequestedEvent event) {
        jobAnalysisService.analyzeWithRetry(event.jobId());
    }
}
