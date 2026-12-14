package com.chungpr0.bookhub.modules.catalog.media.service.impl;

import com.chungpr0.bookhub.common.exception.AppException;
import com.chungpr0.bookhub.common.exception.ErrorCode;
import com.chungpr0.bookhub.common.util.SlugUtils;
import com.chungpr0.bookhub.modules.catalog.media.dto.MediaBatchItemResponse;
import com.chungpr0.bookhub.modules.catalog.media.dto.MediaBatchUploadResponse;
import com.chungpr0.bookhub.modules.catalog.media.dto.MediaUploadResponse;
import com.chungpr0.bookhub.modules.catalog.media.enums.MediaFolder;
import com.chungpr0.bookhub.modules.catalog.media.service.MediaService;
import com.chungpr0.bookhub.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaServiceImpl implements MediaService {

    private static final Set<String> PLACEHOLDER_CDN_URLS = Set.of(
            "https://cdn.bookhub.vn",
            "https://cdn.yourdomain.com"
    );

    private final com.chungpr0.bookhub.modules.catalog.media.config.MediaProperties mediaProperties;
    private final boolean persistToDisk;

    @Autowired
    public MediaServiceImpl(com.chungpr0.bookhub.modules.catalog.media.config.MediaProperties mediaProperties) {
        this.mediaProperties = mediaProperties;
        this.persistToDisk = mediaProperties.isLocalStorageEnabled();
    }

    public MediaServiceImpl() {
        this.mediaProperties = new com.chungpr0.bookhub.modules.catalog.media.config.MediaProperties();
        this.persistToDisk = false;
    }

    @Override
    public MediaUploadResponse uploadSingle(MultipartFile file, MediaFolder folder, UserPrincipal principal) {
        validateFolderAccess(folder, principal);
        byte[] bytes = validateAndReadFile(file);

        String generatedBase = generateWebpFileName(file.getOriginalFilename());
        OffsetDateTime now = OffsetDateTime.now();
        String path = String.format("%s/%d/%02d/%s", folder.name().toLowerCase(), now.getYear(), now.getMonthValue(), generatedBase);
        String thumbPath = path.replace(".webp", "-thumb.webp");

        saveBytesIfEnabled(path, thumbPath, bytes);

        String baseUrl = resolvePublicBaseUrl();
        String url = baseUrl + "/" + path;
        String thumbUrl = baseUrl + "/" + thumbPath;

        return MediaUploadResponse.builder()
                .url(url)
                .thumbnailUrl(thumbUrl)
                .fileName(generatedBase)
                .fileSizeBytes(file.getSize())
                .width(1200)
                .height(1800)
                .mimeType("image/webp")
                .build();
    }

    @Override
    public MediaBatchUploadResponse uploadBatch(List<MultipartFile> files, MediaFolder folder, UserPrincipal principal) {
        validateFolderAccess(folder, principal);

        if (files == null || files.isEmpty()) {
            throw new AppException(ErrorCode.FILE_REQUIRED, "Vui lòng chọn ít nhất một tệp tin hình ảnh");
        }

        if (files.size() > mediaProperties.getMaxBatchFiles()) {
            throw new AppException(
                    ErrorCode.TOO_MANY_FILES,
                    String.format("Số lượng ảnh tải lên cùng lúc vượt quá giới hạn tối đa %d ảnh", mediaProperties.getMaxBatchFiles())
            );
        }

        // Atomic validation: all files must pass validation first
        List<byte[]> fileBytesList = new ArrayList<>(files.size());
        for (MultipartFile file : files) {
            fileBytesList.add(validateAndReadFile(file));
        }

        OffsetDateTime now = OffsetDateTime.now();
        String baseUrl = resolvePublicBaseUrl();
        List<MediaBatchItemResponse> items = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);
            String generatedBase = generateWebpFileName(file.getOriginalFilename());
            String path = String.format("%s/%d/%02d/%s", folder.name().toLowerCase(), now.getYear(), now.getMonthValue(), generatedBase);
            String thumbPath = path.replace(".webp", "-thumb.webp");

            saveBytesIfEnabled(path, thumbPath, fileBytesList.get(i));

            String url = baseUrl + "/" + path;
            String thumbUrl = baseUrl + "/" + thumbPath;

            items.add(MediaBatchItemResponse.builder()
                    .sortOrder(i)
                    .url(url)
                    .thumbnailUrl(thumbUrl)
                    .fileName(generatedBase)
                    .fileSizeBytes(file.getSize())
                    .width(1000)
                    .height(1400)
                    .build());
        }

        return MediaBatchUploadResponse.builder()
                .totalUploaded(items.size())
                .items(items)
                .build();
    }

    private void saveBytesIfEnabled(String relativePath, String thumbRelativePath, byte[] bytes) {
        if (!persistToDisk || !StringUtils.hasText(mediaProperties.getUploadDir())) {
            return;
        }
        try {
            Path rootDir = Paths.get(mediaProperties.getUploadDir()).toAbsolutePath().normalize();
            Path targetFile = rootDir.resolve(relativePath).normalize();
            Path thumbFile = rootDir.resolve(thumbRelativePath).normalize();
            if (!targetFile.startsWith(rootDir) || !thumbFile.startsWith(rootDir)) {
                throw new AppException(ErrorCode.STORAGE_SERVICE_ERROR, "Đường dẫn lưu trữ không hợp lệ");
            }
            Files.createDirectories(targetFile.getParent());
            Files.write(targetFile, bytes);
            Files.write(thumbFile, bytes);
        } catch (IOException e) {
            throw new AppException(ErrorCode.STORAGE_SERVICE_ERROR, "Không thể lưu tệp tin hình ảnh");
        }
    }

    private String resolvePublicBaseUrl() {
        String configured = mediaProperties.getCdnBaseUrl() != null
                ? mediaProperties.getCdnBaseUrl().trim().replaceAll("/+$", "")
                : "";

        if (persistToDisk && (configured.isEmpty() || PLACEHOLDER_CDN_URLS.contains(configured))) {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes) {
                return ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/uploads")
                        .toUriString();
            }
        }
        return configured.isEmpty() ? "https://cdn.bookhub.vn" : configured;
    }

    private void validateFolderAccess(MediaFolder folder, UserPrincipal principal) {
        if (principal == null) {
            return;
        }
        boolean isCustomer = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_CUSTOMER"));

        if (isCustomer && folder != MediaFolder.AVATARS) {
            throw new AppException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền tải ảnh vào thư mục này");
        }
    }

    private byte[] validateAndReadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.FILE_REQUIRED, "Vui lòng chọn tệp tin hình ảnh cần tải lên");
        }

        long maxSizeBytes = mediaProperties.getMaxFileSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxSizeBytes) {
            throw new AppException(
                    ErrorCode.FILE_TOO_LARGE,
                    String.format("Dung lượng ảnh vượt quá giới hạn tối đa %dMB", mediaProperties.getMaxFileSizeMb())
            );
        }

        try {
            byte[] bytes = file.getBytes();
            if (!isValidImageMagicBytes(bytes)) {
                throw new AppException(ErrorCode.UNSUPPORTED_FILE_TYPE, "Hệ thống chỉ hỗ trợ định dạng JPG, PNG hoặc WEBP");
            }
            return bytes;
        } catch (IOException e) {
            throw new AppException(ErrorCode.STORAGE_SERVICE_ERROR, "Không thể đọc dữ liệu tệp tin hình ảnh");
        }
    }

    private boolean isValidImageMagicBytes(byte[] bytes) {
        if (bytes == null || bytes.length < 12) {
            return false;
        }

        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return true;
        }

        // PNG: 89 50 4E 47
        if ((bytes[0] & 0xFF) == 0x89 && (bytes[1] & 0xFF) == 0x50 && (bytes[2] & 0xFF) == 0x4E && (bytes[3] & 0xFF) == 0x47) {
            return true;
        }

        // WEBP: RIFF (bytes 0..3) and WEBP (bytes 8..11)
        return bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }

    private String generateWebpFileName(String originalFilename) {
        String shortId = UUID.randomUUID().toString().substring(0, 8);
        String baseName = "image-" + shortId;
        if (originalFilename != null && !originalFilename.isBlank()) {
            int dotIndex = originalFilename.lastIndexOf('.');
            String nameWithoutExt = dotIndex > 0 ? originalFilename.substring(0, dotIndex) : originalFilename;
            String slug = SlugUtils.toSlug(nameWithoutExt);
            if (!slug.isBlank()) {
                baseName = slug + "-" + shortId;
            }
        }
        return baseName + ".webp";
    }
}

