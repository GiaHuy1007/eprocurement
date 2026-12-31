package com.eproc.organization;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/supplier/profile")
public class SupplierProfileController {

    private final SupplierDirectoryService service;

    public SupplierProfileController(SupplierDirectoryService service) {
        this.service = service;
    }

    @GetMapping
    public SupplierProfileResponse getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        return service.getOwnSupplierProfile(principal);
    }

    @PutMapping
    public SupplierProfileResponse updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateSupplierProfileRequest request) {
        return service.updateOwnSupplierProfile(principal, request);
    }
}
