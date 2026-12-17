-- Plan aplicado: sustituir el inventario existente por una referencia para 200 camarotes.
-- Se asignan tres dotaciones reutilizables y dos consumibles por camarote,
-- con un mínimo de una dotación por camarote.
UPDATE stock
SET warehouse_units = CASE
        WHEN stock_type = 'REUSABLE' THEN 600
        ELSE 400
    END,
    laundry_units = 0,
    laundry_pending_units = 0,
    laundry_washing_units = 0,
    laundry_clean_units = 0,
    in_use_units = 0,
    uds = CASE
        WHEN stock_type = 'REUSABLE' THEN 600
        ELSE 400
    END,
    minimum_stock = 200,
    version = version + 1;
