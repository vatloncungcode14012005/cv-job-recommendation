package vn.tuyendung.backend.candidate.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Lưu tệp CV trong thư mục nội bộ (quyết định M8). Đường dẫn lưu trong DB là tương đối
 * so với gốc để đổi máy/thư mục không làm hỏng dữ liệu.
 */
@Service
public class CvStorageService {

    private final Path root;

    public CvStorageService(@Value("${app.storage.path:./storage/cv}") String rootPath) {
        this.root = Paths.get(rootPath).toAbsolutePath().normalize();
    }

    /**
     * Ghi tệp vào {@code {root}/{profileId}/{uuid}.{extension}} và trả về đường dẫn tương đối.
     * Tên gốc do người dùng đặt không bao giờ được dùng làm đường dẫn.
     */
    public String luu(Long profileId, byte[] data, String extension) {
        try {
            Path dir = root.resolve(String.valueOf(profileId)).normalize();
            if (!dir.startsWith(root)) {
                throw new IllegalStateException("Đường dẫn lưu tệp không hợp lệ.");
            }
            Files.createDirectories(dir);
            Path target = dir.resolve(UUID.randomUUID() + "." + extension);
            Files.write(target, data);
            return root.relativize(target).toString().replace('\\', '/');
        } catch (IOException exception) {
            throw new UncheckedIOException("Không ghi được tệp CV.", exception);
        }
    }

    /**
     * Đọc nội dung tệp theo đường dẫn tương đối (dùng cho trích xuất M10).
     */
    public byte[] doc(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("Đường dẫn tệp CV không hợp lệ.");
        }
        try {
            return Files.readAllBytes(resolve(relativePath));
        } catch (IOException exception) {
            throw new UncheckedIOException("Không đọc được tệp CV.", exception);
        }
    }

    /**
     * Xoá tệp theo đường dẫn tương đối; bỏ qua nếu tệp không còn.
     */
    public void xoa(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException exception) {
            throw new UncheckedIOException("Không xoá được tệp CV.", exception);
        }
    }

    /**
     * Đổi đường dẫn tương đối thành tuyệt đối, chặn thoát ra ngoài thư mục gốc.
     */
    public Path resolve(String relativePath) {
        Path path = root.resolve(relativePath).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalStateException("Đường dẫn tệp CV không hợp lệ.");
        }
        return path;
    }
}
