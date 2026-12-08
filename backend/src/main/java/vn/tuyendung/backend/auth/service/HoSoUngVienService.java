package vn.tuyendung.backend.auth.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.tuyendung.backend.auth.dto.HoSoResponse;
import vn.tuyendung.backend.auth.dto.ProfileCreateRequest;
import vn.tuyendung.backend.auth.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.auth.entity.HinhThucLamViec;
import vn.tuyendung.backend.auth.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.KetQuaGoiYRepository;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.Locale;

@Service
public class HoSoUngVienService {

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;

    public HoSoUngVienService(HoSoUngVienRepository hoSoUngVienRepository,
                              KetQuaGoiYRepository ketQuaGoiYRepository) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.ketQuaGoiYRepository = ketQuaGoiYRepository;
    }

    @Transactional
    public HoSoResponse createHoSo(TaiKhoan account, ProfileCreateRequest request) {
        if (hoSoUngVienRepository.findByTaiKhoanAccountId(account.getAccountId()).isPresent()) {
            throw new HoSoDaTonTaiException(account.getAccountId());
        }
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setTaiKhoan(account);
        hoSo.setFullName(request.hoTen());
        hoSo.setPhone(request.sdt());
        hoSo.setLocation(request.diaChi());
        hoSo.setDesiredPosition(request.viTriMongMuon());
        hoSo.setDesiredSalaryMin(request.luongMin());
        hoSo.setDesiredSalaryMax(request.luongMax());
        hoSo.setWorkType(parseWorkType(request.hinhThucLam()));
        hoSo.setVisibilityFlag(true);
        hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
        hoSo.setUpdatedAt(OffsetDateTime.now());
        HoSoUngVien saved = hoSoUngVienRepository.save(hoSo);
        return toResponse(saved, account.getEmail());
    }

    @Transactional
    public HoSoResponse updateHoSo(TaiKhoan account, ProfileUpdateRequest request) {
        HoSoUngVien hoSo = hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
        hoSo.setFullName(request.hoTen());
        hoSo.setPhone(request.sdt());
        hoSo.setLocation(request.diaChi());
        hoSo.setDesiredPosition(request.viTriMongMuon());
        hoSo.setDesiredSalaryMin(request.luongMin());
        hoSo.setDesiredSalaryMax(request.luongMax());
        hoSo.setWorkType(parseWorkType(request.hinhThucLam()));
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
        HoSoUngVien hoSo = hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
        hoSo.setVisibilityFlag(visibilityFlag);
        hoSo.setUpdatedAt(OffsetDateTime.now());
        HoSoUngVien saved = hoSoUngVienRepository.save(hoSo);
        return toResponse(saved, account.getEmail());
    }

    @Transactional(readOnly = true)
    public HoSoResponse getHoSo(TaiKhoan account) {
        HoSoUngVien hoSo = hoSoUngVienRepository
                .findByTaiKhoanAccountId(account.getAccountId())
                .orElseThrow(() -> new HoSoNotFoundException(account.getAccountId()));
        return toResponse(hoSo, account.getEmail());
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
                null,
                hoSo.getDesiredSalaryMin(),
                hoSo.getDesiredSalaryMax(),
                hoSo.getWorkType() != null ? hoSo.getWorkType().name() : null,
                null,
                null,
                hoSo.getVisibilityFlag(),
                hoSo.getProfileStatus(),
                hoSo.getUpdatedAt()
        );
    }
}
