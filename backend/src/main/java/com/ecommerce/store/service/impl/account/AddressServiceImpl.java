package com.ecommerce.store.service.impl.account;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.store.config.cache.CacheNames;
import com.ecommerce.store.dto.request.account.AddressRequest;
import com.ecommerce.store.dto.response.account.AddressResponse;
import com.ecommerce.store.exception.ApiException;
import com.ecommerce.store.model.account.Address;
import com.ecommerce.store.repository.account.AddressRepository;
import com.ecommerce.store.service.interfaces.account.AddressService;
import com.ecommerce.store.service.interfaces.account.UserService;

@Service
@RequiredArgsConstructor
class AddressServiceImpl implements AddressService {

	/** The list is read whole, so it must stay small. */
	private static final int MOST = 50;

	private final AddressRepository addresses;

	private final UserService userService;

	@Override
	@Cacheable(cacheNames = CacheNames.ADDRESSES, key = "#userId", sync = true)
	@Transactional(readOnly = true)
	public List<AddressResponse> all(Long userId) {
		return addresses.findByUserIdOrderByCreatedAt(userId).stream().map(AddressResponse::from).toList();
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.ADDRESSES, key = "#userId")
	@Transactional
	public AddressResponse create(Long userId, AddressRequest request) {
		// the account's row is locked, so many at once cannot pass the limit together
		userService.lock(userId);
		if (addresses.countByUserId(userId) >= MOST) {
			throw ApiException.conflict("You can save up to " + MOST + " addresses. Please delete one first.");
		}
		Address address = new Address();
		address.setUserId(userId);
		return save(address, request);
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.ADDRESSES, key = "#userId")
	@Transactional
	public AddressResponse update(Long userId, Long id, AddressRequest request) {
		return save(find(userId, id), request);
	}

	@Override
	@CacheEvict(cacheNames = CacheNames.ADDRESSES, key = "#userId")
	@Transactional
	public void delete(Long userId, Long id) {
		addresses.delete(find(userId, id));
	}

	/** The account's row is locked, so two requests cannot both set a default. */
	private AddressResponse save(Address address, AddressRequest request) {
		if (request.isDefault()) {
			userService.lock(address.getUserId());
			// 0 is nobody's id
			addresses.clearDefault(address.getUserId(), (address.getId() != null) ? address.getId() : 0);
		}
		address.setLine1(request.line1());
		address.setLine2(request.line2());
		address.setCity(request.city());
		address.setState(request.state());
		address.setPostalCode(request.postalCode());
		address.setCountry(request.country());
		address.setType(request.type());
		address.setDefaultAddress(request.isDefault());
		return AddressResponse.from(addresses.save(address));
	}

	private Address find(Long userId, Long id) {
		return addresses.findByIdAndUserId(id, userId).orElseThrow(() -> ApiException.notFound("Address not found."));
	}

}
