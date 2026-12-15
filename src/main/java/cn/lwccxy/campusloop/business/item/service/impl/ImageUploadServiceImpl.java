package cn.lwccxy.campusloop.business.item.service.impl;

import cn.lwccxy.campusloop.business.item.service.ImageUploadService;
import cn.lwccxy.campusloop.business.item.service.ItemImageStorageService;
import cn.lwccxy.campusloop.business.item.mapper.ItemImageMapper;
import cn.lwccxy.campusloop.business.item.domain.entity.ItemImage;
import cn.lwccxy.campusloop.common.security.CurrentUserContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.lwccxy.campusloop.common.exception.BizException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
/** ImageUploadServiceImpl：业务服务实现。 */
@Service
public class ImageUploadServiceImpl implements ImageUploadService {
    private static final int MAX_FILES = 12;
    private final long maxFileSize;
    private final ItemImageStorageService storage;
    private final ItemImageMapper imageMapper;
    private final CurrentUserContext currentUser;

    public ImageUploadServiceImpl(
            @Value("${campusloop.image.max-file-size:10485760}") long maxFileSize,
            ItemImageStorageService storage, ItemImageMapper imageMapper, CurrentUserContext currentUser) {
        this.maxFileSize = maxFileSize;
        this.storage = storage;
        this.imageMapper = imageMapper;
        this.currentUser = currentUser;
    }
    /** 验证图片内容、格式和大小后保存到对象存储。 */

    @Override
    public List<String> upload(List<MultipartFile> files) {
        if (files == null || files.isEmpty() || files.size() > MAX_FILES) {
            throw new BizException("IMAGE_COUNT_INVALID", "图片数量必须在 1 到 12 张之间");
        }
        List<String> uploaded = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                validate(file);
                String url = storage.upload(file);
                ItemImage image = new ItemImage();
                image.setOwnerId(currentUser.requireUserId());
                image.setUrl(url);
                image.setMediaType(file.getContentType());
                image.setFileSize(file.getSize());
                image.setSortOrder(0);
                image.setUploadVerified(1);
                imageMapper.insert(image);
                uploaded.add(url);
            }
            return uploaded;
        } catch (RuntimeException ex) {
            uploaded.forEach(storage::delete);
            if (ex instanceof BizException) throw ex;
            throw new BizException("IMAGE_STORAGE_UNAVAILABLE", "图片存储暂不可用");
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > maxFileSize) {
            throw new BizException("IMAGE_SIZE_INVALID", "图片为空或超过大小限制");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        byte[] header;
        try {
            header = file.getInputStream().readNBytes(12);
        } catch (IOException ex) {
            throw new BizException("IMAGE_INVALID", "无法读取图片内容");
        }
        boolean png = name.endsWith(".png") && contentType.equals("image/png")
                && header.length >= 4 && header[0] == (byte) 0x89 && header[1] == 0x50
                && header[2] == 0x4e && header[3] == 0x47;
        boolean jpeg = (name.endsWith(".jpg") || name.endsWith(".jpeg"))
                && contentType.equals("image/jpeg") && header.length >= 3
                && header[0] == (byte) 0xff && header[1] == (byte) 0xd8 && header[2] == (byte) 0xff;
        boolean webp = name.endsWith(".webp") && contentType.equals("image/webp") && header.length >= 12
                && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P';
        if (!png && !jpeg && !webp) {
            throw new BizException("IMAGE_FORMAT_INVALID", "图片格式或内容不符合要求");
        }
    }
}
