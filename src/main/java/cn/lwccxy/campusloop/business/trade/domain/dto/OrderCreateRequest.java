package cn.lwccxy.campusloop.business.trade.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OrderCreateRequest {
    @NotBlank
    @Size(max = 255)
    private String meetupLocation;
}
