-- Añade fecha y hora de solicitud y asegura que las líneas pertenecen al proveedor del pedido.
ALTER TABLE supplier_orders ADD COLUMN creation_timestamp TIMESTAMP(6);

UPDATE supplier_orders
SET creation_timestamp = CAST(creation_date AS TIMESTAMP(6));

ALTER TABLE supplier_orders
    ALTER COLUMN creation_timestamp SET NOT NULL;

ALTER TABLE supplier_orders DROP COLUMN creation_date;

ALTER TABLE supplier_orders
    ADD CONSTRAINT uk_supplier_orders_order_supplier UNIQUE (order_id, supplier_id);

ALTER TABLE supplier_order_lines ADD COLUMN supplier_id BIGINT;

UPDATE supplier_order_lines
SET supplier_id = (
    SELECT supplier_orders.supplier_id
    FROM supplier_orders
    WHERE supplier_orders.order_id = supplier_order_lines.order_id
);

ALTER TABLE supplier_order_lines
    ALTER COLUMN supplier_id SET NOT NULL;

ALTER TABLE supplier_order_lines
    DROP CONSTRAINT fk_supplier_order_lines_order;

ALTER TABLE supplier_order_lines
    DROP CONSTRAINT fk_supplier_order_lines_product;

ALTER TABLE supplier_order_lines
    ADD CONSTRAINT fk_supplier_order_lines_order_supplier
        FOREIGN KEY (order_id, supplier_id)
        REFERENCES supplier_orders (order_id, supplier_id);

ALTER TABLE supplier_order_lines
    ADD CONSTRAINT fk_supplier_order_lines_product_supplier
        FOREIGN KEY (product_id, supplier_id)
        REFERENCES product_suppliers (product_id, supplier_id);
