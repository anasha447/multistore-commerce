package com.ecommerce.store.service.interfaces;

import com.ecommerce.store.service.OrderCancelled;
import com.ecommerce.store.service.OrderPlaced;
import com.ecommerce.store.service.OrderStatusChanged;
import com.ecommerce.store.service.StaffCreated;
import com.ecommerce.store.service.StockLow;
import com.ecommerce.store.service.Subscribed;

/** Mails that follow stored events. Each runs after commit, off the request thread, and may run twice. */
public interface NotificationService {

	void orderPlaced(OrderPlaced event);

	void orderStatusChanged(OrderStatusChanged event);

	void orderCancelled(OrderCancelled event);

	void subscribed(Subscribed event);

	void staffCreated(StaffCreated event);

	/** To the staff alert address, at most once per variant per shop day. */
	void stockLow(StockLow event);

}
