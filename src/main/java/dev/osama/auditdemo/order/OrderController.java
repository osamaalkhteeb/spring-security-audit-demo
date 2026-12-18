package dev.osama.auditdemo.order;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderRepository orders;
	private final JdbcTemplate jdbc;

	OrderController(OrderRepository orders, JdbcTemplate jdbc) {
		this.orders = orders;
		this.jdbc = jdbc;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	Order create(@RequestBody NewOrderRequest request, @AuthenticationPrincipal Jwt jwt) {
		Order order = new Order();
		order.setOwnerId(Long.valueOf(jwt.getSubject()));
		order.setItem(request.item());
		order.setAmount(request.amount());
		order.setNote(request.note());
		return orders.save(order);
	}

	@GetMapping("/{id}")
	Order get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
		// Look the order up by id AND owner: someone else's order is indistinguishable from a missing one.
		return orders.findByIdAndOwnerId(id, Long.valueOf(jwt.getSubject()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	@GetMapping("/search")
	List<OrderView> search(@RequestParam String q, @AuthenticationPrincipal Jwt jwt) {
		// Values go in as bound parameters, never concatenated into the SQL text.
		return jdbc.query("SELECT id, owner_id, item, amount, note FROM orders WHERE owner_id = ? AND item LIKE ?",
				(rs, i) -> new OrderView(rs.getLong("id"), rs.getLong("owner_id"), rs.getString("item"),
						rs.getBigDecimal("amount"), rs.getString("note")),
				Long.valueOf(jwt.getSubject()), "%" + q + "%");
	}
}
