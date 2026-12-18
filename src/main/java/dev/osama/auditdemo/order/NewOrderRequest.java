package dev.osama.auditdemo.order;

import java.math.BigDecimal;

public record NewOrderRequest(String item, BigDecimal amount, String note) {
}
