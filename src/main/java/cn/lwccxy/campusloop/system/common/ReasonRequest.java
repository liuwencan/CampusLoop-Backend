package cn.lwccxy.campusloop.system.common;

import jakarta.validation.constraints.*;

public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}
