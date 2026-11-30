ALTER TABLE workers ADD COLUMN department VARCHAR(20) DEFAULT 'HOUSEKEEPING' NOT NULL;
ALTER TABLE workers ADD CONSTRAINT ck_workers_department
    CHECK (department IN ('HOUSEKEEPING', 'MANTENIMIENTO'));

UPDATE workers
SET department = 'MANTENIMIENTO'
WHERE user_id IN (SELECT id FROM users WHERE username = 'Daniel Rodríguez');

ALTER TABLE stock ADD COLUMN laundry_pending_units INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE stock ADD COLUMN laundry_washing_units INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE stock ADD COLUMN laundry_clean_units INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE stock ADD COLUMN in_use_units INTEGER DEFAULT 0 NOT NULL;

ALTER TABLE stock ADD CONSTRAINT ck_stock_laundry_split
    CHECK (laundry_pending_units >= 0 AND laundry_washing_units >= 0
           AND laundry_clean_units >= 0 AND in_use_units >= 0);

CREATE TABLE stock_subcategories (
    product_id BIGINT NOT NULL,
    subcategory_id BIGINT NOT NULL,
    required_quantity INTEGER DEFAULT 1 NOT NULL,
    PRIMARY KEY (product_id, subcategory_id),
    CONSTRAINT fk_stock_subcategories_product FOREIGN KEY (product_id) REFERENCES stock (product_id),
    CONSTRAINT fk_stock_subcategories_subcategory FOREIGN KEY (subcategory_id)
        REFERENCES request_subcategories (subcategory_id)
);

INSERT INTO stock_subcategories (product_id, subcategory_id)
SELECT product_id, subcategory_id
FROM stock
WHERE subcategory_id IS NOT NULL;

ALTER TABLE service_requests ADD COLUMN delivered_quantity INTEGER;
ALTER TABLE service_requests ADD COLUMN priority VARCHAR(20) DEFAULT 'NORMAL' NOT NULL;
ALTER TABLE service_requests ADD COLUMN automatic_priority VARCHAR(20) DEFAULT 'NORMAL' NOT NULL;
ALTER TABLE service_requests ADD COLUMN priority_manually_changed BOOLEAN DEFAULT FALSE NOT NULL;
ALTER TABLE service_requests ADD COLUMN attempt_count INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE service_requests ADD COLUMN cannot_complete_reason VARCHAR(255);
ALTER TABLE service_requests ADD COLUMN cannot_complete_comment VARCHAR(255);

ALTER TABLE service_requests ADD CONSTRAINT ck_service_requests_priority
    CHECK (priority IN ('URGENTE', 'ALTA', 'NORMAL', 'BAJA'));
ALTER TABLE service_requests ADD CONSTRAINT ck_service_requests_attempt_count
    CHECK (attempt_count >= 0);

ALTER TABLE stock_movements DROP CONSTRAINT ck_stock_movement_type;
ALTER TABLE stock_movements ADD CONSTRAINT ck_stock_movement_type
    CHECK (movement_type IN ('STOCK_ENTRY', 'CONSUMPTION', 'TO_LAUNDRY',
                             'FROM_LAUNDRY', 'DISPOSAL',
                             'LAUNDRY_PENDING_TO_WASHING',
                             'LAUNDRY_WASHING_TO_CLEAN',
                             'LAUNDRY_CLEAN_TO_WAREHOUSE'));
