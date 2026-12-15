package cn.lwccxy.campusloop.system.report.domain.dto;

import jakarta.validation.constraints.*;

public record ReportCreateRequest(
        @NotNull @Pattern(regexp = "ITEM|USER|ORDER") String targetType,
        @NotNull @Positive Long targetId,
        @NotBlank @Size(max = 500) String reason) {}
