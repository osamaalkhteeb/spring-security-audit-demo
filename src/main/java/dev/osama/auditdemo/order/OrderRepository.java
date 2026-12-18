package dev.osama.auditdemo.order;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

	List<Order> findByOwnerId(Long ownerId);

	Optional<Order> findByIdAndOwnerId(Long id, Long ownerId);
}
