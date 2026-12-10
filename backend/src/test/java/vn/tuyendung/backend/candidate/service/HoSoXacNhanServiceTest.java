package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import vn.tuyendung.backend.candidate.dto.EducationItemRequest;
import vn.tuyendung.backend.candidate.dto.EducationListRequest;
import vn.tuyendung.backend.candidate.dto.ExperienceItemRequest;
import vn.tuyendung.backend.candidate.dto.ExperienceListRequest;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmResponse;
import vn.tuyendung.backend.candidate.dto.ProfileConfirmScreenResponse;
import vn.tuyendung.backend.candidate.dto.SkillItemRequest;
import vn.tuyendung.backend.candidate.dto.SkillListRequest;
import vn.tuyendung.backend.candidate.dto.SkillResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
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
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import vn.tuyendung.backend.recommendation.service.ProfileVectorRequestedEvent;

@ExtendWith(MockitoExtension.class)
class HoSoXacNhanServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;

    @Mock
    private KinhNghiemRepository kinhNghiemRepository;

    @Mock
    private HocVanRepository hocVanRepository;

    @Mock
    private CvRepository cvRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    @Mock
    private EmbeddingRepository embeddingRepository;

    @Mock
    private SkillCatalogRepository skillCatalogRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private HoSoXacNhanService service;
    private HoSoUngVien hoSo;

    @BeforeEach
    void setUp() {
        service = new HoSoXacNhanService(
                hoSoUngVienRepository, kyNangUngVienRepository, kinhNghiemRepository, hocVanRepository,
                cvRepository, ketQuaGoiYRepository, embeddingRepository, skillCatalogRepository, eventPublisher);
        hoSo = hoSo(2L, TrangThaiHoSo.PENDING_CONFIRM);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.of(hoSo));
    }

    @Test
    void getScreenReturnsPrimaryCvAndLists() {
        when(cvRepository.findPrimary(2L)).thenReturn(Optional.of(cv(6L, TrangThaiTrichXuat.DONE)));
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L))
                .thenReturn(List.of(skill(1L, "Java", 4)));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L))
                .thenReturn(List.of(experience(2L, "Backend Developer", "ABC")));
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L))
                .thenReturn(List.of(education(3L, "Dai hoc Bach khoa")));
        when(embeddingRepository.existsByProfileId(2L)).thenReturn(true);

        ProfileConfirmScreenResponse response = service.getScreen(account());

        assertThat(response.profileId()).isEqualTo(2L);
        assertThat(response.profileStatus()).isEqualTo(TrangThaiHoSo.PENDING_CONFIRM);
        assertThat(response.primaryCvId()).isEqualTo(6L);
        assertThat(response.primaryCvExtractionStatus()).isEqualTo(TrangThaiTrichXuat.DONE);
        assertThat(response.skills()).extracting(SkillResponse::name).containsExactly("Java");
        assertThat(response.experiences()).hasSize(1);
        assertThat(response.educations()).hasSize(1);
        assertThat(response.hasVector()).isTrue();
    }

    @Test
    void listSkillsReturnsMappedSkills() {
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L))
                .thenReturn(List.of(skill(1L, "Java", 4)));

        List<SkillResponse> responses = service.listSkills(account());

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).name()).isEqualTo("Java");
        assertThat(responses.get(0).level()).isEqualTo(4);
    }

    @Test
    void getScreenThrowsWhenProfileMissing() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getScreen(account()))
                .isInstanceOf(HoSoNotFoundException.class);
    }

    @Test
    void replaceSkillsTrimsAndDedupesCaseInsensitively() {
        when(hoSoUngVienRepository.getReferenceById(2L)).thenReturn(hoSo);
        when(kyNangUngVienRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<SkillResponse> responses = service.replaceSkills(account(), new SkillListRequest(List.of(
                new SkillItemRequest("  Java  ", 4),
                new SkillItemRequest("java", 3),
                new SkillItemRequest("Spring   Boot", 2))));

        ArgumentCaptor<List<KyNangUngVien>> captor = ArgumentCaptor.forClass(List.class);
        verify(kyNangUngVienRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue()).extracting(KyNangUngVien::getSkillName)
                .containsExactly("Java", "Spring Boot");
        assertThat(captor.getValue().get(0).getSource()).isEqualTo(NguonKyNang.MANUAL);
        assertThat(captor.getValue().get(0).getLevel()).isEqualTo((short) 4);
        assertThat(responses).hasSize(2);
        verify(kyNangUngVienRepository).deleteByProfile(2L);
    }

    @Test
    void replaceSkillsInvalidatesRecommendationsWhenAlreadyConfirmed() {
        hoSo.setProfileStatus(TrangThaiHoSo.CONFIRMED);
        when(hoSoUngVienRepository.getReferenceById(2L)).thenReturn(hoSo);
        when(kyNangUngVienRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceSkills(account(), new SkillListRequest(List.of(new SkillItemRequest("Java", null))));

        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
        verify(eventPublisher).publishEvent(new ProfileVectorRequestedEvent(2L));
    }

    @Test
    void replaceSkillsDoesNotInvalidateBeforeConfirmation() {
        when(hoSoUngVienRepository.getReferenceById(2L)).thenReturn(hoSo);
        when(kyNangUngVienRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceSkills(account(), new SkillListRequest(List.of(new SkillItemRequest("Java", 1))));

        verify(ketQuaGoiYRepository, never()).danhDauCanTinhLai(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void replaceSkillsPopulatesCategoryIdFromCatalogAndAliases() {
        when(hoSoUngVienRepository.getReferenceById(2L)).thenReturn(hoSo);
        when(skillCatalogRepository.findActiveSkills()).thenReturn(List.of(
                new SkillCatalogEntry(12L, "JavaScript", List.of("JS", "ECMAScript")),
                new SkillCatalogEntry(15L, "PostgreSQL", List.of("Postgres"))));
        when(kyNangUngVienRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        service.replaceSkills(account(), new SkillListRequest(List.of(
                new SkillItemRequest("JS", 4),
                new SkillItemRequest("PostgreSQL", 3),
                new SkillItemRequest("Custom Skill", 2))));

        ArgumentCaptor<List<KyNangUngVien>> captor = ArgumentCaptor.forClass(List.class);
        verify(kyNangUngVienRepository).saveAll(captor.capture());
        assertThat(captor.getValue())
                .extracting(KyNangUngVien::getSkillName, KyNangUngVien::getCategoryId)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("JS", 12L),
                        org.assertj.core.groups.Tuple.tuple("PostgreSQL", 15L),
                        org.assertj.core.groups.Tuple.tuple("Custom Skill", null));
    }

    @Test
    void replaceExperiencesRejectsEndDateBeforeStartDate() {
        ExperienceListRequest request = new ExperienceListRequest(List.of(new ExperienceItemRequest(
                "Backend Developer", "ABC",
                LocalDate.of(2023, 1, 1), LocalDate.of(2022, 1, 1), null)));

        assertThatThrownBy(() -> service.replaceExperiences(account(), request))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("HOSO_INVALID_EXPERIENCE");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                });
        verify(kinhNghiemRepository, never()).deleteByProfile(any());
        verify(kinhNghiemRepository, never()).saveAll(anyList());
    }

    @Test
    void replaceExperiencesSavesItems() {
        when(hoSoUngVienRepository.getReferenceById(2L)).thenReturn(hoSo);
        when(kinhNghiemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        var responses = service.replaceExperiences(account(), new ExperienceListRequest(List.of(
                new ExperienceItemRequest("Backend Developer", "  ABC  ",
                        LocalDate.of(2020, 1, 1), null, "  Xay dung API  "))));

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).company()).isEqualTo("ABC");
        assertThat(responses.get(0).description()).isEqualTo("Xay dung API");
        verify(kinhNghiemRepository).deleteByProfile(2L);
    }

    @Test
    void replaceEducationsRejectsEndDateBeforeStartDate() {
        EducationListRequest request = new EducationListRequest(List.of(new EducationItemRequest(
                "Dai hoc X", null, null, LocalDate.of(2023, 1, 1), LocalDate.of(2021, 1, 1))));

        assertThatThrownBy(() -> service.replaceEducations(account(), request))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("HOSO_INVALID_EDUCATION"));
        verify(hocVanRepository, never()).deleteByProfile(any());
    }

    @Test
    void confirmRejectsWhenNoCv() {
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(0L);

        assertThatThrownBy(() -> service.confirm(account()))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("CV_REQUIRED");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                });
        verify(hoSoUngVienRepository, never()).save(any());
    }

    @Test
    void confirmRejectsWhenNoSkill() {
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);
        when(kyNangUngVienRepository.countByHoSoProfileId(2L)).thenReturn(0L);

        assertThatThrownBy(() -> service.confirm(account()))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("HOSO_EMPTY_SKILLS");
                    assertThat(authException.getMessage()).contains("ít nhất một kỹ năng");
                });
        verify(hoSoUngVienRepository, never()).save(any());
    }

    @Test
    void confirmSetsConfirmedInvalidatesAndRequestsVector() {
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);
        when(kyNangUngVienRepository.countByHoSoProfileId(2L)).thenReturn(2L);

        ProfileConfirmResponse response = service.confirm(account());

        assertThat(hoSo.getProfileStatus()).isEqualTo(TrangThaiHoSo.CONFIRMED);
        assertThat(response.profileStatus()).isEqualTo(TrangThaiHoSo.CONFIRMED);
        assertThat(response.hasVector()).isFalse();
        verify(hoSoUngVienRepository).save(hoSo);
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
        verify(eventPublisher).publishEvent(new ProfileVectorRequestedEvent(2L));
    }

    @Test
    void confirmIsIdempotentWhenAlreadyConfirmed() {
        hoSo.setProfileStatus(TrangThaiHoSo.CONFIRMED);
        when(cvRepository.countByHoSoProfileIdAndDeletedAtIsNull(2L)).thenReturn(1L);
        when(kyNangUngVienRepository.countByHoSoProfileId(2L)).thenReturn(1L);

        ProfileConfirmResponse response = service.confirm(account());

        assertThat(response.profileStatus()).isEqualTo(TrangThaiHoSo.CONFIRMED);
        verify(hoSoUngVienRepository).save(hoSo);
    }

    private TaiKhoan account() {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(12L);
        account.setEmail("c@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private HoSoUngVien hoSo(Long profileId, TrangThaiHoSo status) {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(profileId);
        hoSo.setFullName("Nguyen Van A");
        hoSo.setDesiredPosition("Backend Developer");
        hoSo.setLocation("Ha Noi");
        hoSo.setProfileStatus(status);
        hoSo.setUpdatedAt(OffsetDateTime.now());
        return hoSo;
    }

    private Cv cv(Long cvId, TrangThaiTrichXuat status) {
        Cv cv = new Cv();
        cv.setCvId(cvId);
        cv.setFileName("cv.pdf");
        cv.setFilePath("2/cv.pdf");
        cv.setFileType(LoaiTepCv.PDF);
        cv.setFileSizeKb(1);
        cv.setExtractionStatus(status);
        cv.setUploadedAt(OffsetDateTime.now());
        cv.setUpdatedAt(OffsetDateTime.now());
        return cv;
    }

    private KyNangUngVien skill(Long id, String name, Integer level) {
        KyNangUngVien skill = new KyNangUngVien();
        skill.setSkillId(id);
        skill.setSkillName(name);
        skill.setLevel(level == null ? null : level.shortValue());
        skill.setSource(NguonKyNang.MANUAL);
        return skill;
    }

    private KinhNghiem experience(Long id, String title, String company) {
        KinhNghiem experience = new KinhNghiem();
        experience.setExpId(id);
        experience.setTitle(title);
        experience.setCompany(company);
        experience.setStartDate(LocalDate.of(2020, 1, 1));
        return experience;
    }

    private HocVan education(Long id, String school) {
        HocVan education = new HocVan();
        education.setEduId(id);
        education.setSchool(school);
        return education;
    }
}
