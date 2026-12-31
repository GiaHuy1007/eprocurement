package com.eproc.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards React Router client-side routes to bundled static index.html.
 * Never matches /api/**, /swagger-ui/**, /v3/api-docs/**, /assets/**, or /banners/**.
 */
@Controller
public class SpaController {

    @GetMapping({
            "/login",
            "/register",
            "/forgot-password",
            "/reset-password",
            "/pending-verification",
            "/buyer",
            "/buyer/{*path}",
            "/supplier",
            "/supplier/{*path}",
            "/admin",
            "/admin/{*path}"
    })
    public String forwardToSpa() {
        return "forward:/index.html";
    }
}
