package dev.osama.auditdemo.config;

import java.math.BigDecimal;
import java.util.UUID;

import dev.osama.auditdemo.order.Order;
import dev.osama.auditdemo.order.OrderRepository;
import dev.osama.auditdemo.user.AppUser;
import dev.osama.auditdemo.user.AppUserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds one admin (random password nobody knows) and one order, so a fresh run has something to attack. */
@Component
class DemoData implements CommandLineRunner {

	private final AppUserRepository users;
	private final OrderRepository orders;
	private final PasswordEncoder passwordEncoder;

	DemoData(AppUserRepository users, OrderRepository orders, PasswordEncoder passwordEncoder) {
		this.users = users;
		this.orders = orders;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	public void run(String... args) {
		AppUser admin = new AppUser();
		admin.setEmail("admin@example.com");
		admin.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
		admin.setRole("ADMIN");
		admin = users.save(admin);

		Order order = new Order();
		order.setOwnerId(admin.getId());
		order.setItem("Company laptop");
		order.setAmount(new BigDecimal("1899.00"));
		order.setNote("Internal: invoice 2026-001");
		orders.save(order);
	}
}
