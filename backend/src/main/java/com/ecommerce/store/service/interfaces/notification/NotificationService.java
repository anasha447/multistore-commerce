package com.ecommerce.store.service.interfaces.notification;

import com.ecommerce.store.service.event.OrderCancelled;
import com.ecommerce.store.service.event.OrderPlaced;
import com.ecommerce.store.service.event.OrderStatusChanged;
import com.ecommerce.store.service.event.StaffCreated;
import com.ecommerce.store.service.event.StockLow;

/** Mails that follow stored events. Each runs after commit, off the request thread, and may run twice. */
public interface NotificationService {

	void orderPlaced(OrderPlaced event);

	void orderStatusChanged(OrderStatusChanged event);

	void orderCancelled(OrderCancelled event);

	void staffCreated(StaffCreated event);

	/** To the staff alert address, at most once per variant per shop day. */
	void stockLow(StockLow event);

}
