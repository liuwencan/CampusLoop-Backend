package cn.lwccxy.campusloop.business.chat.domain.vo;

import java.math.BigDecimal;

/** 实时商品信息；不可公开的商品只返回ID和不可用状态。 */
public record ChatItemVO(Long id, String title, String coverUrl, BigDecimal price,
                         String status, boolean available) {}
