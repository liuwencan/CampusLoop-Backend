package cn.lwccxy.campusloop.system.item.domain.vo;

import cn.lwccxy.campusloop.business.item.domain.entity.TradeItem;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminItemVO(
        Long id,
        Long sellerId,
        Long categoryId,
        String categoryName,
        String title,
        String description,
        BigDecimal price,
        String conditionLevel,
        String tradeMethod,
        String meetupLocation,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<String> imageUrls) {
    public static AdminItemVO from(TradeItem i, String categoryName, List<String> images) {
        return new AdminItemVO(
                i.getId(),
                i.getSellerId(),
                i.getCategoryId(),
                categoryName,
                i.getTitle(),
                i.getDescription(),
                i.getPrice(),
                i.getConditionLevel(),
                i.getTradeMethod(),
                i.getMeetupLocation(),
                i.getStatus(),
                i.getCreatedAt(),
                i.getUpdatedAt(),
                images);
    }
}
