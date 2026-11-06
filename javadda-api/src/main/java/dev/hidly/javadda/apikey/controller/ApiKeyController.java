package dev.hidly.javadda.apikey.controller;

import dev.hidly.javadda.apikey.data.dto.ApiKeyDtos.*;
import dev.hidly.javadda.apikey.service.ApiKeyService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.common.security.SecurityUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 내 API 키(요청, 목록, 해지, 사용량)와 관리자의 API 키 심사예요. */
@RestController
@RequiredArgsConstructor
public class ApiKeyController {
    private final ApiKeyService service;

    @GetMapping("/api/v1/api-keys/scopes")
    @Operation(summary = "API 키로 고를 수 있는 권한")
    public GlobalResponse<List<ScopeInfo>> scopes() { return service.scopes(); }

    @GetMapping("/api/v1/api-keys")
    @Operation(summary = "내 API 키 목록")
    public GlobalResponse<List<KeyView>> mine() { return service.mine(SecurityUtil.getUsername()); }

    @PostMapping("/api/v1/api-keys")
    @Operation(summary = "API 키 요청. 키는 승인된 뒤 발급해요")
    public GlobalResponse<KeyView> request(@Valid @RequestBody KeyRequest body) { return service.request(SecurityUtil.getUsername(), body); }

    @PostMapping("/api/v1/api-keys/{id}/issue")
    @Operation(summary = "승인된 API 키 발급(재발급). 응답의 key는 이때 한 번만 보여주고, 예전 키는 바로 막혀요")
    public GlobalResponse<Created> issue(@PathVariable Long id) { return service.issue(SecurityUtil.getUsername(), id); }

    @DeleteMapping("/api/v1/api-keys/{id}")
    @Operation(summary = "내 API 키 해지(심사 중이면 요청 거두기)")
    public GlobalResponse<Void> revoke(@PathVariable Long id) { return service.revoke(SecurityUtil.getUsername(), id); }

    @GetMapping("/api/v1/api-keys/{id}/usage")
    @Operation(summary = "내 API 키의 호출량")
    public GlobalResponse<Usage> usage(@PathVariable Long id, @RequestParam(defaultValue = "30") int days) {
        return service.myUsage(SecurityUtil.getUsername(), id, days);
    }

    @GetMapping("/api/v1/admin/manage/api-keys")
    public GlobalResponse<SliceResponseDto<KeyView>> list(@RequestParam(defaultValue = "") String query, @RequestParam(defaultValue = "all") String status,
                                                          @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.list(query, status, page, size);
    }

    @GetMapping("/api/v1/admin/manage/api-keys/{id}")
    public GlobalResponse<KeyView> detail(@PathVariable Long id) { return service.detail(id); }

    @GetMapping("/api/v1/admin/manage/api-keys/{id}/usage")
    public GlobalResponse<Usage> keyUsage(@PathVariable Long id, @RequestParam(defaultValue = "30") int days) { return service.keyUsage(id, days); }

    @PutMapping("/api/v1/admin/manage/api-keys/{id}")
    public GlobalResponse<KeyView> update(@PathVariable Long id, @Valid @RequestBody KeyUpdate body) {
        return service.update(SecurityUtil.getUsername(), id, body);
    }

    @GetMapping("/api/v1/admin/manage/api-usage")
    public GlobalResponse<Summary> summary(@RequestParam(defaultValue = "30") int days) { return service.summary(days); }
}
