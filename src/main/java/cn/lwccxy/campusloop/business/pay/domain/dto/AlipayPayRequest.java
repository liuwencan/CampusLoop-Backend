package cn.lwccxy.campusloop.business.pay.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class AlipayPayRequest {
    @NotNull @Positive
    private Long orderId;
}
