package vn.tuyendung.backend.candidate.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Chỉ chạy sau khi transaction upload CV commit, để thread bất đồng bộ đọc được bản ghi vừa lưu.
 */
@Component
public class CvExtractionListener {

    private final CvExtractionService cvExtractionService;

    public CvExtractionListener(CvExtractionService cvExtractionService) {
        this.cvExtractionService = cvExtractionService;
    }

    @Async("cvExtractionExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCvExtractionRequested(CvExtractionRequestedEvent event) {
        cvExtractionService.extract(event.cvId());
    }
}
