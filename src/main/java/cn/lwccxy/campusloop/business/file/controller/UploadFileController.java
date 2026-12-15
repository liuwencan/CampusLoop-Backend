package cn.lwccxy.campusloop.business.file.controller;

import cn.lwccxy.campusloop.business.file.service.MinioService;
import cn.lwccxy.campusloop.common.response.Response;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@RestController
@RequestMapping("/api/upload")
public class UploadFileController {

    @Autowired
    private MinioService minioService;

    @PostMapping("/file")
    public Response<String> uploadFile(@RequestParam("file") MultipartFile file,
                                       @RequestParam(value = "bizType", defaultValue = "common") String bizType) {
        log.info("receive upload request: bizType={}, fileName={}, size={}",
                bizType, file.getOriginalFilename(), file.getSize());

        try {
            if (file.isEmpty()) {
                return Response.fail("文件不能为空");
            }

            String fileUrl = minioService.uploadFile(file, bizType);
            log.info("upload file success: fileUrl={}", fileUrl);
            return Response.success(fileUrl);
        } catch (Exception e) {
            log.error("upload file failed", e);
            return Response.fail("文件上传失败: " + e.getMessage());
        }
    }
}
