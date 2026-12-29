package com.bookstore.backend.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum PaymentMethod {
    CREDIT_CARD, DEBIT_CARD, UPI;

    @JsonCreator
    public static PaymentMethod fromValue(String value) {
        return valueOf(value);
    }
}
