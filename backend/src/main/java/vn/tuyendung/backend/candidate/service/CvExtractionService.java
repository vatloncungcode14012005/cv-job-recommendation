package vn.tuyendung.backend.candidate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import vn.tuyendung.backend.candidate.dto.AiExtractionResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import vn.tuyendung.backend.common.service.SkillCatalogMatcher;

/**
 * Trích xuất CV bất đồng bộ (M10, FR-07, UC-07, M42–M43): gọi ai-service kèm danh mục kỹ năng,
 * lưu văn bản thô + kỹ năng (source = EXTRACTED, có category_id) + kinh nghiệm + học vấn, và
 * chuyển hồ sơ từ {@code NO_CV} sang {@code PENDING_CONFIRM} ngay cả khi trích xuất FAILED
 * (CV ảnh scan / ngôn ngữ chưa hỗ trợ) để ứng viên vào nhập tay.
 */
@Service
public class CvExtractionService {

    static final int MAX_TEXT_CHARS = 200_000;
    static final String ERROR_PREFIX = "__ERROR__:";
    private static final MediaType DOCX_MEDIA_TYPE =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    private static final Logger log = LoggerFactory.getLogger(CvExtractionService.class);

    private final CvRepository cvRepository;
    private final CvStorageService cvStorageService;
    private final AiExtractionClient aiExtractionClient;
    private final SkillCatalogRepository skillCatalogRepository;
    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final TransactionTemplate transactionTemplate;

    public CvExtractionService(CvRepository cvRepository,
                               CvStorageService cvStorageService,
                               AiExtractionClient aiExtractionClient,
                               SkillCatalogRepository skillCatalogRepository,
                               HoSoUngVienRepository hoSoUngVienRepository,
                               KyNangUngVienRepository kyNangUngVienRepository,
                               KinhNghiemRepository kinhNghiemRepository,
                               HocVanRepository hocVanRepository,
                               TransactionTemplate transactionTemplate) {
        this.cvRepository = cvRepository;
        this.cvStorageService = cvStorageService;
        this.aiExtractionClient = aiExtractionClient;
        this.skillCatalogRepository = skillCatalogRepository;
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public void extract(Long cvId) {
        Cv cv = cvRepository.findByIdWithProfile(cvId).orElse(null);
        if (cv == null || cv.getDeletedAt() != null) {
            return;
        }
        if (cv.getExtractionStatus() == TrangThaiTrichXuat.DONE) {
            return;
        }

        OffsetDateTime now = OffsetDateTime.now();
        AiExtractionResponse result;
        List<SkillCatalogEntry> catalog;
        try {
            byte[] data = cvStorageService.doc(cv.getFilePath());
            catalog = skillCatalogRepository.findActiveSkills();
            result = aiExtractionClient.extract(tenGoiGuiLen(cv), mediaType(cv.getFileType()), data, catalog);
        } catch (Exception exception) {
            log.warn("Trích xuất CV {} thất bại: {}", cvId, exception.getMessage());
            String errorCode = (exception instanceof AiExtractionException extractionEx
                    && extractionEx.getErrorCode() != null
                    && !extractionEx.getErrorCode().isBlank())
                    ? extractionEx.getErrorCode()
                    : "CV_EXTRACT_FAILED";
            int failedUpdated = cvRepository.updateExtractionResult(
                    cvId, TrangThaiTrichXuat.FAILED, ERROR_PREFIX + errorCode, now);
            if (failedUpdated > 0) {
                // CV ảnh scan hoặc ngôn ngữ chưa hỗ trợ vẫn đưa hồ sơ sang PENDING_CONFIRM để ứng viên nhập tay.
                cvRepository.markProfilePendingConfirm(cvId);
            }
            return;
        }

        int daCapNhat = cvRepository.updateExtractionResult(
                cvId, TrangThaiTrichXuat.DONE, gioiHanDoDai(result.text()), now);
        if (daCapNhat > 0) {
            cvRepository.markProfilePendingConfirm(cvId);
            Long profileId = cv.getHoSo() != null ? cv.getHoSo().getProfileId() : null;
            if (profileId != null) {
                List<SkillCatalogEntry> finalCatalog = catalog;
                transactionTemplate.executeWithoutResult(status ->
                        saveStructuredData(profileId, result, finalCatalog, now));
            }
        }
    }

    private void saveStructuredData(Long profileId,
                                    AiExtractionResponse result,
                                    List<SkillCatalogEntry> catalog,
                                    OffsetDateTime now) {
        HoSoUngVien hoSo = hoSoUngVienRepository.findById(profileId).orElse(null);
        if (hoSo == null) {
            return;
        }
        boolean isConfirmed = hoSo.getProfileStatus() == TrangThaiHoSo.CONFIRMED;

        saveExtractedSkills(hoSo, result.skills(), catalog, now);
        saveExtractedExperiences(hoSo, result.experiences(), isConfirmed, now);
        saveExtractedEducations(hoSo, result.educations(), isConfirmed, now);

        if ((hoSo.getDesiredPosition() == null || hoSo.getDesiredPosition().isBlank())
                && result.desiredPosition() != null
                && !result.desiredPosition().isBlank()) {
            hoSo.setDesiredPosition(truncate(cleanSpaces(result.desiredPosition()), 150));
            hoSo.setUpdatedAt(now);
            hoSoUngVienRepository.save(hoSo);
        }
    }

    private void saveExtractedSkills(HoSoUngVien hoSo,
                                     List<AiExtractionResponse.ExtractedSkill> extractedSkills,
                                     List<SkillCatalogEntry> catalog,
                                     OffsetDateTime now) {
        Long profileId = hoSo.getProfileId();
        kyNangUngVienRepository.deleteByProfileAndSource(profileId, NguonKyNang.EXTRACTED);
        if (extractedSkills == null || extractedSkills.isEmpty()) {
            return;
        }

        Set<String> seenNames = new HashSet<>();
        for (KyNangUngVien existing : kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(profileId)) {
            if (existing.getSkillName() != null) {
                seenNames.add(existing.getSkillName().trim().toLowerCase(Locale.ROOT));
            }
        }

        SkillCatalogMatcher matcher = SkillCatalogMatcher.from(catalog);
        List<KyNangUngVien> toSave = new ArrayList<>();
        for (AiExtractionResponse.ExtractedSkill item : extractedSkills) {
            if (item == null || item.name() == null || item.name().isBlank()) {
                continue;
            }
            String cleanedName = cleanSpaces(item.name());
            Long categoryId = matcher.resolveCategoryId(cleanedName);
            if (categoryId == null) {
                categoryId = item.categoryId();
            }
            String canonicalName = truncate(cleanSpaces(matcher.canonicalName(categoryId, cleanedName)), 100);
            if (canonicalName.isBlank()) {
                continue;
            }
            String dedupeKey = canonicalName.toLowerCase(Locale.ROOT);
            if (!seenNames.add(dedupeKey)) {
                continue;
            }
            KyNangUngVien entity = new KyNangUngVien();
            entity.setHoSo(hoSo);
            entity.setSkillName(canonicalName);
            entity.setCategoryId(categoryId);
            entity.setSource(NguonKyNang.EXTRACTED);
            entity.setUpdatedAt(now);
            toSave.add(entity);
        }
        if (!toSave.isEmpty()) {
            kyNangUngVienRepository.saveAll(toSave);
        }
    }

    private void saveExtractedExperiences(HoSoUngVien hoSo,
                                          List<AiExtractionResponse.ExtractedExperience> extracted,
                                          boolean isConfirmed,
                                          OffsetDateTime now) {
        if (extracted == null || extracted.isEmpty()) {
            return;
        }
        Long profileId = hoSo.getProfileId();
        List<AiExtractionResponse.ExtractedExperience> valid = extracted.stream()
                .filter(item -> item != null
                        && item.title() != null && !item.title().isBlank()
                        && item.company() != null && !item.company().isBlank()
                        && item.startDate() != null
                        && (item.endDate() == null || !item.endDate().isBefore(item.startDate())))
                .toList();
        if (valid.isEmpty()) {
            return;
        }
        if (isConfirmed && !kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(profileId).isEmpty()) {
            return;
        }

        kinhNghiemRepository.deleteByProfile(profileId);
        List<KinhNghiem> entities = valid.stream().map(item -> {
            KinhNghiem entity = new KinhNghiem();
            entity.setHoSo(hoSo);
            entity.setTitle(truncate(cleanSpaces(item.title()), 150));
            entity.setCompany(truncate(cleanSpaces(item.company()), 150));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.endDate());
            entity.setDescription(trimOrNull(item.description()));
            entity.setUpdatedAt(now);
            return entity;
        }).toList();
        kinhNghiemRepository.saveAll(entities);
    }

