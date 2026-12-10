package vn.tuyendung.backend.recommendation.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.tuyendung.backend.recommendation.dto.AiEmbeddingResponse;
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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Sinh vector hồ sơ sau khi xác nhận (M11). Endpoint embeddings thuộc M44; khi AI chưa có,
 * hồ sơ vẫn CONFIRMED, chỉ không có bản ghi {@code embedding} để M14–M17 tính lại sau.
 */
@Service
public class ProfileEmbeddingService {

    static final String DEFAULT_MODEL = "paraphrase-multilingual-MiniLM-L12-v2";
    private static final Logger log = LoggerFactory.getLogger(ProfileEmbeddingService.class);

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final KyNangUngVienRepository kyNangUngVienRepository;
    private final KinhNghiemRepository kinhNghiemRepository;
    private final HocVanRepository hocVanRepository;
    private final EmbeddingRepository embeddingRepository;
    private final AiEmbeddingClient aiEmbeddingClient;

    public ProfileEmbeddingService(HoSoUngVienRepository hoSoUngVienRepository,
                                   KyNangUngVienRepository kyNangUngVienRepository,
                                   KinhNghiemRepository kinhNghiemRepository,
                                   HocVanRepository hocVanRepository,
                                   EmbeddingRepository embeddingRepository,
                                   AiEmbeddingClient aiEmbeddingClient) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.kyNangUngVienRepository = kyNangUngVienRepository;
        this.kinhNghiemRepository = kinhNghiemRepository;
        this.hocVanRepository = hocVanRepository;
        this.embeddingRepository = embeddingRepository;
        this.aiEmbeddingClient = aiEmbeddingClient;
    }

    public void generate(Long profileId) {
        HoSoUngVien hoSo = hoSoUngVienRepository.findById(profileId).orElse(null);
        if (hoSo == null) {
            return;
        }

        String text = buildText(
                hoSo,
                kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(profileId),
                kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(profileId),
                hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(profileId));
        if (text.isBlank()) {
            return;
        }

        try {
            AiEmbeddingResponse response = aiEmbeddingClient.embed(text);
            String model = response.model() == null || response.model().isBlank()
                    ? DEFAULT_MODEL
                    : response.model();
            embeddingRepository.upsertProfileVector(profileId, model, response.vector());
        } catch (Exception exception) {
            log.warn("Sinh vector hồ sơ {} thất bại: {}", profileId, exception.getMessage());
        }
    }

    String buildText(HoSoUngVien hoSo,
                     List<KyNangUngVien> skills,
                     List<KinhNghiem> experiences,
                     List<HocVan> educations) {
        List<String> lines = new ArrayList<>();
        if (hoSo.getDesiredPosition() != null && !hoSo.getDesiredPosition().isBlank()) {
            lines.add("Vi tri mong muon: " + hoSo.getDesiredPosition());
        }
        if (hoSo.getLocation() != null && !hoSo.getLocation().isBlank()) {
            lines.add("Dia diem: " + hoSo.getLocation());
        }
        if (hoSo.getWorkType() != null) {
            lines.add("Hinh thuc lam viec: " + hoSo.getWorkType().name());
        }
        if (!skills.isEmpty()) {
            lines.add("Ky nang: " + skills.stream()
                    .map(skill -> skill.getLevel() == null
                            ? skill.getSkillName()
                            : skill.getSkillName() + " (" + skill.getLevel() + "/5)")
                    .collect(Collectors.joining(", ")));
        }
        if (!experiences.isEmpty()) {
            lines.add("Kinh nghiem: " + experiences.stream()
                    .map(this::moTaKinhNghiem)
                    .collect(Collectors.joining("; ")));
        }
        if (!educations.isEmpty()) {
            lines.add("Hoc van: " + educations.stream()
                    .map(this::moTaHocVan)
                    .collect(Collectors.joining("; ")));
        }
        return String.join("\n", lines).trim();
    }

    private String moTaKinhNghiem(KinhNghiem experience) {
        StringBuilder text = new StringBuilder()
                .append(experience.getTitle())
                .append(" tai ")
                .append(experience.getCompany())
                .append(" (")
                .append(thoiGian(experience.getStartDate(), experience.getEndDate()))
                .append(")");
        if (experience.getDescription() != null && !experience.getDescription().isBlank()) {
            text.append(": ").append(experience.getDescription());
        }
        return text.toString();
    }

    private String moTaHocVan(HocVan education) {
        StringBuilder text = new StringBuilder(education.getSchool());
        if (education.getMajor() != null && !education.getMajor().isBlank()) {
            text.append(", nganh ").append(education.getMajor());
        }
        if (education.getDegree() != null && !education.getDegree().isBlank()) {
            text.append(", ").append(education.getDegree());
        }
        if (education.getStartDate() != null || education.getEndDate() != null) {
            text.append(" (").append(thoiGian(education.getStartDate(), education.getEndDate())).append(")");
        }
        return text.toString();
    }

    private String thoiGian(LocalDate startDate, LocalDate endDate) {
        String start = startDate == null ? "?" : startDate.toString();
        String end = endDate == null ? "hien tai" : endDate.toString();
        return start + " - " + end;
    }
}
