package com.bank.banking_app.validation;

public final class InputRules {
    private InputRules() {}

    public static final String NAME = "^[\\p{L}\\p{M}][\\p{L}\\p{M} .’'-]*$";
    public static final String EMAIL = "^[^\\s@]+@[^\\s@]+\\.[a-zA-Z]{2,}$";
    // E.164-shaped international phone; additional Indian mobile check.
    // This does not validate every country's numbering plan or verify ownership.
    public static final String PHONE = "^(?:\\+91[6-9][0-9]{9}|\\+(?!91)[1-9][0-9]{6,14})$";

    public static String trim(String value) {
        return value == null ? null : value.strip();
    }
}
