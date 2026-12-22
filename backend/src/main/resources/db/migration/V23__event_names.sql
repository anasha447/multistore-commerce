-- The listeners and the events moved to other packages (ADR-0026). A stored event names both by class, and one still
-- waiting under an old name would never be delivered.
update event_publication
set listener_id = regexp_replace(replace(replace(listener_id,
        'com.ecommerce.store.service.impl.NotificationServiceImpl', 'com.ecommerce.store.service.impl.notification.NotificationServiceImpl'),
        'com.ecommerce.store.service.impl.FulfilmentServiceImpl', 'com.ecommerce.store.service.impl.fulfilment.FulfilmentServiceImpl'),
        'com\.ecommerce\.store\.service\.(OrderPlaced|OrderCancelled|OrderStatusChanged|StaffCreated|StockLow)',
        'com.ecommerce.store.service.event.\1', 'g'),
    event_type = regexp_replace(event_type,
        '^com\.ecommerce\.store\.service\.(OrderPlaced|OrderCancelled|OrderStatusChanged|StaffCreated|StockLow)$',
        'com.ecommerce.store.service.event.\1');
