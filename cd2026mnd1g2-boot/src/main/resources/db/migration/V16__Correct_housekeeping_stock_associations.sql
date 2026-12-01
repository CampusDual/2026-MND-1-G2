UPDATE stock
SET name = 'Toalla de baño',
    normalized_name = 'toalla de baño',
    description = 'Toalla de baño'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Toalla de baño.'
);

UPDATE stock
SET name = 'Toalla de mano',
    normalized_name = 'toalla de mano',
    description = 'Toalla de mano'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Toalla de mano.'
);

UPDATE stock
SET name = 'Alfombrilla de baño',
    normalized_name = 'alfombrilla de baño',
    description = 'Alfombrilla de baño'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Alfombrilla de baño.'
);

UPDATE stock
SET name = 'Albornoz',
    normalized_name = 'albornoz',
    description = 'Albornoz'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Albornoz.'
);

UPDATE stock
SET name = 'Almohadas',
    normalized_name = 'almohadas',
    description = 'Almohadas'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Almohada adicional.'
);

UPDATE stock
SET name = 'Mantas',
    normalized_name = 'mantas',
    description = 'Mantas'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Manta adicional.'
);

UPDATE stock
SET name = 'Sábanas',
    normalized_name = 'sábanas',
    description = 'Sábanas'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Cambio de sábanas.'
);

UPDATE stock
SET name = 'Fundas de almohada',
    normalized_name = 'fundas de almohada',
    description = 'Fundas de almohada'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Cambio de funda de almohada.'
);

UPDATE stock
SET name = 'Gel',
    normalized_name = 'gel',
    description = 'Gel'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Gel.'
);

UPDATE stock
SET name = 'Champú',
    normalized_name = 'champú',
    description = 'Champú'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Champú.'
);

UPDATE stock
SET name = 'Jabón',
    normalized_name = 'jabón',
    description = 'Jabón'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Jabón.'
);

UPDATE stock
SET name = 'Papel higiénico',
    normalized_name = 'papel higiénico',
    description = 'Papel higiénico'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Papel higiénico.'
);

UPDATE stock
SET name = 'Kit dental',
    normalized_name = 'kit dental',
    description = 'Kit dental'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Kit dental.'
);

UPDATE stock
SET name = 'Perchas',
    normalized_name = 'perchas',
    description = 'Perchas'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Perchas.'
);

UPDATE stock
SET name = 'Bolsas de lavandería',
    normalized_name = 'bolsas de lavandería',
    description = 'Bolsas de lavandería'
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE' AND subcategory.name = 'Bolsas de lavandería.'
);

DELETE FROM stock_subcategories
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE'
      AND (
          (category.name = 'Limpieza' AND subcategory.name IN (
              'Limpieza adicional del camarote.',
              'Repaso del baño.',
              'Retirada de basura.',
              'Cambio de papeleras.'
          ))
          OR (category.name = 'Amenities' AND subcategory.name = 'Otros amenities disponibles.')
      )
);

UPDATE stock
SET active = FALSE,
    subcategory_id = NULL
WHERE product_id IN (
    SELECT product.product_id
    FROM stock product
    WHERE product.subcategory_id IN (
        SELECT subcategory.subcategory_id
        FROM request_subcategories subcategory
        JOIN request_categories category ON category.category_id = subcategory.category_id
        WHERE category.type = 'SERVICE'
          AND (
              (category.name = 'Limpieza' AND subcategory.name IN (
                  'Limpieza adicional del camarote.',
                  'Repaso del baño.',
                  'Retirada de basura.',
                  'Cambio de papeleras.'
              ))
              OR (category.name = 'Amenities' AND subcategory.name = 'Otros amenities disponibles.')
          )
    )
)
AND NOT EXISTS (
    SELECT 1
    FROM stock_subcategories association
    WHERE association.product_id = stock.product_id
);

DELETE FROM stock_subcategories
WHERE subcategory_id IN (
    SELECT subcategory.subcategory_id
    FROM request_subcategories subcategory
    JOIN request_categories category ON category.category_id = subcategory.category_id
    WHERE category.type = 'SERVICE'
      AND subcategory.name IN (
          'Toalla de baño.',
          'Toalla de mano.',
          'Alfombrilla de baño.',
          'Albornoz.',
          'Almohada adicional.',
          'Manta adicional.',
          'Cambio de sábanas.',
          'Cambio de funda de almohada.',
          'Gel.',
          'Champú.',
          'Jabón.',
          'Papel higiénico.',
          'Kit dental.',
          'Perchas.',
          'Bolsas de lavandería.'
      )
);

INSERT INTO stock_subcategories (product_id, subcategory_id, required_quantity)
SELECT product.product_id, subcategory.subcategory_id, 1
FROM stock product
JOIN request_subcategories subcategory
    ON subcategory.subcategory_id = product.subcategory_id
JOIN request_categories category ON category.category_id = subcategory.category_id
WHERE category.type = 'SERVICE'
  AND subcategory.name IN (
      'Toalla de baño.',
      'Toalla de mano.',
      'Alfombrilla de baño.',
      'Albornoz.',
      'Almohada adicional.',
      'Manta adicional.',
      'Cambio de sábanas.',
      'Cambio de funda de almohada.',
      'Gel.',
      'Champú.',
      'Jabón.',
      'Papel higiénico.',
      'Kit dental.',
      'Perchas.',
      'Bolsas de lavandería.'
  );
