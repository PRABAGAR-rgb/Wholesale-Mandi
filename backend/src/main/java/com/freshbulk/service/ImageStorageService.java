package com.freshbulk.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface ImageStorageService {

    StoredImage storeProductImage(MultipartFile file);

    Resource loadProductImage(String filename);

    void deleteProductImageByUrl(String imageUrl);

    record StoredImage(String publicUrl, String storedFilename, String contentType) {
    }
}
