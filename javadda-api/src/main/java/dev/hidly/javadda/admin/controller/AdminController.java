package dev.hidly.javadda.admin.controller;

import dev.hidly.javadda.admin.data.dto.AdminDtos.*;
import dev.hidly.javadda.admin.service.AdminService;
import dev.hidly.javadda.common.response.GlobalResponse;
import dev.hidly.javadda.common.response.SliceResponseDto;
import dev.hidly.javadda.common.security.SecurityUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/manage")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService service;
    @GetMapping("/overview")
    public GlobalResponse<Overview> overview() { return service.overview(); }
    @GetMapping("/users")
    public GlobalResponse<SliceResponseDto<Member>> users(@RequestParam(defaultValue="") String query, @RequestParam(defaultValue="ALL") String role, @RequestParam(defaultValue="ALL") String status, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.users(query, role, status, page, size);
    }
    @GetMapping("/users/{id}")
    public GlobalResponse<MemberDetail> user(@PathVariable Long id) { return service.user(id); }
    @PatchMapping("/users/{id}/role")
    public GlobalResponse<Void> role(@PathVariable Long id, @Valid @RequestBody RoleUpdate body) { return service.role(SecurityUtil.getUsername(), id, body); }
    @PatchMapping("/users/{id}/suspension")
    public GlobalResponse<Void> suspension(@PathVariable Long id, @Valid @RequestBody SuspensionUpdate body) { return service.suspend(SecurityUtil.getUsername(), id, body); }
    @PostMapping("/users/{id}/password")
    public GlobalResponse<PasswordReset> resetPassword(@PathVariable Long id) { return service.resetPassword(SecurityUtil.getUsername(), id); }
    @DeleteMapping("/users/{id}/sessions")
    public GlobalResponse<Void> sessions(@PathVariable Long id) { return service.revokeSessions(SecurityUtil.getUsername(), id, null); }
    @DeleteMapping("/users/{id}/sessions/{sid}")
    public GlobalResponse<Void> session(@PathVariable Long id, @PathVariable String sid) { return service.revokeSessions(SecurityUtil.getUsername(), id, sid); }
    @GetMapping("/postings")
    public GlobalResponse<SliceResponseDto<Posting>> postings(@RequestParam(defaultValue="") String query, @RequestParam(defaultValue="ALL") String status, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.postings(query, status, page, size);
    }
    @PutMapping("/postings/{id}")
    public GlobalResponse<Void> posting(@PathVariable String id, @Valid @RequestBody PostingUpdate body) { return service.updatePosting(SecurityUtil.getUsername(), id, body); }
    @GetMapping("/companies")
    public GlobalResponse<SliceResponseDto<Business>> companies(@RequestParam(defaultValue="") String query, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) { return service.companies(query, page, size); }
    @PutMapping("/companies/{id}")
    public GlobalResponse<Void> company(@PathVariable String id, @Valid @RequestBody CompanyUpdate body) { return service.updateCompany(SecurityUtil.getUsername(), id, body); }
    @GetMapping("/ai-calls")
    public GlobalResponse<SliceResponseDto<AiCallRow>> calls(@RequestParam(defaultValue="false") boolean failed, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) { return service.aiCalls(failed, page, size); }
    @GetMapping("/ai-calls/{id}")
    public GlobalResponse<AiCallDetail> call(@PathVariable Long id) { return service.aiCall(id); }
    @GetMapping("/ai-usage")
    public GlobalResponse<AiUsage> aiUsage(@RequestParam(defaultValue="30") int days) { return service.aiUsage(days); }
    @PatchMapping("/sources/{id}")
    public GlobalResponse<Void> source(@PathVariable Long id, @Valid @RequestBody EnabledUpdate body) { return service.enableSource(SecurityUtil.getUsername(), id, body.enabled()); }
}
