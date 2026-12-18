package dev.osama.auditdemo.order;

import java.math.BigDecimal;

public record OrderView(Long id, Long ownerId, String item, BigDecimal amount, String note) {
}
