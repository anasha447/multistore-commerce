-- The dashboard lists that would otherwise scan every order: refreshed concurrently every 2 minutes, one copy
-- at a time. Only orders with payment COMPLETED count. Months are the shop's months (Asia/Kolkata).
create materialized view mv_top_products as
select i.variant_id,
       max(i.sku_snapshot)                           as sku,
       max(i.product_name_snapshot)                  as product_name,
       sum(i.quantity)::bigint                       as units_sold,
       sum(i.unit_price_snapshot * i.quantity)       as revenue
  from order_items i
  join orders o on o.id = i.order_id
 where o.payment_status = 'COMPLETED'
 group by i.variant_id;
create unique index mv_top_products_key on mv_top_products (variant_id);

create materialized view mv_top_customers as
select o.user_id, count(*) as orders, sum(o.total) as total_spent
  from orders o
 where o.payment_status = 'COMPLETED' and o.user_id is not null
 group by o.user_id;
create unique index mv_top_customers_key on mv_top_customers (user_id);

create materialized view mv_revenue_trend as
select to_char(o.created_at at time zone 'Asia/Kolkata', 'YYYY-MM') as month, sum(o.total) as revenue
  from orders o
 where o.payment_status = 'COMPLETED'
 group by 1;
create unique index mv_revenue_trend_key on mv_revenue_trend (month);

-- MAINTAIN (PostgreSQL 17) lets the app refresh the views it does not own
grant select, maintain on mv_top_products, mv_top_customers, mv_revenue_trend to ${app_role};
