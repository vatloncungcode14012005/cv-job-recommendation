package vn.tuyendung.backend.candidate.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.candidate.dto.EducationItemRequest;
import vn.tuyendung.backend.candidate.dto.EducationListRequest;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceItemRequest;
import vn.tuyendung.backend.candidate.dto.ExperienceListRequest;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmResponse;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmScreenResponse;
import vn.tuyendung.backend.candidate.dto.SkillItemRequest;
import vn.tuyendung.backend.candidate.dto.SkillListRequest;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import vn.tuyendung.backend.recommendation.service.ProfileVectorRequestedEvent;
import vn.tuyendung.backend.common.service.SkillCatalogMatcher;

/**
 * Màn hình xác nhận hồ sơ (M11, QT-03 bước 3–5): sửa kỹ năng/kinh nghiệm/học vấn,
 * xác nhận hồ sơ, đánh dấu gợi ý cần tính lại và yêu cầu sinh vector (bất đồng bộ).
 */
@Service
public class HoSoXacNhanService {

    private static final String MSG_EMPTY_SKILLS = "Cần ít nhất một kỹ năng để tính điểm phù hợp.";

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final CvRepository cvRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;
    private final EmbeddingRepository embeddingRepository;
    private final SkillCatalogRepository skillCatalogRepository;
    private final ApplicationEventPublisher eventPublisher;

    public HoSoXacNhanService(HoSoUngVienRepository hoSoUngVienRepository,
                              KyNangUngVienRepository kyNangUngVienRepository,
                              KinhNghiemRepository kinhNghiemRepository,
                              HocVanRepository hocVanRepository,
                              CvRepository cvRepository,
                              KetQuaGoiYRepository ketQuaGoiYRepository,
                              EmbeddingRepository embeddingRepository,
                              SkillCatalogRepository skillCatalogRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.cvRepository = cvRepository;
        this.ketQuaGoiYRepository = ketQuaGoiYRepository;
        this.embeddingRepository = embeddingRepository;
        this.skillCatalogRepository = skillCatalogRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public ProfileConfirmScreenResponse getScreen(TaiKhoan account) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        Cv primary = cvRepository.findPrimary(profileId).orElse(null);

        return new ProfileConfirmScreenResponse(
                profileId,
                hoSo.getFullName(),
                hoSo.getDesiredPosition(),
                hoSo.getLocation(),
                hoSo.getProfileStatus(),
                primary == null ? null : primary.getCvId(),
                primary == null ? null : primary.getFileName(),
                primary == null ? null : primary.getExtractionStatus(),
                kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(profileId).stream()
                        .map(this::toResponse).toList(),
                kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(profileId).stream()
                        .map(this::toResponse).toList(),
                hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(profileId).stream()
                        .map(this::toResponse).toList(),
                embeddingRepository.existsByProfileId(profileId));
    }

    @Transactional(readOnly = true)
    public List<SkillResponse> listSkills(TaiKhoan account) {
        HoSoUngVien hoSo = requireProfile(account);
        return kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(hoSo.getProfileId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public List<SkillResponse> replaceSkills(TaiKhoan account, SkillListRequest request) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        boolean daXacNhan = hoSo.getProfileStatus() == TrangThaiHoSo.CONFIRMED;

        // uq_ky_nang_ung_vien phân biệt hoa/thường nên dedupe không phân biệt hoa/thường trước khi lưu.
        Map<String, SkillItemRequest> daGap = new LinkedHashMap<>();
        for (SkillItemRequest item : request.items()) {
            String ten = chuanHoaKhoangTrang(item.name());
            daGap.putIfAbsent(ten.toLowerCase(Locale.ROOT), item);
        }

        kyNangUngVienRepository.deleteByProfile(profileId);
        HoSoUngVien hoSoRef = hoSoUngVienRepository.getReferenceById(profileId);
        SkillCatalogMatcher matcher = SkillCatalogMatcher.from(skillCatalogRepository.findActiveSkills());
        OffsetDateTime now = OffsetDateTime.now();

        List<KyNangUngVien> entities = daGap.values().stream().map(item -> {
            String tenChuan = chuanHoaKhoangTrang(item.name());
            KyNangUngVien entity = new KyNangUngVien();
            entity.setHoSo(hoSoRef);
            entity.setSkillName(tenChuan);
            entity.setCategoryId(matcher.resolveCategoryId(tenChuan));
            entity.setLevel(item.level() == null ? null : item.level().shortValue());
            entity.setSource(NguonKyNang.MANUAL);
            entity.setUpdatedAt(now);
            return entity;
        }).toList();

        List<SkillResponse> responses = kyNangUngVienRepository.saveAll(entities).stream()
                .sorted(Comparator.comparing(KyNangUngVien::getSkillName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toResponse)
                .toList();
        danhDauThayDoi(profileId, daXacNhan);
        return responses;
    }

    @Transactional
    public List<ExperienceResponse> replaceExperiences(TaiKhoan account, ExperienceListRequest request) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        boolean daXacNhan = hoSo.getProfileStatus() == TrangThaiHoSo.CONFIRMED;

        for (ExperienceItemRequest item : request.items()) {
            if (item.endDate() != null && item.endDate().isBefore(item.startDate())) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "HOSO_INVALID_EXPERIENCE",
                        "Ngày kết thúc không được trước ngày bắt đầu.");
            }
        }

