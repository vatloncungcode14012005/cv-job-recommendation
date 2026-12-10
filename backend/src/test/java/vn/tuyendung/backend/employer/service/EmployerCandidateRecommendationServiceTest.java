package vn.tuyendung.backend.employer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiJobRecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateDetailResponse;
import vn.tuyendung.backend.employer.dto.RecommendedCandidateResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileCandidate;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileData;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileExperience;
import vn.tuyendung.backend.recommendation.repository.CandidateRecommendationRepository.ProfileSkill;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.AiJobRecommendationClient;
import vn.tuyendung.backend.recommendation.service.AiRecommendationException;
import vn.tuyendung.backend.candidate.service.CvStorageService;

@ExtendWith(MockitoExtension.class)
class EmployerCandidateRecommendationServiceTest {

        @Mock
        private TaiKhoanRepository taiKhoanRepository;
        @Mock
        private CongTyRepository congTyRepository;
        @Mock
        private TinTuyenDungRepository tinTuyenDungRepository;
        @Mock
        private CandidateRecommendationRepository candidateRecommendationRepository;
        @Mock
        private RecommendationDataRepository recommendationDataRepository;
        @Mock
        private AiJobRecommendationClient aiJobRecommendationClient;
        @Mock
        private HoSoUngVienRepository hoSoUngVienRepository;
        @Mock
        private HoSoUngTuyenRepository hoSoUngTuyenRepository;
        @Mock
        private KyNangUngVienRepository kyNangUngVienRepository;
        @Mock
        private KinhNghiemRepository kinhNghiemRepository;
        @Mock
        private HocVanRepository hocVanRepository;
        @Mock
        private CvRepository cvRepository;
        @Mock
        private CvStorageService cvStorageService;
        @Mock
        private SkillCatalogRepository skillCatalogRepository;

        private EmployerCandidateRecommendationService service;

        private final BigDecimal alpha = new BigDecimal("0.40");
        private final BigDecimal beta = new BigDecimal("0.40");
        private final BigDecimal gamma = new BigDecimal("0.20");

        @BeforeEach
        void setUp() {
                service = new EmployerCandidateRecommendationService(
                                taiKhoanRepository, congTyRepository, tinTuyenDungRepository,
                                candidateRecommendationRepository, recommendationDataRepository,
                                aiJobRecommendationClient, hoSoUngVienRepository, hoSoUngTuyenRepository,
                                kyNangUngVienRepository, kinhNghiemRepository, hocVanRepository,
                                cvRepository, cvStorageService, skillCatalogRepository, alpha, beta, gamma);
        }

        @Test
        void returnsScoredCandidatesWithSkills() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(candidateRecommendationRepository.findJobVectorLiteral(5L)).thenReturn(Optional.of("[0.1,0.2]"));
                when(candidateRecommendationRepository.findTopProfiles("[0.1,0.2]", 30))
                                .thenReturn(List.of(new ProfileCandidate(10L, 0.9), new ProfileCandidate(11L, 0.6)));
                when(candidateRecommendationRepository.findProfiles(List.of(10L, 11L))).thenReturn(List.of(
                                new ProfileData(10L, "Nguyễn A", "Backend", "Hà Nội", 20_000_000L, "FULLTIME"),
                                new ProfileData(11L, "Trần B", "Frontend", "Đà Nẵng", null, "FULLTIME")));
                when(candidateRecommendationRepository.findSkills(List.of(10L, 11L))).thenReturn(List.of(
                                new ProfileSkill(10L, 1L, "Java"),
                                new ProfileSkill(11L, 2L, "React")));
                when(candidateRecommendationRepository.findExperiences(List.of(10L, 11L))).thenReturn(List.of(
                                new ProfileExperience(10L, LocalDate.of(2018, 1, 1), LocalDate.of(2023, 1, 1))));
                when(recommendationDataRepository.findJobs(List.of(5L))).thenReturn(List.of(
                                new JobData(5L, new BigDecimal("2.0"), "MID", "Hà Nội",
                                                new BigDecimal("30000000"), "FULLTIME")));
                when(recommendationDataRepository.findJobSkills(List.of(5L))).thenReturn(List.of(
                                new JobSkillData(5L, 1L, "Java", 3)));
                when(aiJobRecommendationClient.recommend(any())).thenReturn(new AiJobRecommendationResponse(
                                alpha, beta, gamma,
                                List.of(
                                                item(10L, "92.0", List.of("Java"), List.of("Docker")),
                                                item(11L, "40.0", List.of(), List.of("Java")))));

