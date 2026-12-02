package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.common.ApiResponse;
import cn.sihaoran.ai.dto.admin.AdminUserResponse;
import cn.sihaoran.ai.dto.admin.UpdateQuotaRequest;
import cn.sihaoran.ai.dto.admin.UpdateStatusRequest;
import cn.sihaoran.ai.security.SecurityUtils;
import cn.sihaoran.ai.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public ApiResponse<List<AdminUserResponse>> listUsers() {
        return ApiResponse.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{id}/quota")
    public ApiResponse<AdminUserResponse> updateQuota(@PathVariable("id") Long id,
                                                      @Valid @RequestBody UpdateQuotaRequest request) {
        return ApiResponse.ok(adminService.updateQuota(id, request));
    }

    @PatchMapping("/users/{id}/status")
    public ApiResponse<AdminUserResponse> updateStatus(@PathVariable("id") Long id,
                                                       @Valid @RequestBody UpdateStatusRequest request) {
        Long operatorId = SecurityUtils.currentUser().getId();
        return ApiResponse.ok(adminService.updateStatus(id, operatorId, request));
    }
}
