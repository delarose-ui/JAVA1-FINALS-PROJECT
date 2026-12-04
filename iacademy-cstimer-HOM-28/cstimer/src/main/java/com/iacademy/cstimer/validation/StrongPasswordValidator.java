package com.iacademy.cstimer.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.List;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) return true; // @NotBlank reports this.
        List<String> problems = PasswordPolicy.problems(value);
        if (problems.isEmpty()) return true;
        // Replace the default message with advice the user can act on.
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(
                "Password is too weak. " + String.join(" ", problems).replace("{", "").replace("}", ""))
                .addConstraintViolation();
        return false;
    }
}
