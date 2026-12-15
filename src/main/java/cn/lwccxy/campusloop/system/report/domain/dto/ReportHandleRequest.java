package cn.lwccxy.campusloop.system.report.domain.dto;

import jakarta.validation.constraints.*;

public record ReportHandleRequest(
        @NotNull @Pattern(regexp = "RESOLVED|REJECTED") String status,
        @NotBlank @Size(max = 500) String reason) {}
