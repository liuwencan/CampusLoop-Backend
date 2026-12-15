package cn.lwccxy.campusloop.system.item.domain.dto;

import cn.lwccxy.campusloop.system.common.AdminQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AdminItemQuery extends AdminQuery {
    private String status;
    private Long sellerId;
    private Long categoryId;
}
