package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.transaction.PlatformTransactionManager;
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

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvExtractionServiceTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4\nnoi dung".getBytes(StandardCharsets.UTF_8);

    @Mock
    private CvRepository cvRepository;
    @Mock
    private CvStorageService cvStorageService;
    @Mock
    private AiExtractionClient aiExtractionClient;
    @Mock
    private SkillCatalogRepository skillCatalogRepository;
    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;
    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;
    @Mock
    private KinhNghiemRepository kinhNghiemRepository;
    @Mock
    private HocVanRepository hocVanRepository;
    @Mock
    private PlatformTransactionManager transactionManager;

    private CvExtractionService service;

    @BeforeEach
    void setUp() {
        service = new CvExtractionService(
                cvRepository,
                cvStorageService,
                aiExtractionClient,
                skillCatalogRepository,
                hoSoUngVienRepository,
                kyNangUngVienRepository,
                kinhNghiemRepository,
                hocVanRepository,
                new TransactionTemplate(transactionManager));
    }

    @Test
    void extractStoresStructuredDataAndMarksDone() {
        HoSoUngVien hoSo = hoSo(2L, TrangThaiHoSo.NO_CV);
        Cv cv = cv(6L, hoSo, TrangThaiTrichXuat.PENDING);
        List<SkillCatalogEntry> catalog = List.of(
                new SkillCatalogEntry(10L, "Java", List.of("Java SE")),
                new SkillCatalogEntry(11L, "PostgreSQL", List.of("Postgres")));

        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog);
        when(aiExtractionClient.extract(eq("cv.pdf"), eq(MediaType.APPLICATION_PDF), any(byte[].class), eq(catalog)))
                .thenReturn(new AiExtractionResponse(
                        "Nguyen Van A - Backend Developer",
                        1,
                        "en",
                        "Backend Developer",
                        List.of(
                                new AiExtractionResponse.ExtractedSkill("Java SE", null),
                                new AiExtractionResponse.ExtractedSkill("Postgres", 11L),
                                new AiExtractionResponse.ExtractedSkill("Docker", null)),
                        List.of(new AiExtractionResponse.ExtractedExperience(
                                "Backend Dev", "ACME", LocalDate.of(2022, 1, 1), null, "Build APIs")),
                        List.of(new AiExtractionResponse.ExtractedEducation(
                                "HUST", "IT", "Engineer", LocalDate.of(2017, 1, 1), LocalDate.of(2021, 12, 1)))));
        when(cvRepository.updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), any(), any(OffsetDateTime.class))).thenReturn(1);
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo));
        KyNangUngVien manualDocker = new KyNangUngVien();
        manualDocker.setSkillName("Docker");
        manualDocker.setSource(NguonKyNang.MANUAL);
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L)).thenReturn(List.of(manualDocker));

        service.extract(6L);

        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), eq("Nguyen Van A - Backend Developer"),
                any(OffsetDateTime.class));
        verify(cvRepository).markProfilePendingConfirm(6L);
        verify(kyNangUngVienRepository).deleteByProfileAndSource(2L, NguonKyNang.EXTRACTED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<KyNangUngVien>> skillCaptor = ArgumentCaptor.forClass(List.class);
        verify(kyNangUngVienRepository).saveAll(skillCaptor.capture());
        assertThat(skillCaptor.getValue()).hasSize(2);
        assertThat(skillCaptor.getValue()).extracting(KyNangUngVien::getSkillName)
                .containsExactly("Java", "PostgreSQL");
        assertThat(skillCaptor.getValue()).extracting(KyNangUngVien::getCategoryId)
                .containsExactly(10L, 11L);
        assertThat(skillCaptor.getValue()).allMatch(s -> s.getSource() == NguonKyNang.EXTRACTED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<KinhNghiem>> expCaptor = ArgumentCaptor.forClass(List.class);
        verify(kinhNghiemRepository).saveAll(expCaptor.capture());
        assertThat(expCaptor.getValue()).hasSize(1);
        assertThat(expCaptor.getValue().get(0).getTitle()).isEqualTo("Backend Dev");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<HocVan>> eduCaptor = ArgumentCaptor.forClass(List.class);
        verify(hocVanRepository).saveAll(eduCaptor.capture());
        assertThat(eduCaptor.getValue()).hasSize(1);
        assertThat(eduCaptor.getValue().get(0).getSchool()).isEqualTo("HUST");

        assertThat(hoSo.getDesiredPosition()).isEqualTo("Backend Developer");
        verify(hoSoUngVienRepository).save(hoSo);
    }

    @Test
    void extractMarksFailedAndMovesProfileToPendingConfirmWhenUnsupportedLanguageOrScan() {
        HoSoUngVien hoSo = hoSo(2L, TrangThaiHoSo.NO_CV);
        Cv cv = cv(6L, hoSo, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(skillCatalogRepository.findActiveSkills()).thenReturn(List.of());
        when(aiExtractionClient.extract(anyString(), any(MediaType.class), any(byte[].class), anyList()))
                .thenThrow(new AiExtractionException(
                        "CV_UNSUPPORTED_LANGUAGE",
                        "CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất.",
                        null));
        when(cvRepository.updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq("__ERROR__:CV_UNSUPPORTED_LANGUAGE"), any(OffsetDateTime.class)))
                .thenReturn(1);

        service.extract(6L);

        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq("__ERROR__:CV_UNSUPPORTED_LANGUAGE"), any(OffsetDateTime.class));
        // Scan hoặc ngôn ngữ chưa hỗ trợ vẫn chuyển sang PENDING_CONFIRM để ứng viên nhập tay.
        verify(cvRepository).markProfilePendingConfirm(6L);
    }

    @Test
    void extractMarksFailedWhenFileCannotBeRead() {
        HoSoUngVien hoSo = hoSo(2L, TrangThaiHoSo.NO_CV);
        Cv cv = cv(6L, hoSo, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenThrow(new UncheckedIOException(
                new java.io.IOException("mat tep")));
        when(cvRepository.updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq("__ERROR__:CV_EXTRACT_FAILED"), any(OffsetDateTime.class)))
                .thenReturn(1);

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.FAILED), eq("__ERROR__:CV_EXTRACT_FAILED"), any(OffsetDateTime.class));
        verify(cvRepository).markProfilePendingConfirm(6L);
    }

    @Test
    void extractSkipsDeletedCv() {
        Cv cv = cv(6L, hoSo(2L, TrangThaiHoSo.NO_CV), TrangThaiTrichXuat.PENDING);
        cv.setDeletedAt(OffsetDateTime.now());
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository, never()).updateExtractionResult(
                any(Long.class), any(TrangThaiTrichXuat.class), any(), any(OffsetDateTime.class));
    }

    @Test
    void extractSkipsCvAlreadyDone() {
        Cv cv = cv(6L, hoSo(2L, TrangThaiHoSo.PENDING_CONFIRM), TrangThaiTrichXuat.DONE);
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verifyNoInteractions(cvStorageService);
    }

    @Test
    void extractSkipsMissingCv() {
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.empty());

        service.extract(6L);

        verifyNoInteractions(aiExtractionClient);
        verify(cvRepository, never()).updateExtractionResult(
                any(Long.class), any(TrangThaiTrichXuat.class), any(), any(OffsetDateTime.class));
    }

    @Test
    void extractTruncatesVeryLongText() {
        HoSoUngVien hoSo = hoSo(2L, TrangThaiHoSo.NO_CV);
        Cv cv = cv(6L, hoSo, TrangThaiTrichXuat.PENDING);
        when(cvRepository.findByIdWithProfile(6L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("3/a.pdf")).thenReturn(PDF_BYTES);
        when(skillCatalogRepository.findActiveSkills()).thenReturn(List.of());
        when(aiExtractionClient.extract(anyString(), any(MediaType.class), any(byte[].class), anyList()))
                .thenReturn(new AiExtractionResponse(
                        "x".repeat(CvExtractionService.MAX_TEXT_CHARS + 100),
                        1, "en", null, List.of(), List.of(), List.of()));
        when(cvRepository.updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), anyString(), any(OffsetDateTime.class)))
                .thenReturn(1);
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo));

        service.extract(6L);

        ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
        verify(cvRepository).updateExtractionResult(
                eq(6L), eq(TrangThaiTrichXuat.DONE), textCaptor.capture(), any(OffsetDateTime.class));
        assertThat(textCaptor.getValue()).hasSize(CvExtractionService.MAX_TEXT_CHARS);
    }

    private HoSoUngVien hoSo(Long profileId, TrangThaiHoSo status) {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(profileId);
        hoSo.setProfileStatus(status);
        return hoSo;
    }

    private Cv cv(Long cvId, HoSoUngVien hoSo, TrangThaiTrichXuat status) {
        Cv cv = new Cv();
        cv.setCvId(cvId);
        cv.setHoSo(hoSo);
        cv.setFileName("a.pdf");
        cv.setFilePath("3/a.pdf");
        cv.setFileType(LoaiTepCv.PDF);
        cv.setFileSizeKb(1);
        cv.setUploadedAt(OffsetDateTime.now());
        cv.setUpdatedAt(OffsetDateTime.now());
        cv.setIsPrimary(true);
        cv.setExtractionStatus(status);
        return cv;
    }
}
