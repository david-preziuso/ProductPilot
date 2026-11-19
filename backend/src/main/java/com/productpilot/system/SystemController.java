package com.productpilot.system;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SystemController {
    private final SystemStatusService status;

    public SystemController(SystemStatusService status) {
        this.status = status;
    }

    @GetMapping("/api/system/status")
    public SystemStatusService.View status() {
        return status.status();
    }
}
