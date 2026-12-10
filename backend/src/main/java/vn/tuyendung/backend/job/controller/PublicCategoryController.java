package vn.tuyendung.backend.job.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import vn.tuyendung.backend.admin.dto.AdminDanhMucListItemResponse;
import vn.tuyendung.backend.common.entity.LoaiDanhMuc;
import vn.tuyendung.backend.admin.service.DanhMucService;

/**
 * Danh mục công khai (ngành nghề / kỹ năng đang hoạt động) cho bộ lọc tìm kiếm và đăng tin.
 */
@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class PublicCategoryController {

    private final DanhMucService danhMucService;

    @GetMapping
    public List<AdminDanhMucListItemResponse> listActive(
            @RequestParam(name = "type", required = false) LoaiDanhMuc type) {
        return danhMucService.danhSachCongKhai(type);
    }
}

