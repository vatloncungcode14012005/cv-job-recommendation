package vn.tuyendung.backend.candidate.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.candidate.dto.HoSoResponse;
import vn.tuyendung.backend.candidate.dto.ProfileCreateRequest;
import vn.tuyendung.backend.candidate.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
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
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.Locale;

@Service
public class HoSoUngVienService {

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;
    private final CvRepository cvRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final EmbeddingRepository embeddingRepository;
    private final TaiKhoanRepository taiKhoanRepository;

    public HoSoUngVienService(HoSoUngVienRepository hoSoUngVienRepository,
                              KetQuaGoiYRepository ketQuaGoiYRepository,
                              CvRepository cvRepository,
                              KyNangUngVienRepository kyNangUngVienRepository,
                              KinhNghiemRepository kinhNghiemRepository,
                              HocVanRepository hocVanRepository,
                              EmbeddingRepository embeddingRepository,
                              TaiKhoanRepository taiKhoanRepository) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.ketQuaGoiYRepository = ketQuaGoiYRepository;
        this.cvRepository = cvRepository;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.embeddingRepository = embeddingRepository;
        this.taiKhoanRepository = taiKhoanRepository;
    }

    @Transactional
    public HoSoResponse createHoSo(TaiKhoan account, ProfileCreateRequest request) {
        HoSoUngVien existing = hoSoUngVienRepository.findByTaiKhoanAccountId(account.getAccountId()).orElse(null);
        if (existing != null && existing.getDeletedAt() == null) {
            throw new HoSoDaTonTaiException(account.getAccountId());
        }
        OffsetDateTime now = OffsetDateTime.now();
        HoSoUngVien hoSo = existing != null ? existing : new HoSoUngVien();
        hoSo.setTaiKhoan(account);
        hoSo.setDeletedAt(null);
        hoSo.setFullName(request.fullName());
        hoSo.setPhone(request.phone());
        hoSo.setLocation(request.location());
        hoSo.setDesiredPosition(request.desiredPosition());
        hoSo.setDesiredSalaryMin(request.desiredSalaryMin());
        hoSo.setDesiredSalaryMax(request.desiredSalaryMax());
        hoSo.setWorkType(parseWorkType(request.workType()));
        hoSo.setVisibilityFlag(true);
        hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
        hoSo.setUpdatedAt(now);
        HoSoUngVien saved = hoSoUngVienRepository.save(hoSo);
        return toResponse(saved, account.getEmail());
    }

    @Transactional
    public HoSoResponse updateHoSo(TaiKhoan account, ProfileUpdateRequest request) {
        HoSoUngVien hoSo = requireActiveProfile(account.getAccountId());
        hoSo.setFullName(request.fullName());
        hoSo.setPhone(request.phone());
        hoSo.setLocation(request.location());
        hoSo.setDesiredPosition(request.desiredPosition());
        hoSo.setDesiredSalaryMin(request.desiredSalaryMin());
        hoSo.setDesiredSalaryMax(request.desiredSalaryMax());
        hoSo.setWorkType(parseWorkType(request.workType()));
        if (request.visibilityFlag() != null) {
            hoSo.setVisibilityFlag(request.visibilityFlag());
        }
        OffsetDateTime now = OffsetDateTime.now();
        hoSo.setUpdatedAt(now);
        HoSoUngVien saved = hoSoUngVienRepository.save(hoSo);
        // QT-02 bước 3: hồ sơ thay đổi thì gợi ý đã lưu không còn đáng tin.
        ketQuaGoiYRepository.danhDauCanTinhLai(saved.getProfileId(), now);
        return toResponse(saved, account.getEmail());
    }

    @Transactional
    public HoSoResponse updateVisibility(TaiKhoan account, boolean visibilityFlag) {
        HoSoUngVien hoSo = requireActiveProfile(account.getAccountId());
        hoSo.setVisibilityFlag(visibilityFlag);
        hoSo.setUpdatedAt(OffsetDateTime.now());
        HoSoUngVien saved = hoSoUngVienRepository.save(hoSo);
        return toResponse(saved, account.getEmail());
    }

    @Transactional(readOnly = true)
    public HoSoResponse getHoSo(TaiKhoan account) {
        HoSoUngVien hoSo = requireActiveProfile(account.getAccountId());
        return toResponse(hoSo, account.getEmail());
    }

    /**
     * NFR-06 (Nghị định 13/2023): rút đồng ý xử lý dữ liệu cá nhân, xóa mềm hồ sơ và CV,
     * xóa dữ liệu trích xuất (kỹ năng, kinh nghiệm, học vấn) + embedding, hết hạn cache gợi ý
     * để ẩn ngay khỏi nhà tuyển dụng. Tệp CV vật lý sẽ được dọn sau 30 ngày bởi {@link CvFilePurgeService}.
     */
    @Transactional
    public void withdrawConsentAndDeleteData(TaiKhoan account) {
        HoSoUngVien hoSo = requireActiveProfile(account.getAccountId());
        Long profileId = hoSo.getProfileId();
        OffsetDateTime now = OffsetDateTime.now();

        hoSo.setDeletedAt(now);
        hoSo.setVisibilityFlag(false);
        hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
        hoSo.setUpdatedAt(now);
        hoSoUngVienRepository.save(hoSo);

        cvRepository.softDeleteAllByProfile(profileId, now);
        kyNangUngVienRepository.deleteByProfile(profileId);
        kinhNghiemRepository.deleteByProfile(profileId);
        hocVanRepository.deleteByProfile(profileId);
        embeddingRepository.deleteByProfileId(profileId);
        ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);

        taiKhoanRepository.findById(account.getAccountId()).ifPresent(taiKhoan -> {
            taiKhoan.setConsentAt(null);
            taiKhoanRepository.save(taiKhoan);
        });
    }

    private HoSoUngVien requireActiveProfile(Long accountId) {
        return hoSoUngVienRepository.findByTaiKhoanAccountId(accountId)
                .filter(profile -> profile.getDeletedAt() == null)
                .orElseThrow(() -> new HoSoNotFoundException(accountId));
    }

    private HinhThucLamViec parseWorkType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return switch (normalized) {
            case "FULLTIME", "FULL_TIME", "TOAN_THOI_GIAN" -> HinhThucLamViec.FULLTIME;
            case "PARTTIME", "PART_TIME", "BAN_THOI_GIAN" -> HinhThucLamViec.PARTTIME;
            case "REMOTE", "TU_XA" -> HinhThucLamViec.REMOTE;
            case "INTERNSHIP", "THUC_TAP" -> HinhThucLamViec.INTERNSHIP;
            default -> throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "HOSO_INVALID_WORK_TYPE",
                    "Hình thức làm việc không hợp lệ."
            );
        };
    }

    private HoSoResponse toResponse(HoSoUngVien hoSo, String email) {
        return new HoSoResponse(
                hoSo.getProfileId(),
                hoSo.getAccountId(),
                hoSo.getFullName(),
                email,
                hoSo.getPhone(),
                hoSo.getLocation(),
                hoSo.getDesiredPosition(),
                hoSo.getDesiredSalaryMin(),
                hoSo.getDesiredSalaryMax(),
                hoSo.getWorkType() != null ? hoSo.getWorkType().name() : null,
                hoSo.getVisibilityFlag(),
                hoSo.getProfileStatus(),
                hoSo.getUpdatedAt()
        );
    }
}
