package cn.lwccxy.campusloop.business.item.service;

import org.springframework.web.multipart.MultipartFile;
/** ItemImageStorageService：业务服务接口。 */
public interface ItemImageStorageService {
    String upload(MultipartFile file);

    boolean exists(String url);

    void delete(String url);
}
