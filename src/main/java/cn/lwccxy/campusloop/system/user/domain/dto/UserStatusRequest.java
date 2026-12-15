package cn.lwccxy.campusloop.system.user.domain.dto;

import jakarta.validation.constraints.*;

public record UserStatusRequest(
        @NotNull @Pattern(regexp = "ACTIVE|DISABLED") String accountStatus,
        @NotBlank @Size(max = 500) String reason) {}
