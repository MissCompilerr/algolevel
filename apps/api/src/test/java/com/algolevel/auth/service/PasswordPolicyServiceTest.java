package com.algolevel.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.algolevel.common.exception.DomainException;
import org.junit.jupiter.api.Test;

class PasswordPolicyServiceTest {

    private final PasswordPolicyService service = new PasswordPolicyService();

    @Test
    void acceptsStrongPassword() {
        assertThatCode(() -> service.validate("StrongPass99!", "alice@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsShortOrMissingComplexity() {
        assertThatThrownBy(() -> service.validate("Short1A", "alice@example.com"))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("alllowercase123", "alice@example.com"))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("NoDigitsHereAtAll", "alice@example.com"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsCommonPasswordAndEmailLocalPart() {
        assertThatThrownBy(() -> service.validate("Password123", "other@example.com"))
                .isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> service.validate("MyAliceSecret1", "alice@example.com"))
                .isInstanceOf(DomainException.class);
    }
}
