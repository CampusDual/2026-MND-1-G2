-- Elimina el producto Edredón y sus relaciones e historial exclusivo de inventario.
DELETE FROM supplier_order_lines
WHERE product_id IN (
    SELECT product_id
    FROM stock
    WHERE normalized_name = 'edredón'
);

DELETE FROM stock_movements
WHERE product_id IN (
    SELECT product_id
    FROM stock
    WHERE normalized_name = 'edredón'
);

DELETE FROM stock_subcategories
WHERE product_id IN (
    SELECT product_id
    FROM stock
    WHERE normalized_name = 'edredón'
);

DELETE FROM product_suppliers
WHERE product_id IN (
    SELECT product_id
    FROM stock
    WHERE normalized_name = 'edredón'
);

DELETE FROM stock
WHERE normalized_name = 'edredón';
