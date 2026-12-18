package dev.osama.auditdemo.admin;

import java.util.List;

import dev.osama.auditdemo.user.AppUserRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
class AdminController {

	private final AppUserRepository users;

	AdminController(AppUserRepository users) {
		this.users = users;
	}

	record UserSummary(Long id, String email, String role) {
	}

	@GetMapping("/users")
	List<UserSummary> users() {
		return users.findAll().stream().map(u -> new UserSummary(u.getId(), u.getEmail(), u.getRole())).toList();
	}
}
