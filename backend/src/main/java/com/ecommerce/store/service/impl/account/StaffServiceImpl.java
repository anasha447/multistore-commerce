package com.ecommerce.store.service.impl.account;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.store.dto.request.account.CreateStaffRequest;
import com.ecommerce.store.dto.response.account.AdminUserResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.User;
import com.ecommerce.store.model.enums.Role;
import com.ecommerce.store.repository.account.UserRepository;
import com.ecommerce.store.service.interfaces.account.RefreshTokenService;
import com.ecommerce.store.service.interfaces.account.StaffService;
import com.ecommerce.store.service.interfaces.account.UserService;
import com.ecommerce.store.service.interfaces.audit.AuditService;
import com.ecommerce.store.service.support.Paging;

/** Reads accounts directly; changes them through UserService. */
@Service
@RequiredArgsConstructor
class StaffServiceImpl implements StaffService {

	private final UserRepository users;

	private final UserService userService;

	private final RefreshTokenService refreshTokens;

	private final AuditService audit;

	@Override
	public AdminUserResponse create(CreateStaffRequest request) {
		return AdminUserResponse.from(userService.createStaff(request));
	}

	@Override
	@Transactional(readOnly = true)
	public Page<AdminUserResponse> list(Role role, Boolean enabled, Pageable pageable) {
		return users.search(role, enabled, Paging.sorted(pageable, Sort.by("createdAt"), "createdAt", "email", "firstName", "lastName"))
			.map(AdminUserResponse::from);
	}

	@Override
	@Transactional(readOnly = true)
	public AdminUserResponse get(Long id) {
		return AdminUserResponse.from(users.findById(id).orElseThrow(() -> ApiException.notFound("Account not found.")));
	}

	/** The access token is refused by ActiveAccountValidator. */
	@Override
	@Transactional
	public AdminUserResponse changeStatus(Long adminId, Long id, boolean enabled) {
		if (adminId.equals(id)) {
			throw ApiException.conflict("You cannot change the status of your own account");
		}
		User user = userService.lock(id);
		AdminUserResponse before = AdminUserResponse.from(user);
		userService.setEnabled(user, enabled);
		if (!enabled) {
			refreshTokens.revokeAll(id);
		}
		AdminUserResponse after = AdminUserResponse.from(user);
		audit.record(enabled ? "ACCOUNT_ENABLED" : "ACCOUNT_DISABLED", "user", id, before, after);
		return after;
	}

}
