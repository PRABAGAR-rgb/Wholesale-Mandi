package com.freshbulk.dto.wishlist;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddWishlistItemRequest {

    @NotNull(message = "Product ID is required")
    private Long productId;
}
