package com.eproc.admin;

import com.eproc.auth.User;
import com.eproc.auth.UserRepository;
import com.eproc.organization.Organization;
import com.eproc.organization.OrganizationRepository;
import com.eproc.organization.OrganizationType;
import com.eproc.security.OrganizationStatus;
import com.eproc.security.UserRole;
import com.eproc.security.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminBootstrapSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapSeeder.class);

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedAdmin;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapSeeder(OrganizationRepository organizationRepository,
                                UserRepository userRepository,
                                PasswordEncoder passwordEncoder,
                                @Value("${app.bootstrap.seed-admin:true}") boolean seedAdmin,
                                @Value("${app.bootstrap.admin-email:admin@procurevn.demo}") String adminEmail,
                                @Value("${app.bootstrap.admin-password:Admin@123456}") String adminPassword) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedAdmin = seedAdmin;
        this.adminEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedAdmin || userRepository.existsByRole(UserRole.ADMIN)
                || userRepository.existsByEmailIgnoreCase(adminEmail)) {
            return;
        }
        Organization platformOrg = organizationRepository.findFirstByType(OrganizationType.PLATFORM)
                .orElseGet(() -> organizationRepository.save(new Organization(
                        "ProcureVN Platform", "0000000000", OrganizationType.PLATFORM,
                        OrganizationStatus.APPROVED, "TP. Hồ Chí Minh", "Quản trị hệ thống",
                        adminEmail, "19001234", null, null, null
                )));
        userRepository.save(new User(
                platformOrg.getId(), "Quản trị viên hệ thống", adminEmail, "19001234",
                passwordEncoder.encode(adminPassword), UserRole.ADMIN, UserStatus.ACTIVE
        ));
        log.info("[BOOTSTRAP] Seeded default Admin account: {}", adminEmail);
    }
}