        kinhNghiemRepository.deleteByProfile(profileId);
        HoSoUngVien hoSoRef = hoSoUngVienRepository.getReferenceById(profileId);
        OffsetDateTime now = OffsetDateTime.now();

        List<KinhNghiem> entities = request.items().stream().map(item -> {
            KinhNghiem entity = new KinhNghiem();
            entity.setHoSo(hoSoRef);
            entity.setTitle(chuanHoaKhoangTrang(item.title()));
            entity.setCompany(chuanHoaKhoangTrang(item.company()));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.endDate());
            entity.setDescription(trimOrNull(item.description()));
            entity.setUpdatedAt(now);
            return entity;
        }).toList();

        List<ExperienceResponse> responses = kinhNghiemRepository.saveAll(entities).stream()
                .map(this::toResponse)
                .toList();
        danhDauThayDoi(profileId, daXacNhan);
        return responses;
    }

    @Transactional
    public List<EducationResponse> replaceEducations(TaiKhoan account, EducationListRequest request) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();
        boolean daXacNhan = hoSo.getProfileStatus() == TrangThaiHoSo.CONFIRMED;

        for (EducationItemRequest item : request.items()) {
            if (item.startDate() != null && item.endDate() != null
                    && item.endDate().isBefore(item.startDate())) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "HOSO_INVALID_EDUCATION",
                        "Ngày kết thúc không được trước ngày bắt đầu.");
            }
        }

        hocVanRepository.deleteByProfile(profileId);
        HoSoUngVien hoSoRef = hoSoUngVienRepository.getReferenceById(profileId);
        OffsetDateTime now = OffsetDateTime.now();

        List<HocVan> entities = request.items().stream().map(item -> {
            HocVan entity = new HocVan();
            entity.setHoSo(hoSoRef);
            entity.setSchool(chuanHoaKhoangTrang(item.school()));
            entity.setMajor(trimOrNull(item.major()));
            entity.setDegree(trimOrNull(item.degree()));
            entity.setStartDate(item.startDate());
            entity.setEndDate(item.endDate());
            entity.setUpdatedAt(now);
            return entity;
        }).toList();

        List<EducationResponse> responses = hocVanRepository.saveAll(entities).stream()
                .map(this::toResponse)
                .toList();
        danhDauThayDoi(profileId, daXacNhan);
        return responses;
    }

    @Transactional
    public ProfileConfirmResponse confirm(TaiKhoan account) {
        HoSoUngVien hoSo = requireProfile(account);
        Long profileId = hoSo.getProfileId();

        if (cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(profileId) == 0) {
            throw new AuthException(HttpStatus.CONFLICT, "CV_REQUIRED",
                    "Bạn cần tải CV trước khi xác nhận hồ sơ.");
        }
        if (kyNangUngVienRepository.countByHoSoProfileId(profileId) == 0) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "HOSO_EMPTY_SKILLS", MSG_EMPTY_SKILLS);
        }

        OffsetDateTime now = OffsetDateTime.now();
        hoSo.setProfileStatus(TrangThaiHoSo.CONFIRMED);
        hoSo.setUpdatedAt(now);
        hoSoUngVienRepository.save(hoSo);

        // QT-03 bước 5: gợi ý đã lưu không còn đáng tin sau khi xác nhận.
        ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);
        eventPublisher.publishEvent(new ProfileVectorRequestedEvent(profileId));

        return new ProfileConfirmResponse(
                profileId,
                hoSo.getProfileStatus(),
                embeddingRepository.existsByProfileId(profileId));
    }

    private void danhDauThayDoi(Long profileId, boolean daXacNhan) {
        if (!daXacNhan) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now();
        ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);
        eventPublisher.publishEvent(new ProfileVectorRequestedEvent(profileId));
    }

    private HoSoUngVien requireProfile(TaiKhoan account) {
        return hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
    }

    private String chuanHoaKhoangTrang(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private SkillResponse toResponse(KyNangUngVien entity) {
        return new SkillResponse(
                entity.getSkillId(),
                entity.getSkillName(),
                entity.getLevel() == null ? null : entity.getLevel().intValue(),
                entity.getSource());
    }

    private ExperienceResponse toResponse(KinhNghiem entity) {
        return new ExperienceResponse(
                entity.getExpId(),
                entity.getTitle(),
                entity.getCompany(),
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getDescription());
    }

    private EducationResponse toResponse(HocVan entity) {
        return new EducationResponse(
                entity.getEduId(),
                entity.getSchool(),
                entity.getMajor(),
                entity.getDegree(),
                entity.getStartDate(),
                entity.getEndDate());
    }
}
