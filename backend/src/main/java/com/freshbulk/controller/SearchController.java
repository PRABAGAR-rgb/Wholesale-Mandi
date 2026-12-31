package com.freshbulk.controller;

import com.freshbulk.dto.ApiResponse;
import com.freshbulk.dto.search.SearchSuggestionsDto;
import com.freshbulk.service.SearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
@Tag(name = "Search", description = "Public wholesale vegetable autocomplete suggestions")
public class SearchController {

    private final SearchService searchService;

    @GetMapping("/suggestions")
    @Operation(summary = "Get autocomplete suggestions for vegetables and categories")
    public ResponseEntity<ApiResponse<SearchSuggestionsDto>> getSuggestions(
            @RequestParam(name = "q", defaultValue = "") String query,
            @RequestParam(defaultValue = "6") int limit
    ) {
        SearchSuggestionsDto suggestions = searchService.getSuggestions(query, limit);
        return ResponseEntity.ok(ApiResponse.ok("Search suggestions retrieved successfully", suggestions));
    }
}
