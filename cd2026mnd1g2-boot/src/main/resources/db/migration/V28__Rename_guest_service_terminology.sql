-- Plan aplicado: actualizar los nombres visibles aprobados sin alterar los identificadores internos.
UPDATE request_categories
SET name = 'Productos de cortesía'
WHERE name = 'Amenities' AND type = 'SERVICE';

UPDATE request_subcategories
SET name = 'Otros productos de cortesía disponibles.',
    description = 'Otros productos de cortesía disponibles.'
WHERE name = 'Otros amenities disponibles.'
  AND category_id IN (
      SELECT category_id
      FROM request_categories
      WHERE name = 'Productos de cortesía' AND type = 'SERVICE'
  );

UPDATE stock
SET name = 'Otros productos de cortesía disponibles.',
    description = 'Otros productos de cortesía disponibles.',
    normalized_name = 'otros productos de cortesía disponibles.'
WHERE normalized_name = 'otros amenities disponibles.';
