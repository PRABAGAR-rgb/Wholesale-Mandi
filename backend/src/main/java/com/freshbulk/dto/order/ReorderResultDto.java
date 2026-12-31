package com.freshbulk.dto.order;

import com.freshbulk.dto.cart.CartDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReorderResultDto {
    private String sourceOrderNumber;
    private int addedCount;
    private int adjustedCount;
    private int skippedCount;
    private List<String> messages;
    private CartDto cart;
}
