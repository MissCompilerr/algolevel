package com.algolevel.user.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.algolevel.common.exception.DomainException;
import org.junit.jupiter.api.Test;

class UsernamePolicyServiceTest {

    private final UsernamePolicyService service = new UsernamePolicyService();

    @Test
    void acceptsValidUsernames() {
        assertThatCode(() -> service.validate("algo_learner_42")).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidFormatAndReservedOrBlockedNames() {
        assertThatThrownBy(() -> service.validate("ab")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("bad-name!")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("admin")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("super_admin_1"))
                .isInstanceOf(DomainException.class);
    }
}
