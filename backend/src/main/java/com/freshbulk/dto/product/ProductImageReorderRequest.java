package com.freshbulk.dto.product;

import lombok.Data;

import java.util.List;

@Data
public class ProductImageReorderRequest {

    private List<Long> orderedImageIds;

    private Long primaryImageId;
}
