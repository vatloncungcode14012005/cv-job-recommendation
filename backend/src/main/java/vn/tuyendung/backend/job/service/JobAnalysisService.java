package vn.tuyendung.backend.job.service;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.job.dto.AiJobAnalysisRequest;
import vn.tuyendung.backend.job.dto.AiJobAnalysisResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.job.entity.CapBacTin;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.RecommendationCacheService;

/**
 * M27/FR-15 — sau khi tin được duyệt: trích yêu cầu kỹ năng/kinh nghiệm/cấp bậc và sinh
 * vector 384 chiều cho tin. {@code tin_ky_nang} là nguồn kỹ năng chuẩn duy nhất nên kỹ năng
 * trích được mà tin chưa có sẽ được bổ sung với weight 1. Lỗi AI không làm hỏng luồng duyệt.
 */
@Service
@RequiredArgsConstructor
public class JobAnalysisService {

    static final String DEFAULT_MODEL = "paraphrase-multilingual-MiniLM-L12-v2";
    private static final int WEIGHT_MAC_DINH = 1;
    private static final Logger log = LoggerFactory.getLogger(JobAnalysisService.class);

    private final TinTuyenDungRepository tinTuyenDungRepository;
    private final TinKyNangRepository tinKyNangRepository;
    private final SkillCatalogRepository skillCatalogRepository;
    private final EmbeddingRepository embeddingRepository;
    private final AiJobAnalysisClient aiJobAnalysisClient;
    private final RecommendationCacheService recommendationCacheService;

    public void analyze(Long jobId) {
        TinTuyenDung tin = tinTuyenDungRepository.findById(jobId).orElse(null);
        if (tin == null) {
            return;
        }
        if (tin.getStatus() != TrangThaiTin.APPROVED) {
            log.info("Bỏ qua phân tích tin {} vì không ở trạng thái APPROVED.", jobId);
            return;
        }
        if (rong(tin.getTitle()) && rong(tin.getDescription()) && rong(tin.getRequiredSkills())) {
            log.info("Bỏ qua phân tích tin {} vì nội dung trống.", jobId);
            return;
        }

        List<TinKyNang> lienKet = tinKyNangRepository.findByJobId(jobId);
        List<SkillCatalogEntry> danhMuc = skillCatalogRepository.findActiveSkills();

        try {
            AiJobAnalysisResponse response = aiJobAnalysisClient.analyze(
                    buildRequest(tin, lienKet, danhMuc));
            String model = response.model() == null || response.model().isBlank()
                    ? DEFAULT_MODEL
                    : response.model();
            embeddingRepository.upsertJobVector(jobId, model, response.vector());
            boSungKyNang(jobId, lienKet, response.skills(), danhMuc);
            capNhatThongTinConThieu(tin, response);
            log.info("Phân tích tin {} xong: {} kỹ năng trích được.", jobId,
                    response.skills() == null ? 0 : response.skills().size());
            // FR-24: tin vừa duyệt có vector nên phải xuất hiện ở lần gợi ý kế tiếp.
            recommendationCacheService.expireAll();
        } catch (Exception exception) {
            log.warn("Phân tích tin {} thất bại: {}", jobId, exception.getMessage());
        }
    }

    AiJobAnalysisRequest buildRequest(TinTuyenDung tin,
                                      List<TinKyNang> lienKet,
                                      List<SkillCatalogEntry> danhMuc) {
        Map<Long, String> tenTheoMa = new HashMap<>();
        List<AiJobAnalysisRequest.Skill> catalog = new ArrayList<>();
        for (SkillCatalogEntry entry : danhMuc) {
            tenTheoMa.put(entry.categoryId(), entry.name());
            catalog.add(new AiJobAnalysisRequest.Skill(entry.name(), entry.aliases()));
        }

        List<String> kyNangDaChon = lienKet.stream()
                .map(link -> tenTheoMa.get(link.getCategoryId()))
                .filter(name -> name != null && !name.isBlank())
                .distinct()
                .toList();

        return new AiJobAnalysisRequest(
                tin.getJobId(),
                tin.getTitle(),
                tin.getDescription(),
                tin.getRequiredSkills(),
                kyNangDaChon,
                tin.getMinExperience(),
                tin.getJobLevel() != null ? tin.getJobLevel().name() : null,
                tin.getLocation(),
                tin.getWorkType() != null ? tin.getWorkType().name() : null,
                skillCatalogRepository.findNameById(tin.getIndustryId()),
                catalog
        );
    }

    private void boSungKyNang(Long jobId,
                              List<TinKyNang> lienKet,
                              List<String> tenKyNang,
                              List<SkillCatalogEntry> danhMuc) {
        if (tenKyNang == null || tenKyNang.isEmpty()) {
            return;
        }
        Map<String, Long> maTheoTen = new HashMap<>();
        for (SkillCatalogEntry entry : danhMuc) {
            maTheoTen.putIfAbsent(chuanHoa(entry.name()), entry.categoryId());
            if (entry.aliases() != null) {
                for (String alias : entry.aliases()) {
                    maTheoTen.putIfAbsent(chuanHoa(alias), entry.categoryId());
                }
            }
        }

        Set<Long> daCo = new HashSet<>();
        lienKet.forEach(link -> daCo.add(link.getCategoryId()));

        OffsetDateTime now = OffsetDateTime.now();
        List<TinKyNang> boSung = new ArrayList<>();
        for (String ten : tenKyNang) {
            Long categoryId = maTheoTen.get(chuanHoa(ten));
            if (categoryId == null || daCo.contains(categoryId)) {
                continue;
            }
            TinKyNang link = new TinKyNang(jobId, categoryId, WEIGHT_MAC_DINH);
            link.setUpdatedAt(now);
            boSung.add(link);
            daCo.add(categoryId);
        }
        if (!boSung.isEmpty()) {
            tinKyNangRepository.saveAll(boSung);
        }
    }

    /** Bỏ dấu tiếng Việt, viết thường, gộp khoảng trắng để so tên kỹ năng với danh mục. */
    static String chuanHoa(String value) {
        if (value == null) {
            return "";
        }
        String khongDau = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return khongDau.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private void capNhatThongTinConThieu(TinTuyenDung tin, AiJobAnalysisResponse response) {
        boolean changed = false;
        if (tin.getMinExperience() == null && response.minExperience() != null) {
            tin.setMinExperience(response.minExperience());
            changed = true;
        }
        if (tin.getJobLevel() == null && response.jobLevel() != null && !response.jobLevel().isBlank()) {
            try {
                tin.setJobLevel(CapBacTin.valueOf(response.jobLevel().trim().toUpperCase(Locale.ROOT)));
                changed = true;
            } catch (IllegalArgumentException ignored) {
                // Bỏ qua nếu cấp bậc từ AI không nằm trong ENUM hợp lệ.
            }
        }
        if (changed) {
            tin.setUpdatedAt(OffsetDateTime.now());
            tinTuyenDungRepository.save(tin);
        }
    }

    private boolean rong(String value) {
        return value == null || value.isBlank();
    }
}
