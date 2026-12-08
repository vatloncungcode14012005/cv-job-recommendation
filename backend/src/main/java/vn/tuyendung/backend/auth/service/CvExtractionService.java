package vn.tuyendung.backend.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import vn.tuyendung.backend.auth.entity.Cv;
import vn.tuyendung.backend.auth.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.repository.CvRepository;

import java.time.OffsetDateTime;

/**
 * Trích xuất CV bất đồng bộ (M10): gọi ai-service và ghi {@code extraction_status}/{@code extracted_text}.
 * Không giữ transaction trong lúc gọi HTTP — chỉ đọc CV, gọi AI, rồi UPDATE ngắn.
 */
@Service
public class CvExtractionService {

    static final int MAX_TEXT_CHARS = 200_000;
    private static final MediaType DOCX_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final Logger log = LoggerFactory.getLogger(CvExtractionService.class);

    private final CvRepository cvRepository;
    private final CvStorageService cvStorageService;
    private final AiExtractionClient aiExtractionClient;

    public CvExtractionService(CvRepository cvRepository,
                               CvStorageService cvStorageService,
                               AiExtractionClient aiExtractionClient) {
        this.cvRepository = cvRepository;
        this.cvStorageService = cvStorageService;
        this.aiExtractionClient = aiExtractionClient;
    }

    public void extract(Long cvId) {
        Cv cv = cvRepository.findById(cvId).orElse(null);
        if (cv == null || cv.getDeletedAt() != null) {
            return;
        }
        if (cv.getExtractionStatus() == TrangThaiTrichXuat.DONE) {
            return;
        }

        OffsetDateTime now = OffsetDateTime.now();
        String text;
        try {
            byte[] data = cvStorageService.doc(cv.getFilePath());
            text = aiExtractionClient.extractText(tenGoiGuiLen(cv), mediaType(cv.getFileType()), data);
        } catch (Exception exception) {
            log.warn("Trích xuất CV {} thất bại: {}", cvId, exception.getMessage());
            cvRepository.updateExtractionResult(cvId, TrangThaiTrichXuat.FAILED, null, now);
            return;
        }

        int daCapNhat = cvRepository.updateExtractionResult(
                cvId, TrangThaiTrichXuat.DONE, gioiHanDoDai(text), now);
        if (daCapNhat > 0) {
            // M11: có CV đã trích xuất thì hồ sơ chuyển từ NO_CV sang PENDING_CONFIRM.
            cvRepository.markProfilePendingConfirm(cvId);
        }
    }

    private String tenGoiGuiLen(Cv cv) {
        return cv.getFileType() == LoaiTepCv.PDF ? "cv.pdf" : "cv.docx";
    }

    private MediaType mediaType(LoaiTepCv fileType) {
        return fileType == LoaiTepCv.PDF ? MediaType.APPLICATION_PDF : DOCX_MEDIA_TYPE;
    }

    private String gioiHanDoDai(String text) {
        if (text.length() <= MAX_TEXT_CHARS) {
            return text;
        }
        return text.substring(0, MAX_TEXT_CHARS);
    }
}
