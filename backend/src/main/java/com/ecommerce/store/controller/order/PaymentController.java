package com.ecommerce.store.controller.order;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ecommerce.store.model.enums.PaymentMethod;
import com.ecommerce.store.service.interfaces.order.PaymentService;

@RestController
@RequiredArgsConstructor
class PaymentController {

	private final PaymentService paymentService;

	@GetMapping("/api/orders/payment-methods")
	Map<String, List<PaymentMethod>> methods() {
		return paymentService.methods();
	}

}
