-- UPI to the store's own UPI ID, confirmed by staff (ADR-0021). An unpaid UPI order is let go when its hold passes.
alter table orders drop constraint orders_payment_method_check;
alter table orders add constraint orders_payment_method_check
    check (payment_method in ('CARD', 'PAYPAL', 'COD', 'ONLINE', 'UPI'));
create index orders_hold_idx on orders (hold_expires_at) where status = 'PENDING' and hold_expires_at is not null;
