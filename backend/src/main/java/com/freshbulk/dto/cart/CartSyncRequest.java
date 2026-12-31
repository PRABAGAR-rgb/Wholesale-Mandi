package com.freshbulk.dto.cart;

import jakarta.validation.Valid;
import lombok.Data;

import java.util.List;

@Data
public class CartSyncRequest {

    @Valid
    private List<CartItemRequest> items;
}
