package vn.tuyendung.backend.notification.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;

/**
 * Spy tùy chỉnh (không dùng Mockito) để verify event publish trong test không có
 * Spring context, khi muốn kiểm số event publish hoặc nội dung event mà không phụ thuộc
 * Mockito. Dùng thế khi cần test integration nhẹ hoặc kiểm nhiều event theo trình tự.
 */
public class ThongBaoEventPublisherSpy implements ApplicationEventPublisher {

    private final List<ThongBaoEmailEvent> events = new ArrayList<>();

    @Override
    public void publishEvent(Object event) {
        if (event instanceof ThongBaoEmailEvent typed) {
            events.add(typed);
        }
    }

    public List<ThongBaoEmailEvent> events() {
        return new ArrayList<>(events);
    }
}
