package vn.tuyendung.backend.admin.service;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.admin.dto.AdminThongKeResponse;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

/** M40 — thống kê cơ bản cho quản trị viên (QT-14 bước 4, M-A2). */
@Service
@RequiredArgsConstructor
public class AdminThongKeService {

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final HoSoUngTuyenRepository hoSoUngTuyenRepository;
    private final CvRepository cvRepository;

    @Transactional(readOnly = true)
    public AdminThongKeResponse thongKe() {
        long tongTin = tinTuyenDungRepository.count();
        long tinDraft = tinTuyenDungRepository.countByStatus(TrangThaiTin.DRAFT);
        long tinChoDuyet = tinTuyenDungRepository.countByStatus(TrangThaiTin.PENDING);
        long tinDaDuyet = tinTuyenDungRepository.countByStatus(TrangThaiTin.APPROVED);
        long tinTuChoi = tinTuyenDungRepository.countByStatus(TrangThaiTin.REJECTED);
        long tinDaDong = tinTuyenDungRepository.countByStatus(TrangThaiTin.CLOSED);

        long tongUngVien = taiKhoanRepository.countByRole(VaiTroTaiKhoan.CANDIDATE);
        long ungVienHoatDong = taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE);
        long ungVienChuaXacThuc = taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.UNVERIFIED);
        long ungVienBiKhoa = taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED);

        Map<TrangThaiUngTuyen, Long> demHoSo = hoSoUngTuyenRepository.demHoSoTheoTrangThai();
        long tongHoSoUngTuyen = tongHoSoTong(demHoSo);
        long hoSoDaNop = demHoSo.getOrDefault(TrangThaiUngTuyen.SUBMITTED, 0L);
        long hoSoDaXem = demHoSo.getOrDefault(TrangThaiUngTuyen.VIEWED, 0L);
        long hoSoMoiPhongThien = demHoSo.getOrDefault(TrangThaiUngTuyen.INTERVIEW, 0L);
        long hoSoDaNhan = demHoSo.getOrDefault(TrangThaiUngTuyen.HIRED, 0L);
        long hoSoTuChoi = demHoSo.getOrDefault(TrangThaiUngTuyen.REJECTED, 0L);
        long hoSoDaRut = demHoSo.getOrDefault(TrangThaiUngTuyen.WITHDRAWN, 0L);

        long tongCv = cvRepository.countActive();

        return new AdminThongKeResponse(
                tongTin,
                tinDraft,
                tinChoDuyet,
                tinDaDuyet,
                tinTuChoi,
                tinDaDong,
                tongUngVien,
                ungVienHoatDong,
                ungVienChuaXacThuc,
                ungVienBiKhoa,
                tongHoSoUngTuyen,
                hoSoDaNop,
                hoSoDaXem,
                hoSoMoiPhongThien,
                hoSoDaNhan,
                hoSoTuChoi,
                hoSoDaRut,
                tongCv
        );
    }

    private long tongHoSoTong(Map<TrangThaiUngTuyen, Long> dem) {
        return dem.values().stream().mapToLong(Long::longValue).sum();
    }
}
