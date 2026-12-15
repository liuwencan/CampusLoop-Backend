package cn.lwccxy.campusloop.business.item.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
/** ItemImage：业务数据实体。 */
@Data
@TableName("item_image")
public class ItemImage {
    /** 数据库记录的唯一主键编号。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 关联商品编号。 */
    private Long itemId;
    /** 上传该图片的用户编号。 */
    private Long ownerId;
    /** 图片的完整 URL，保持唯一。 */
    @TableField("url")
    private String url;
    /** 上传文件的媒体类型。 */
    private String mediaType;
    /** 上传文件的字节数。 */
    private Long fileSize;
    /** 记录在列表或图片中的展示顺序。 */
    private Integer sortOrder;
    /** 上传文件内容校验通过标记。 */
    private Integer uploadVerified;
    /** 记录创建时间。 */
    private LocalDateTime createdAt;
}
