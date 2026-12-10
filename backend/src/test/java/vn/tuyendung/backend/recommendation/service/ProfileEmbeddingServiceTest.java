package vn.tuyendung.backend.recommendation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.tuyendung.backend.recommendation.dto.AiEmbeddingResponse;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;

import java.time.LocalDate;
import java.util.Collections;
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
class ProfileEmbeddingServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;

    @Mock
    private KinhNghiemRepository kinhNghiemRepository;

    @Mock
    private HocVanRepository hocVanRepository;

    @Mock
    private EmbeddingRepository embeddingRepository;

    @Mock
    private AiEmbeddingClient aiEmbeddingClient;

    private ProfileEmbeddingService service;

    @BeforeEach
    void setUp() {
        service = new ProfileEmbeddingService(
                hoSoUngVienRepository, kyNangUngVienRepository, kinhNghiemRepository,
                hocVanRepository, embeddingRepository, aiEmbeddingClient);
    }

    @Test
    void generateUpsertsVector() {
        HoSoUngVien hoSo = hoSo();
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo));
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L))
                .thenReturn(List.of(skill("Java", 4)));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L))
                .thenReturn(List.of(experience()));
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L))
                .thenReturn(List.of(education()));
        List<Double> vector = Collections.nCopies(384, 0.1);
        when(aiEmbeddingClient.embed(anyString()))
                .thenReturn(new AiEmbeddingResponse(vector, "model-x", 384));

        service.generate(2L);

        verify(embeddingRepository).upsertProfileVector(2L, "model-x", vector);
    }

    @Test
    void generateUsesDefaultModelWhenAiOmitsIt() {
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo()));
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L))
                .thenReturn(List.of(skill("Java", 4)));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L))
                .thenReturn(List.of());
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L))
                .thenReturn(List.of());
        List<Double> vector = Collections.nCopies(384, 0.2);
        when(aiEmbeddingClient.embed(anyString()))
                .thenReturn(new AiEmbeddingResponse(vector, " ", 384));

        service.generate(2L);

        verify(embeddingRepository).upsertProfileVector(2L, ProfileEmbeddingService.DEFAULT_MODEL, vector);
    }

    @Test
    void generateKeepsProfileWhenAiFails() {
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo()));
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L))
                .thenReturn(List.of(skill("Java", 4)));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L))
                .thenReturn(List.of());
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L))
                .thenReturn(List.of());
        when(aiEmbeddingClient.embed(anyString()))
                .thenThrow(new AiEmbeddingException("AI dang tat"));

        service.generate(2L);

        verify(embeddingRepository, never()).upsertProfileVector(any(), anyString(), anyList());
    }

    @Test
    void generateSkipsMissingProfile() {
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.empty());

        service.generate(2L);

        verifyNoInteractions(aiEmbeddingClient);
        verifyNoInteractions(embeddingRepository);
    }

    @Test
    void generateSkipsWhenThereIsNothingToEmbed() {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(2L);
        when(hoSoUngVienRepository.findById(2L)).thenReturn(Optional.of(hoSo));
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(2L)).thenReturn(List.of());
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(2L)).thenReturn(List.of());
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(2L)).thenReturn(List.of());

        service.generate(2L);

        verifyNoInteractions(aiEmbeddingClient);
        verifyNoInteractions(embeddingRepository);
    }

    @Test
    void buildTextContainsAllSections() {
        String text = service.buildText(
                hoSo(),
                List.of(skill("Java", 4), skill("Spring Boot", null)),
                List.of(experience()),
                List.of(education()));

        assertThat(text)
                .contains("Vi tri mong muon: Backend Developer")
                .contains("Ky nang: Java (4/5), Spring Boot")
                .contains("Kinh nghiem: Backend Developer tai ABC")
                .contains("Hoc van: Dai hoc Bach khoa, nganh CNTT");
    }

    private HoSoUngVien hoSo() {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(2L);
        hoSo.setFullName("Nguyen Van A");
        hoSo.setDesiredPosition("Backend Developer");
        hoSo.setLocation("Ha Noi");
        hoSo.setWorkType(HinhThucLamViec.FULLTIME);
        return hoSo;
    }

    private KyNangUngVien skill(String name, Integer level) {
        KyNangUngVien skill = new KyNangUngVien();
        skill.setSkillName(name);
        skill.setLevel(level == null ? null : level.shortValue());
        return skill;
    }

    private KinhNghiem experience() {
        KinhNghiem experience = new KinhNghiem();
        experience.setTitle("Backend Developer");
        experience.setCompany("ABC");
        experience.setStartDate(LocalDate.of(2020, 1, 1));
        return experience;
    }

    private HocVan education() {
        HocVan education = new HocVan();
        education.setSchool("Dai hoc Bach khoa");
        education.setMajor("CNTT");
        return education;
    }
}
