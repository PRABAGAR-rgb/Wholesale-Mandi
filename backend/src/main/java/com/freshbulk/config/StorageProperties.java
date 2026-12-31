package com.freshbulk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /**
     * Local filesystem root directory outside compiled target/ directory.
     */
    private String localDir = "./uploads";

    private long maxFileSizeBytes = 5_242_880L;

    private int maxImageWidth = 4096;

    private int maxImageHeight = 4096;

    private String publicUrlPrefix = "/api/v1/uploads/products/";
}
