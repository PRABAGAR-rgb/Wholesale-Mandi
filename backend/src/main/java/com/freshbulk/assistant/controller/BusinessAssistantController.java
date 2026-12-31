package com.freshbulk.assistant.controller;

import com.freshbulk.assistant.dto.AssistantDtos;
import com.freshbulk.assistant.service.BusinessAssistantService;
import com.freshbulk.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/assistant")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
@RequiredArgsConstructor
public class BusinessAssistantController {

    private final BusinessAssistantService assistantService;

    @PostMapping("/query")
    @PreAuthorize("hasAuthority('PERM_USE_BUSINESS_ASSISTANT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<AssistantDtos.AssistantResponseDto>> query(
            @Valid @RequestBody AssistantDtos.AssistantQueryRequest req
    ) {
        return ResponseEntity.ok(ApiResponse.ok(assistantService.answerQuery(req)));
    }

    @GetMapping("/suggestions")
    @PreAuthorize("hasAuthority('PERM_USE_BUSINESS_ASSISTANT') or hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<String>>> suggestions() {
        return ResponseEntity.ok(ApiResponse.ok(assistantService.getSuggestedPrompts()));
    }
}