    private void saveExtractedEducations(HoSoUngVien hoSo,
                                         List<AiExtractionResponse.ExtractedEducation> extracted,
                                         boolean isConfirmed,
                                         OffsetDateTime now) {
        if (extracted == null || extracted.isEmpty()) {
            return;
        }
        Long profileId = hoSo.getProfileId();
        List<AiExtractionResponse.ExtractedEducation> valid = extracted.stream()
                .filter(item -> item != null
                        && item.school() != null && !item.school().isBlank()
                        && (item.startDate() == null || item.endDate() == null
                                || !item.endDate().isBefore(item.startDate())))
                .toList();
        if (valid.isEmpty()) {
            return;
        }
        if (isConfirmed && !hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(profileId).isEmpty()) {
            return;
        }

        hocVanRepository.deleteByProfile(profileId);
        List<HocVan> entities = valid.stream().map(item -> {
            HocVan entity = new HocVan();
            entity.setHoSo(hoSo);
            entity.setSchool(truncate(cleanSpaces(item.school()), 200));
            entity.setMajor(truncateNullable(trimOrNull(item.major()), 150));
            entity.setDegree(truncateNullable(trimOrNull(item.degree()), 100));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.endDate());
            entity.setUpdatedAt(now);
            return entity;
        }).toList();
        hocVanRepository.saveAll(entities);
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

    private static String cleanSpaces(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String truncate(String value, int maxLen) {
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    private static String truncateNullable(String value, int maxLen) {
        return value == null ? null : truncate(value, maxLen);
    }
}
