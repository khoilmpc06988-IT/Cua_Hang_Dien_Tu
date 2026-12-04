package vn.cuahangdientu.storeapi.user;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/nguoi-dung")
public class NguoiDungController {

    @GetMapping
    public Map<String, String> getStatus() {
        return Map.of("message", "API người dùng đang hoạt động");
    }
}
