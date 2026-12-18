package com.careflow.model;

import com.careflow.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Money received against an invoice. */
public record Payment(String id, BigDecimal amount, PaymentMethod method, LocalDateTime paidAt,
                      String recordedBy, String reference) {
}
