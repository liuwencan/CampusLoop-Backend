package cn.lwccxy.campusloop.system.report.domain.entity;

import com.baomidou.mybatisplus.annotation.*;

import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user_report")
public class UserReport {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reporterId;
    private String targetType;
    private Long targetId;
    private String reason;
    private String status;
    private String handleReason;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Version private Integer version;
}
