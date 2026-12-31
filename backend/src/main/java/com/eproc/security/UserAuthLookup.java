package com.eproc.security;

import java.util.Optional;

public interface UserAuthLookup {

    Optional<UserPrincipal> findByUserId(Long userId);
}
