package com.iacademy.cstimer.validation;

import java.util.ArrayList;
import java.util.List;

/**
 * The password rules, in one place. The register form mirrors them in frontend/src/utils/passwordStrength.js,
 * so keep the two in step.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 30;

    private PasswordPolicy() {}

    /** Returns one piece of advice per rule the password breaks. Empty means the password is acceptable. */
    public static List<String> problems(String password) {
        List<String> problems = new ArrayList<>();
        if (password == null) return problems;
        if (password.length() < MIN_LENGTH)
            problems.add("Use at least " + MIN_LENGTH + " characters (12 or more is better).");
        if (password.chars().noneMatch(Character::isLowerCase)) problems.add("Add a lowercase letter.");
        if (password.chars().noneMatch(Character::isUpperCase)) problems.add("Add an uppercase letter.");
        if (password.chars().noneMatch(Character::isDigit)) problems.add("Add a number.");
        if (password.chars().allMatch(Character::isLetterOrDigit)) problems.add("Add a symbol such as ! @ # $ % & *.");
        return problems;
    }
}
