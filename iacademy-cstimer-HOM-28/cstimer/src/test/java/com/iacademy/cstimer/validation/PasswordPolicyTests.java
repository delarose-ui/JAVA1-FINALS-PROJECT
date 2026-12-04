package com.iacademy.cstimer.validation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PasswordPolicyTests {

    @Test void weakPasswordsGetAdviceForEveryMissingRule() {
        assertThat(PasswordPolicy.problems("abc")).hasSize(4); // length, uppercase, number, symbol
        assertThat(PasswordPolicy.problems("alllowercase1")).anyMatch(p -> p.contains("uppercase"));
    }

    @Test void passwordsMeetingEveryRuleHaveNoProblems() {
        assertThat(PasswordPolicy.problems("Classroom123!")).isEmpty();
        assertThat(PasswordPolicy.problems("Demo12345!")).isEmpty();
    }
}
