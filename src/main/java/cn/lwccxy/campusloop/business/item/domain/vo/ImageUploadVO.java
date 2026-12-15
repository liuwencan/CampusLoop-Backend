package cn.lwccxy.campusloop.business.item.domain.vo;

import lombok.Builder;
import lombok.Value;

import java.util.List;
/** ImageUploadVO：接口响应数据。 */
@Value
@Builder
public class ImageUploadVO {
    List<String> urls;
}
