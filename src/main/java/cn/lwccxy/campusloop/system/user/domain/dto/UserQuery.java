package cn.lwccxy.campusloop.system.user.domain.dto;

import cn.lwccxy.campusloop.system.common.AdminQuery;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class UserQuery extends AdminQuery {
    private String role;
    private String accountStatus;
}
