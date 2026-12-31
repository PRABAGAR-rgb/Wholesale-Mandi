package com.freshbulk.dto.search;

import com.freshbulk.dto.category.CategoryDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSuggestionsDto {

    private String query;
    private List<ProductSuggestionDto> products;
    private List<CategoryDto> categories;
}
