-- Plan aplicado: definir inventario diferenciado para un crucero con 200 camarotes en funcionamiento.
UPDATE stock
SET warehouse_units = CASE normalized_name
        WHEN 'toalla de baño' THEN 214
        WHEN 'toalla de mano' THEN 181
        WHEN 'alfombrilla de baño' THEN 116
        WHEN 'albornoz' THEN 74
        WHEN 'almohadas' THEN 64
        WHEN 'mantas' THEN 81
        WHEN 'sábanas' THEN 243
        WHEN 'fundas de almohada' THEN 317
        WHEN 'gel' THEN 547
        WHEN 'champú' THEN 468
        WHEN 'jabón' THEN 389
        WHEN 'papel higiénico' THEN 731
        WHEN 'kit dental' THEN 162
        WHEN 'perchas' THEN 427
        WHEN 'bolsas de lavandería' THEN 284
        ELSE warehouse_units
    END,
    laundry_units = CASE normalized_name
        WHEN 'toalla de baño' THEN 43
        WHEN 'toalla de mano' THEN 36
        WHEN 'alfombrilla de baño' THEN 22
        WHEN 'albornoz' THEN 18
        WHEN 'almohadas' THEN 11
        WHEN 'mantas' THEN 17
        WHEN 'sábanas' THEN 57
        WHEN 'fundas de almohada' THEN 64
        ELSE 0
    END,
    laundry_pending_units = CASE normalized_name
        WHEN 'toalla de baño' THEN 10
        WHEN 'toalla de mano' THEN 9
        WHEN 'alfombrilla de baño' THEN 5
        WHEN 'albornoz' THEN 4
        WHEN 'almohadas' THEN 2
        WHEN 'mantas' THEN 4
        WHEN 'sábanas' THEN 13
        WHEN 'fundas de almohada' THEN 14
        ELSE 0
    END,
    laundry_washing_units = CASE normalized_name
        WHEN 'toalla de baño' THEN 18
        WHEN 'toalla de mano' THEN 14
        WHEN 'alfombrilla de baño' THEN 11
        WHEN 'albornoz' THEN 8
        WHEN 'almohadas' THEN 5
        WHEN 'mantas' THEN 7
        WHEN 'sábanas' THEN 25
        WHEN 'fundas de almohada' THEN 30
        ELSE 0
    END,
    laundry_clean_units = CASE normalized_name
        WHEN 'toalla de baño' THEN 15
        WHEN 'toalla de mano' THEN 13
        WHEN 'alfombrilla de baño' THEN 6
        WHEN 'albornoz' THEN 6
        WHEN 'almohadas' THEN 4
        WHEN 'mantas' THEN 6
        WHEN 'sábanas' THEN 19
        WHEN 'fundas de almohada' THEN 20
        ELSE 0
    END,
    uds = CASE normalized_name
        WHEN 'toalla de baño' THEN 257
        WHEN 'toalla de mano' THEN 217
        WHEN 'alfombrilla de baño' THEN 138
        WHEN 'albornoz' THEN 92
        WHEN 'almohadas' THEN 75
        WHEN 'mantas' THEN 98
        WHEN 'sábanas' THEN 300
        WHEN 'fundas de almohada' THEN 381
        WHEN 'gel' THEN 547
        WHEN 'champú' THEN 468
        WHEN 'jabón' THEN 389
        WHEN 'papel higiénico' THEN 731
        WHEN 'kit dental' THEN 162
        WHEN 'perchas' THEN 427
        WHEN 'bolsas de lavandería' THEN 284
        ELSE uds
    END,
    minimum_stock = CASE normalized_name
        WHEN 'toalla de baño' THEN 177
        WHEN 'toalla de mano' THEN 149
        WHEN 'alfombrilla de baño' THEN 92
        WHEN 'albornoz' THEN 61
        WHEN 'almohadas' THEN 49
        WHEN 'mantas' THEN 65
        WHEN 'sábanas' THEN 207
        WHEN 'fundas de almohada' THEN 261
        WHEN 'gel' THEN 373
        WHEN 'champú' THEN 321
        WHEN 'jabón' THEN 263
        WHEN 'papel higiénico' THEN 497
        WHEN 'kit dental' THEN 111
        WHEN 'perchas' THEN 287
        WHEN 'bolsas de lavandería' THEN 191
        ELSE minimum_stock
    END,
    version = version + 1
WHERE active = TRUE
  AND normalized_name IN (
      'toalla de baño',
      'toalla de mano',
      'alfombrilla de baño',
      'albornoz',
      'almohadas',
      'mantas',
      'sábanas',
      'fundas de almohada',
      'gel',
      'champú',
      'jabón',
      'papel higiénico',
      'kit dental',
      'perchas',
      'bolsas de lavandería'
  );
