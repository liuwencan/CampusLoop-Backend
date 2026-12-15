package cn.lwccxy.campusloop.business.trade.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RefundCreateRequest {
    @NotBlank
    @Size(max = 256)
    private String reason;
}
