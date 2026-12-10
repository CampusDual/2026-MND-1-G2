ALTER TABLE supplier_orders ADD COLUMN received_at TIMESTAMP(6);

ALTER TABLE stock_movements ADD COLUMN supplier_order_id BIGINT;
ALTER TABLE stock_movements
    ADD CONSTRAINT fk_stock_movements_supplier_order
        FOREIGN KEY (supplier_order_id) REFERENCES supplier_orders (order_id);

ALTER TABLE stock_movements DROP CONSTRAINT ck_stock_movement_type;
ALTER TABLE stock_movements
    ADD CONSTRAINT ck_stock_movement_type
        CHECK (movement_type IN ('STOCK_ENTRY', 'CONSUMPTION', 'TO_LAUNDRY',
                                 'FROM_LAUNDRY', 'DISPOSAL',
                                 'LAUNDRY_PENDING_TO_WASHING',
                                 'LAUNDRY_WASHING_TO_CLEAN',
                                 'LAUNDRY_CLEAN_TO_WAREHOUSE',
                                 'DELIVERY_TO_CABIN',
                                 'COLLECTION_TO_LAUNDRY',
                                 'COLLECTION_TO_DISPOSAL',
                                 'ORDER_RECEIPT'));
