-- A variant may have its own description, shown when a customer picks it (ADR-0022). The default variant never has one:
-- while a product has no variations, the product's description is the one shown.
alter table product_variants add column description varchar(4000);