                RecommendedCandidateResponse response = service.list(1L, 5L, 10, true);

                assertThat(response.items()).hasSize(2);
                assertThat(response.items().get(0).profileId()).isEqualTo(10L);
                assertThat(response.items().get(0).fullName()).isEqualTo("Nguyễn A");
                assertThat(response.items().get(0).desiredPosition()).isEqualTo("Backend");
                assertThat(response.items().get(0).matchScore()).isEqualByComparingTo("92.0");
                assertThat(response.items().get(0).matchedSkills()).containsExactly("Java");
                assertThat(response.items().get(0).missingSkills()).containsExactly("Docker");
                assertThat(response.items().get(1).profileId()).isEqualTo(11L);

                ArgumentCaptor<AiJobRecommendationRequest> captor = ArgumentCaptor
                                .forClass(AiJobRecommendationRequest.class);
                verify(aiJobRecommendationClient).recommend(captor.capture());
                AiJobRecommendationRequest sent = captor.getValue();
                assertThat(sent.job().jobId()).isEqualTo(5L);
                assertThat(sent.job().workType()).isEqualTo("FULLTIME");
                assertThat(sent.profiles()).hasSize(2);
                assertThat(sent.profiles().get(0).simSemantic()).isEqualTo(0.9);
        }

        @Test
        void resolvesCandidateSkillCategoryIdFromCatalogWhenMissing() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(candidateRecommendationRepository.findJobVectorLiteral(5L)).thenReturn(Optional.of("[0.1,0.2]"));
                when(candidateRecommendationRepository.findTopProfiles("[0.1,0.2]", 30))
                                .thenReturn(List.of(new ProfileCandidate(10L, 0.9)));
                when(candidateRecommendationRepository.findProfiles(List.of(10L))).thenReturn(List.of(
                                new ProfileData(10L, "Nguyễn A", "Frontend", "Hà Nội", null, "FULLTIME")));
                when(candidateRecommendationRepository.findSkills(List.of(10L))).thenReturn(List.of(
                                new ProfileSkill(10L, null, "JS")));
                when(candidateRecommendationRepository.findExperiences(List.of(10L))).thenReturn(List.of());
                when(recommendationDataRepository.findJobs(List.of(5L))).thenReturn(List.of(
                                new JobData(5L, null, "MID", "Hà Nội", null, "FULLTIME")));
                when(recommendationDataRepository.findJobSkills(List.of(5L))).thenReturn(List.of(
                                new JobSkillData(5L, 12L, "JavaScript", 3)));
                when(skillCatalogRepository.findActiveSkills()).thenReturn(List.of(
                                new SkillCatalogEntry(12L, "JavaScript", List.of("JS", "ES6"))));
                when(aiJobRecommendationClient.recommend(any())).thenReturn(new AiJobRecommendationResponse(
                                alpha, beta, gamma,
                                List.of(item(10L, "85.0", List.of("JavaScript"), List.of()))));

                service.list(1L, 5L, 10, true);

                ArgumentCaptor<AiJobRecommendationRequest> captor = ArgumentCaptor
                                .forClass(AiJobRecommendationRequest.class);
                verify(aiJobRecommendationClient).recommend(captor.capture());
                List<AiRecommendationRequest.Skill> sentSkills = captor.getValue().profiles().get(0).skills();
                assertThat(sentSkills).containsExactly(new AiRecommendationRequest.Skill(12L, "JavaScript"));
        }

        @Test
        void hidesMissingSkillsWhenNotRequested() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(candidateRecommendationRepository.findJobVectorLiteral(5L)).thenReturn(Optional.of("[0.1,0.2]"));
                when(candidateRecommendationRepository.findTopProfiles("[0.1,0.2]", 30))
                                .thenReturn(List.of(new ProfileCandidate(10L, 0.9)));
                when(candidateRecommendationRepository.findProfiles(List.of(10L))).thenReturn(List.of(
                                new ProfileData(10L, "Nguyễn A", "Backend", "Hà Nội", null, "FULLTIME")));
                when(candidateRecommendationRepository.findSkills(List.of(10L))).thenReturn(List.of());
                when(candidateRecommendationRepository.findExperiences(List.of(10L))).thenReturn(List.of());
                when(recommendationDataRepository.findJobs(List.of(5L))).thenReturn(List.of(
                                new JobData(5L, null, "MID", "Hà Nội", null, "FULLTIME")));
                when(recommendationDataRepository.findJobSkills(List.of(5L))).thenReturn(List.of(
                                new JobSkillData(5L, 1L, "Java", 3)));
                when(aiJobRecommendationClient.recommend(any())).thenReturn(new AiJobRecommendationResponse(
                                alpha, beta, gamma,
                                List.of(item(10L, "60.0", List.of("Java"), List.of("Docker")))));

                RecommendedCandidateResponse response = service.list(1L, 5L, 10, false);

                assertThat(response.items()).hasSize(1);
                assertThat(response.items().get(0).matchedSkills()).containsExactly("Java");
                assertThat(response.items().get(0).missingSkills()).isEmpty();
        }

        @Test
        void returnsEmptyWhenJobHasNoVector() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(candidateRecommendationRepository.findJobVectorLiteral(5L)).thenReturn(Optional.empty());

                RecommendedCandidateResponse response = service.list(1L, 5L, 10, true);

                assertThat(response.items()).isEmpty();
                verifyNoInteractions(aiJobRecommendationClient);
        }

        @Test
        void returnsEmptyWhenAiFails() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(candidateRecommendationRepository.findJobVectorLiteral(5L)).thenReturn(Optional.of("[0.1,0.2]"));
                when(candidateRecommendationRepository.findTopProfiles("[0.1,0.2]", 30))
                                .thenReturn(List.of(new ProfileCandidate(10L, 0.9)));
                when(candidateRecommendationRepository.findProfiles(List.of(10L))).thenReturn(List.of(
                                new ProfileData(10L, "Nguyễn A", "Backend", "Hà Nội", null, "FULLTIME")));
                when(candidateRecommendationRepository.findSkills(List.of(10L))).thenReturn(List.of());
                when(candidateRecommendationRepository.findExperiences(List.of(10L))).thenReturn(List.of());
                when(recommendationDataRepository.findJobs(List.of(5L))).thenReturn(List.of(
                                new JobData(5L, null, "MID", "Hà Nội", null, "FULLTIME")));
                when(recommendationDataRepository.findJobSkills(List.of(5L))).thenReturn(List.of());
                when(aiJobRecommendationClient.recommend(any()))
                                .thenThrow(new AiRecommendationException("hỏng"));

                RecommendedCandidateResponse response = service.list(1L, 5L, 10, true);

                assertThat(response.items()).isEmpty();
        }

        @Test
        void rejectsJobThatIsNotApproved() {
                stubEmployerAndJob(TrangThaiTin.PENDING);

                assertThatThrownBy(() -> service.list(1L, 5L, 10, true))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("TIN_NOT_APPROVED");
                verifyNoInteractions(aiJobRecommendationClient);
        }

        @Test
        void rejectsJobOfAnotherCompany() {
                when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer()));
                CongTy company = new CongTy();
                company.setCompanyId(7L);
                when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company));
                when(tinTuyenDungRepository.findByJobIdAndCompanyId(5L, 7L)).thenReturn(Optional.empty());

                assertThatThrownBy(() -> service.list(1L, 5L, 10, true))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("TIN_NOT_FOUND");
        }

        @Test
        void rejectsInvalidLimitBeforeAnyLookup() {
                assertThatThrownBy(() -> service.list(1L, 5L, 0, true))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("AUTH_VALIDATION_ERROR");
                verifyNoInteractions(taiKhoanRepository, aiJobRecommendationClient);
        }

        @Test
        void detailReturnsVisibleProfileWithCvAndLists() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L))
                                .thenReturn(Optional.of(visibleProfile(true, TrangThaiHoSo.CONFIRMED)));
                when(cvRepository.findActiveByProfile(10L)).thenReturn(List.of(cv()));
                when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(10L))
                                .thenReturn(List.of(skill()));
                when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(10L))
                                .thenReturn(List.of(experience()));
                when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(10L))
                                .thenReturn(List.of(education()));

                RecommendedCandidateDetailResponse response = service.detail(1L, 5L, 10L);

                assertThat(response.jobId()).isEqualTo(5L);
                assertThat(response.profileId()).isEqualTo(10L);
                assertThat(response.fullName()).isEqualTo("Nguyễn A");
                assertThat(response.email()).isEqualTo("a@example.com");
                assertThat(response.desiredSalaryMin()).isEqualTo(20_000_000L);
                assertThat(response.cv().fileName()).isEqualTo("cv.pdf");
                assertThat(response.cv().extractionStatus()).isEqualTo("DONE");
                assertThat(response.cv().fileAvailable()).isTrue();
                assertThat(response.skills()).hasSize(1);
                assertThat(response.skills().get(0).name()).isEqualTo("Java");
                assertThat(response.skills().get(0).level()).isEqualTo(3);
                assertThat(response.experiences().get(0).title()).isEqualTo("Backend Dev");
                assertThat(response.educations().get(0).school()).isEqualTo("ĐHBK");
        }

        @Test
        void detailRejectsHiddenProfile() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L))
                                .thenReturn(Optional.of(visibleProfile(false, TrangThaiHoSo.CONFIRMED)));

                assertThatThrownBy(() -> service.detail(1L, 5L, 10L))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("UNG_VIEN_NOT_FOUND");
        }

        @Test
        void detailRejectsProfileNotConfirmed() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L))
                                .thenReturn(Optional.of(visibleProfile(true, TrangThaiHoSo.PENDING_CONFIRM)));

                assertThatThrownBy(() -> service.detail(1L, 5L, 10L))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("UNG_VIEN_NOT_FOUND");
        }

        @Test
        void detailRejectsMissingProfile() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L)).thenReturn(Optional.empty());

                assertThatThrownBy(() -> service.detail(1L, 5L, 10L))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("UNG_VIEN_NOT_FOUND");
        }

        @Test
        void cvFileReturnsStoredContent() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L))
                                .thenReturn(Optional.of(visibleProfile(true, TrangThaiHoSo.CONFIRMED)));
                when(cvRepository.findActiveByProfile(10L)).thenReturn(List.of(cv()));
                when(cvStorageService.doc("cv/10/a.pdf")).thenReturn(new byte[] { 1, 2 });

                EmployerCandidateRecommendationService.CvFile file = service.cvFile(1L, 5L, 10L);

                assertThat(file.data()).containsExactly(1, 2);
                assertThat(file.fileName()).isEqualTo("cv.pdf");
                assertThat(file.contentType()).isEqualTo("application/pdf");
        }

        @Test
        void cvFileRejectsCandidateWithoutCv() {
                stubEmployerAndJob(TrangThaiTin.APPROVED);
                when(hoSoUngVienRepository.findById(10L))
                                .thenReturn(Optional.of(visibleProfile(true, TrangThaiHoSo.CONFIRMED)));
                when(cvRepository.findActiveByProfile(10L)).thenReturn(List.of());

                assertThatThrownBy(() -> service.cvFile(1L, 5L, 10L))
                                .isInstanceOf(AuthException.class)
                                .extracting("code")
                                .isEqualTo("CV_NOT_FOUND");
        }

        private void stubEmployerAndJob(TrangThaiTin status) {
                when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(employer()));
                CongTy company = new CongTy();
                company.setCompanyId(7L);
                when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company));
                TinTuyenDung job = new TinTuyenDung();
                job.setJobId(5L);
                job.setCompanyId(7L);
                job.setStatus(status);
                when(tinTuyenDungRepository.findByJobIdAndCompanyId(5L, 7L)).thenReturn(Optional.of(job));
        }

        private static TaiKhoan employer() {
                TaiKhoan account = new TaiKhoan();
                account.setAccountId(1L);
                account.setRole(VaiTroTaiKhoan.EMPLOYER);
                return account;
        }

        private static HoSoUngVien visibleProfile(boolean visible, TrangThaiHoSo status) {
                TaiKhoan account = new TaiKhoan();
                account.setAccountId(20L);
                account.setEmail("a@example.com");
                HoSoUngVien profile = new HoSoUngVien();
                profile.setProfileId(10L);
                profile.setTaiKhoan(account);
                profile.setFullName("Nguyễn A");
                profile.setPhone("0909000000");
                profile.setLocation("Hà Nội");
                profile.setDesiredPosition("Backend");
                profile.setDesiredSalaryMin(20_000_000L);
                profile.setDesiredSalaryMax(30_000_000L);
                profile.setVisibilityFlag(visible);
                profile.setProfileStatus(status);
                return profile;
        }

        private static Cv cv() {
                Cv cv = new Cv();
                cv.setCvId(100L);
                cv.setFileName("cv.pdf");
                cv.setFilePath("cv/10/a.pdf");
                cv.setFileType(LoaiTepCv.PDF);
                cv.setFileSizeKb(120);
                cv.setUploadedAt(OffsetDateTime.parse("2026-12-01T09:00:00+07:00"));
                cv.setExtractionStatus(TrangThaiTrichXuat.DONE);
                return cv;
        }

        private static KyNangUngVien skill() {
                KyNangUngVien skill = new KyNangUngVien();
                skill.setSkillId(1L);
                skill.setSkillName("Java");
                skill.setLevel((short) 3);
                skill.setSource(NguonKyNang.MANUAL);
                return skill;
        }

        private static KinhNghiem experience() {
                KinhNghiem experience = new KinhNghiem();
                experience.setExpId(2L);
                experience.setTitle("Backend Dev");
                experience.setCompany("ACME");
                experience.setStartDate(LocalDate.of(2018, 1, 1));
                experience.setEndDate(LocalDate.of(2023, 1, 1));
                return experience;
        }

        private static HocVan education() {
                HocVan education = new HocVan();
                education.setEduId(3L);
                education.setSchool("ĐHBK");
                education.setMajor("CNTT");
                education.setDegree("Kỹ sư");
                education.setStartDate(LocalDate.of(2014, 9, 1));
                education.setEndDate(LocalDate.of(2018, 6, 1));
                return education;
        }

        private static AiJobRecommendationResponse.Item item(
                        Long profileId, String score, List<String> matched, List<String> missing) {
                return new AiJobRecommendationResponse.Item(
                                profileId,
                                new BigDecimal(score),
                                new BigDecimal("0.80"),
                                new BigDecimal("1.00"),
                                new BigDecimal("1.00"),
                                new BigDecimal("1.00"),
                                matched,
                                missing);
        }
}
