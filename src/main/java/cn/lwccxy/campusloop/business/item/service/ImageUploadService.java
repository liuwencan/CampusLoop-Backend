package cn.lwccxy.campusloop.business.item.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
/** ImageUploadService：业务服务接口。 */
public interface ImageUploadService {
    List<String> upload(List<MultipartFile> files);
}
