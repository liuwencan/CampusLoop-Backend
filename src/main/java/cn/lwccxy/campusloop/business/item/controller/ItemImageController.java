package cn.lwccxy.campusloop.business.item.controller;

import cn.lwccxy.campusloop.business.item.domain.vo.ImageUploadVO;
import cn.lwccxy.campusloop.business.item.service.ImageUploadService;
import cn.lwccxy.campusloop.common.response.Response;
import cn.lwccxy.campusloop.common.security.TradeEligibilityService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
/** ItemImageController：HTTP 接口控制器。 */
@RequestMapping("/api/business/items")
@RestController
public class ItemImageController {
    private final ImageUploadService imageUploadService;
    private final TradeEligibilityService tradeEligibility;
    private final cn.lwccxy.campusloop.common.security.CurrentUserContext currentUser;

    public ItemImageController(ImageUploadService imageUploadService, TradeEligibilityService tradeEligibility,
                               cn.lwccxy.campusloop.common.security.CurrentUserContext currentUser) {
        this.imageUploadService = imageUploadService;
        this.tradeEligibility = tradeEligibility;
        this.currentUser = currentUser;
    }
    /** 验证图片内容、格式和大小后保存到对象存储。 */

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Response<ImageUploadVO> upload(@RequestPart("files") MultipartFile[] files) {
        tradeEligibility.assertEligible(currentUser.requireUserId());
        return Response.success(ImageUploadVO.builder()
                .urls(imageUploadService.upload(Arrays.asList(files))).build());
    }
}
