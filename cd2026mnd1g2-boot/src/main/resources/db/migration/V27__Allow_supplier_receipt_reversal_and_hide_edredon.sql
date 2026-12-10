-- Plan aplicado: permitir revertir recepciones y retirar Edredón de las vistas sin borrar su historial.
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
                                 'ORDER_RECEIPT', 'ORDER_RECEIPT_REVERSAL'));

UPDATE product_suppliers
SET active = FALSE
WHERE active = TRUE
  AND product_id IN (
      SELECT product_id FROM stock WHERE normalized_name = 'edredón'
  );

UPDATE stock
SET active = FALSE
WHERE normalized_name = 'edredón';
