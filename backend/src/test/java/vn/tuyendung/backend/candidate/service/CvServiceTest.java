package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import vn.tuyendung.backend.candidate.dto.CvExtractionResponse;
import vn.tuyendung.backend.candidate.dto.CvResponse;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvServiceTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\nnoi dung cv thu nghiem".getBytes(StandardCharsets.UTF_8);

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    @Mock
    private CvRepository cvRepository;

    @Mock
    private CvStorageService cvStorageService;

    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;

    @Mock
    private KinhNghiemRepository kinhNghiemRepository;

    @Mock
    private HocVanRepository hocVanRepository;

    @Mock
    private EmbeddingRepository embeddingRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private CvService service;

    @BeforeEach
    void setUp() {
        service = new CvService(
                hoSoUngVienRepository,
                cvRepository,
                cvStorageService,
                kyNangUngVienRepository,
                kinhNghiemRepository,
                hocVanRepository,
                embeddingRepository,
                ketQuaGoiYRepository,
                eventPublisher);
    }

    @Test
    void uploadFirstCvSetsPrimaryAndPending() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(0L);
        when(cvRepository.findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(eq(2L), anyString()))
                .thenReturn(Optional.empty());
        when(cvStorageService.luu(eq(2L), any(byte[].class), eq("pdf"))).thenReturn("2/abc.pdf");
        when(cvRepository.save(any(Cv.class))).thenAnswer(invocation -> {
            Cv cv = invocation.getArgument(0);
            cv.setCvId(1L);
            return cv;
        });

        CvResponse response = service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES));

        assertThat(response.cvId()).isEqualTo(1L);
        assertThat(response.fileType()).isEqualTo(LoaiTepCv.PDF);
        assertThat(response.isPrimary()).isTrue();
        assertThat(response.extractionStatus()).isEqualTo(TrangThaiTrichXuat.PENDING);
        assertThat(response.fileSizeKb()).isEqualTo(1);

        ArgumentCaptor<Cv> captor = ArgumentCaptor.forClass(Cv.class);
        verify(cvRepository).save(captor.capture());
        Cv saved = captor.getValue();
        assertThat(saved.getFilePath()).isEqualTo("2/abc.pdf");
        assertThat(saved.getChecksum()).hasSize(64);
        assertThat(saved.getFileName()).isEqualTo("cv.pdf");

        // M10: sự kiện trích xuất chỉ phát sau khi lưu CV thành công.
        verify(eventPublisher).publishEvent(new CvExtractionRequestedEvent(1L));
    }

    @Test
    void uploadSecondCvIsNotPrimary() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);
        when(cvRepository.findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(eq(2L), anyString()))
                .thenReturn(Optional.empty());
        when(cvStorageService.luu(eq(2L), any(byte[].class), eq("pdf"))).thenReturn("2/abc.pdf");
        when(cvRepository.save(any(Cv.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CvResponse response = service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES));

        assertThat(response.isPrimary()).isFalse();
    }

    @Test
    void uploadRejectsWrongSignatureEvenWithPdfExtension() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", "day khong phai pdf".getBytes(StandardCharsets.UTF_8))))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("CV_INVALID_FILE_TYPE"));

        verify(cvRepository, never()).save(any(Cv.class));
        verify(cvStorageService, never()).luu(anyLong(), any(byte[].class), anyString());
    }

    @Test
    void uploadRejectsFileLargerThanFiveMegabytes() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));

        byte[] big = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PDF_BYTES, 0, big, 0, PDF_BYTES.length);

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", big)))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("CV_FILE_TOO_LARGE"));
    }

    @Test
    void uploadRejectsWhenFiveCvAlreadyExist() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(5L);

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES)))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("CV_LIMIT_REACHED"));
    }

    @Test
    void uploadRejectsDuplicateChecksum() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);
        when(cvRepository.findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(eq(2L), anyString()))
                .thenReturn(Optional.of(new Cv()));

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES)))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("CV_DUPLICATE"));

        verify(cvStorageService, never()).luu(anyLong(), any(byte[].class), anyString());
    }

    @Test
    void uploadThrowsWhenProfileMissing() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES)))
                .isInstanceOf(HoSoNotFoundException.class);

        verify(cvStorageService, never()).luu(anyLong(), any(byte[].class), anyString());
    }

    @Test
    void uploadDeletesStoredFileWhenSaveFails() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(0L);
        when(cvRepository.findFirstByHoSoProfileIdAndDeletedAtIsNullAndChecksum(eq(2L), anyString()))
                .thenReturn(Optional.empty());
        when(cvStorageService.luu(eq(2L), any(byte[].class), eq("pdf"))).thenReturn("2/abc.pdf");
        when(cvRepository.save(any(Cv.class))).thenThrow(new IllegalStateException("db loi"));

        assertThatThrownBy(() -> service.upload(account, new MockMultipartFile(
                "file", "cv.pdf", "application/pdf", PDF_BYTES)))
                .isInstanceOf(IllegalStateException.class);

        verify(cvStorageService).xoa("2/abc.pdf");
    }

    @Test
    void getExtractionReturnsTextAndStructuredDataWhenDone() {
        TaiKhoan account = account(12L);
        HoSoUngVien profile = hoSo(2L, account);
        profile.setDesiredPosition("Backend Developer");
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(profile));
        Cv cv = cv(6L, true);
        cv.setExtractionStatus(TrangThaiTrichXuat.DONE);
        cv.setExtractedText("Nguyen Van A - Backend Developer");
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(6L, 2L))
                .thenReturn(Optional.of(cv));
        KyNangUngVien skill = new KyNangUngVien();
        skill.setSkillId(1L);
        skill.setSkillName("Java");
        skill.setSource(NguonKyNang.EXTRACTED);
        KinhNghiem exp = new KinhNghiem();
        exp.setExpId(2L);
        exp.setTitle("Backend Dev");
        exp.setCompany("ACME");
        exp.setStartDate(LocalDate.of(2022, 1, 1));
        HocVan edu = new HocVan();
        edu.setEduId(3L);
        edu.setSchool("HUST");
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L)).thenReturn(List.of(skill));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L)).thenReturn(List.of(exp));
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L)).thenReturn(List.of(edu));

        CvExtractionResponse response = service.getExtraction(account, 6L);

        assertThat(response.extractionStatus()).isEqualTo(TrangThaiTrichXuat.DONE);
        assertThat(response.extractedText()).isEqualTo("Nguyen Van A - Backend Developer");
        assertThat(response.desiredPosition()).isEqualTo("Backend Developer");
        assertThat(response.errorCode()).isNull();
        assertThat(response.skills()).hasSize(1);
        assertThat(response.experiences()).hasSize(1);
        assertThat(response.educations()).hasSize(1);
    }

    @Test
    void getExtractionReturnsMsg03WhenUnsupportedLanguageFailed() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv cv = cv(6L, true);
        cv.setExtractionStatus(TrangThaiTrichXuat.FAILED);
        cv.setExtractedText("__ERROR__:CV_UNSUPPORTED_LANGUAGE");
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(6L, 2L))
                .thenReturn(Optional.of(cv));

        CvExtractionResponse response = service.getExtraction(account, 6L);

        assertThat(response.extractionStatus()).isEqualTo(TrangThaiTrichXuat.FAILED);
        assertThat(response.extractedText()).isNull();
        assertThat(response.errorCode()).isEqualTo("CV_UNSUPPORTED_LANGUAGE");
        assertThat(response.errorMessage())
                .isEqualTo("CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất.");
    }

    @Test
    void getExtractionReturnsMsg02WhenScanFailed() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv cv = cv(6L, true);
        cv.setExtractionStatus(TrangThaiTrichXuat.FAILED);
        cv.setExtractedText("__ERROR__:CV_EXTRACT_EMPTY");
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(6L, 2L))
                .thenReturn(Optional.of(cv));

        CvExtractionResponse response = service.getExtraction(account, 6L);

        assertThat(response.extractionStatus()).isEqualTo(TrangThaiTrichXuat.FAILED);
        assertThat(response.extractedText()).isNull();
        assertThat(response.errorCode()).isEqualTo("CV_EXTRACT_EMPTY");
        assertThat(response.errorMessage())
                .isEqualTo("Không đọc được văn bản trong CV. Vui lòng nhập tay thông tin.");
    }

    @Test
    void getExtractionHidesTextWhilePending() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv cv = cv(6L, true);
        cv.setExtractionStatus(TrangThaiTrichXuat.PENDING);
        cv.setExtractedText("ván bản cũ");
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(6L, 2L))
                .thenReturn(Optional.of(cv));

        CvExtractionResponse response = service.getExtraction(account, 6L);

        assertThat(response.extractionStatus()).isEqualTo(TrangThaiTrichXuat.PENDING);
        assertThat(response.extractedText()).isNull();
    }

    @Test
    void listReturnsActiveCvsInRepositoryOrder() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.findActiveByProfile(2L)).thenReturn(List.of(cv(5L, true), cv(7L, false)));

        List<CvResponse> responses = service.list(account);

        assertThat(responses).extracting(CvResponse::cvId).containsExactly(5L, 7L);
        assertThat(responses.get(0).isPrimary()).isTrue();
        assertThat(responses.get(1).isPrimary()).isFalse();
    }

    @Test
    void listThrowsWhenProfileMissing() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(account))
                .isInstanceOf(HoSoNotFoundException.class);

        verify(cvRepository, never()).findActiveByProfile(anyLong());
    }

    @Test
    void deleteNonPrimaryKeepsCurrentPrimary() {
        TaiKhoan account = account(12L);
        HoSoUngVien hoSo = hoSo(2L, account);
        Cv cv = cv(9L, false);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo));
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(9L, 2L))
                .thenReturn(Optional.of(cv));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);

        service.delete(account, 9L);

        assertThat(cv.getDeletedAt()).isNotNull();
        assertThat(cv.getIsPrimary()).isFalse();
        verify(cvRepository).saveAndFlush(cv);
        verify(cvRepository, never()).findActiveExcept(anyLong(), anyLong());
        verify(hoSoUngVienRepository, never()).save(any(HoSoUngVien.class));
        verify(cvStorageService, never()).xoa(anyString());
    }

    @Test
    void deletePrimaryPromotesFirstRemainingNewestCvAndInvalidatesCache() {
        TaiKhoan account = account(12L);
        HoSoUngVien hoSo = hoSo(2L, account);
        Cv primary = cv(10L, true);
        Cv newest = cv(11L, false);
        Cv older = cv(3L, false);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo));
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(10L, 2L))
                .thenReturn(Optional.of(primary));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(2L);
        when(cvRepository.findActiveExcept(2L, 10L)).thenReturn(List.of(newest, older));

        service.delete(account, 10L);

        assertThat(primary.getDeletedAt()).isNotNull();
        assertThat(primary.getIsPrimary()).isFalse();
        assertThat(newest.getIsPrimary()).isTrue();
        assertThat(newest.getUpdatedAt()).isNotNull();
        assertThat(older.getIsPrimary()).isFalse();
        verify(cvRepository).save(newest);
        verify(cvRepository, never()).save(older);
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
    }

    @Test
    void deleteLastCvSetsProfileToNoCvAndDeletesEmbeddingAndCache() {
        TaiKhoan account = account(12L);
        HoSoUngVien hoSo = hoSo(2L, account);
        hoSo.setProfileStatus(TrangThaiHoSo.CONFIRMED);
        Cv primary = cv(10L, true);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo));
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(10L, 2L))
                .thenReturn(Optional.of(primary));
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(0L);

        service.delete(account, 10L);

        assertThat(hoSo.getProfileStatus()).isEqualTo(TrangThaiHoSo.NO_CV);
        verify(hoSoUngVienRepository).save(hoSo);
        verify(embeddingRepository).deleteByProfileId(2L);
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
        verify(cvRepository, never()).findActiveExcept(anyLong(), anyLong());
    }

    @Test
    void deleteUnknownOrDeletedCvThrowsNotFound() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(99L, 2L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(account, 99L))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("CV_NOT_FOUND");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                });

        verify(cvRepository, never()).saveAndFlush(any(Cv.class));
    }

    @Test
    void setPrimaryClearsPreviousPrimaryBeforeSavingNewOne() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv old = cv(5L, true);
        Cv fresh = cv(7L, false);
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(7L, 2L))
                .thenReturn(Optional.of(fresh));
        when(cvRepository.findPrimary(2L)).thenReturn(Optional.of(old));
        when(cvRepository.save(any(Cv.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CvResponse response = service.setPrimary(account, 7L);

        InOrder inOrder = inOrder(cvRepository);
        inOrder.verify(cvRepository).saveAndFlush(old);
        inOrder.verify(cvRepository).save(fresh);
        assertThat(old.getIsPrimary()).isFalse();
        assertThat(fresh.getIsPrimary()).isTrue();
        assertThat(response.cvId()).isEqualTo(7L);
        assertThat(response.isPrimary()).isTrue();
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
    }

    @Test
    void setPrimaryIsIdempotentWhenAlreadyPrimary() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv primary = cv(5L, true);
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(5L, 2L))
                .thenReturn(Optional.of(primary));

        CvResponse response = service.setPrimary(account, 5L);

        assertThat(response.cvId()).isEqualTo(5L);
        assertThat(response.isPrimary()).isTrue();
        verify(cvRepository, never()).findPrimary(anyLong());
        verify(cvRepository, never()).saveAndFlush(any(Cv.class));
        verify(cvRepository, never()).save(any(Cv.class));
    }

    @Test
    void setPrimaryWorksWhenProfileHasNoPrimaryYet() {
        TaiKhoan account = account(12L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo(2L, account)));
        Cv fresh = cv(7L, false);
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(7L, 2L))
                .thenReturn(Optional.of(fresh));
        when(cvRepository.findPrimary(2L)).thenReturn(Optional.empty());
        when(cvRepository.save(any(Cv.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CvResponse response = service.setPrimary(account, 7L);

        assertThat(response.isPrimary()).isTrue();
        verify(cvRepository, never()).saveAndFlush(any(Cv.class));
        verify(cvRepository).save(fresh);
    }

    private HoSoUngVien hoSo(Long profileId, TaiKhoan account) {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(profileId);
        hoSo.setTaiKhoan(account);
        hoSo.setFullName("Nguyen Van A");
        hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
        return hoSo;
    }

    private Cv cv(Long cvId, boolean primary) {
        Cv cv = new Cv();
        cv.setCvId(cvId);
        cv.setFileName("cv-" + cvId + ".pdf");
        cv.setFilePath("2/" + cvId + ".pdf");
        cv.setFileType(LoaiTepCv.PDF);
        cv.setFileSizeKb(1);
        cv.setUploadedAt(OffsetDateTime.now());
        cv.setUpdatedAt(OffsetDateTime.now());
        cv.setIsPrimary(primary);
        cv.setExtractionStatus(TrangThaiTrichXuat.PENDING);
        return cv;
    }

    private TaiKhoan account(Long id) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("c@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
