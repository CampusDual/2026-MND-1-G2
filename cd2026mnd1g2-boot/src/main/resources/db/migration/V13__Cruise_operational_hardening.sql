ALTER TABLE service_requests ADD COLUMN description VARCHAR(255);
ALTER TABLE service_requests ADD COLUMN cancelled_at TIMESTAMP;
ALTER TABLE service_requests ADD COLUMN cancelled_by VARCHAR(80);

ALTER TABLE service_requests DROP CONSTRAINT ck_service_requests_status;
ALTER TABLE service_requests ADD CONSTRAINT ck_service_requests_status
    CHECK (status IN ('PENDING', 'ASSIGNED', 'IN_PROGRESS', 'PARTIAL',
                      'CANNOT_COMPLETE', 'RESOLVED', 'CANCELLED'));

ALTER TABLE stock_movements DROP CONSTRAINT ck_stock_movement_type;
ALTER TABLE stock_movements ADD CONSTRAINT ck_stock_movement_type
    CHECK (movement_type IN ('STOCK_ENTRY', 'CONSUMPTION', 'TO_LAUNDRY',
                             'FROM_LAUNDRY', 'DISPOSAL',
                             'LAUNDRY_PENDING_TO_WASHING',
                             'LAUNDRY_WASHING_TO_CLEAN',
                             'LAUNDRY_CLEAN_TO_WAREHOUSE',
                             'DELIVERY_TO_CABIN',
                             'COLLECTION_TO_LAUNDRY',
                             'COLLECTION_TO_DISPOSAL'));

UPDATE request_categories SET name = 'Agua y baño' WHERE name LIKE 'Agua y ba%';
UPDATE request_categories SET name = 'Climatización' WHERE name = 'Climatizaci' || 'ón';
UPDATE request_categories SET name = 'Conexión y TV' WHERE name LIKE 'Conexi%TV';
UPDATE request_categories SET name = 'Ropa de cama' WHERE name = 'Ropa de cama';
UPDATE request_categories SET name = 'Otros artículos' WHERE name LIKE 'Otros art%';

UPDATE request_subcategories SET name = 'Cambio de sábanas.'
WHERE name LIKE 'Cambio de s%banas.%';
UPDATE request_subcategories SET name = 'Sábanas adicionales.'
WHERE name LIKE 'S%banas adicionales.%';
UPDATE request_subcategories SET name = 'Almohada adicional.'
WHERE name LIKE 'Almohada adicional.%';
UPDATE request_subcategories SET name = 'Manta adicional.'
WHERE name LIKE 'Manta adicional.%';
UPDATE request_subcategories SET name = 'Toalla de baño.'
WHERE name LIKE 'Toalla de ba%';
UPDATE request_subcategories SET name = 'Toalla de mano.'
WHERE name LIKE 'Toalla de mano.%';
UPDATE request_subcategories SET name = 'Albornoz.'
WHERE name LIKE 'Albornoz.%';

UPDATE stock SET name = 'Sábanas'
WHERE subcategory_id IN (
    SELECT subcategory_id FROM request_subcategories
    WHERE name LIKE '%sábanas%' OR name LIKE '%s%C3%banas%'
);
UPDATE stock SET name = 'Mantas'
WHERE subcategory_id IN (
    SELECT subcategory_id FROM request_subcategories
    WHERE name LIKE '%Manta%'
);
UPDATE stock SET name = 'Almohadas'
WHERE subcategory_id IN (
    SELECT subcategory_id FROM request_subcategories
    WHERE name LIKE '%Almohada%'
);
UPDATE stock SET name = 'Toallas'
WHERE subcategory_id IN (
    SELECT subcategory_id FROM request_subcategories
    WHERE name LIKE '%Toalla%' OR name LIKE '%Albornoz%'
);
