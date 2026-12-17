-- Plan aplicado: ampliar la pantalla de camarotes y sembrar estancias y solicitudes de ejemplo.
INSERT INTO cabins (cabin_number)
SELECT requested.cabin_number
FROM (VALUES
    (100), (101), (102), (103), (104), (105), (106), (107), (108), (109), (110),
    (200), (201), (202), (203), (204), (205), (206), (207), (208), (209), (210),
    (300), (301), (302), (303), (304), (305), (306), (307), (308), (309), (310),
    (400), (401), (402), (403), (404), (405), (406), (407), (408), (409), (410)
) AS requested(cabin_number)
WHERE NOT EXISTS (
    SELECT 1
    FROM cabins existing
    WHERE existing.cabin_number = requested.cabin_number
);

INSERT INTO cabin_stays (cabin_id, started_at, ended_at)
SELECT cabin.cabin_id, CURRENT_TIMESTAMP, NULL
FROM cabins cabin
JOIN (VALUES
    (101), (104), (108),
    (202), (205), (209),
    (301), (305), (308),
    (401), (404), (409)
) AS occupied(cabin_number)
    ON occupied.cabin_number = cabin.cabin_number
WHERE NOT EXISTS (
    SELECT 1
    FROM cabin_stays active_stay
    WHERE active_stay.cabin_id = cabin.cabin_id
      AND active_stay.ended_at IS NULL
);

INSERT INTO service_requests (
    cabin_id, stay_id, category_id, subcategory_id, quantity, description,
    status, created_at, updated_at, worker_id
)
SELECT cabin.cabin_id,
       stay.stay_id,
       category.category_id,
       subcategory.subcategory_id,
       requested.quantity,
       requested.description,
       requested.status,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP,
       CASE
           WHEN requested.status = 'IN_PROGRESS' THEN (
               SELECT MIN(worker.worker_id)
               FROM workers worker
               WHERE worker.department = 'HOUSEKEEPING'
           )
           ELSE NULL
       END
FROM (VALUES
    (104, 'Toalla de baño.', 2, 'IN_PROGRESS', 'Ejemplo: reposición de toallas en camarote 104'),
    (108, 'Gel.', 1, 'PENDING', 'Ejemplo: gel solicitado en camarote 108'),
    (202, 'Cambio de sábanas.', 1, 'IN_PROGRESS', 'Ejemplo: cambio de sábanas en camarote 202'),
    (205, 'Almohada adicional.', 1, 'PENDING', 'Ejemplo: almohada solicitada en camarote 205'),
    (301, 'Gel.', 2, 'PENDING', 'Ejemplo: amenities solicitados en camarote 301'),
    (305, 'Manta adicional.', 1, 'IN_PROGRESS', 'Ejemplo: manta solicitada en camarote 305'),
    (404, 'Toalla de mano.', 2, 'PENDING', 'Ejemplo: toallas de mano solicitadas en camarote 404'),
    (409, 'Cambio de sábanas.', 1, 'IN_PROGRESS', 'Ejemplo: cambio de sábanas en camarote 409')
) AS requested(cabin_number, subcategory_name, quantity, status, description)
JOIN cabins cabin
    ON cabin.cabin_number = requested.cabin_number
JOIN cabin_stays stay
    ON stay.cabin_id = cabin.cabin_id
   AND stay.ended_at IS NULL
JOIN request_subcategories subcategory
    ON subcategory.name = requested.subcategory_name
   AND subcategory.active = TRUE
JOIN request_categories category
    ON category.category_id = subcategory.category_id
   AND category.type = 'SERVICE'
   AND category.active = TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM service_requests existing
    WHERE existing.cabin_id = cabin.cabin_id
      AND existing.description = requested.description
);

INSERT INTO request_status_history (service_request_id, previous_status, new_status, changed_at)
SELECT request.service_request_id, NULL, 'PENDING', request.created_at
FROM service_requests request
WHERE request.description IN (
    'Ejemplo: reposición de toallas en camarote 104',
    'Ejemplo: gel solicitado en camarote 108',
    'Ejemplo: cambio de sábanas en camarote 202',
    'Ejemplo: almohada solicitada en camarote 205',
    'Ejemplo: amenities solicitados en camarote 301',
    'Ejemplo: manta solicitada en camarote 305',
    'Ejemplo: toallas de mano solicitadas en camarote 404',
    'Ejemplo: cambio de sábanas en camarote 409'
)
AND NOT EXISTS (
    SELECT 1
    FROM request_status_history history
    WHERE history.service_request_id = request.service_request_id
);

INSERT INTO request_status_history (service_request_id, previous_status, new_status, changed_at)
SELECT request.service_request_id, 'PENDING', 'ASSIGNED', request.created_at
FROM service_requests request
WHERE request.status = 'IN_PROGRESS'
  AND request.description IN (
      'Ejemplo: reposición de toallas en camarote 104',
      'Ejemplo: cambio de sábanas en camarote 202',
      'Ejemplo: manta solicitada en camarote 305',
      'Ejemplo: cambio de sábanas en camarote 409'
  )
  AND NOT EXISTS (
      SELECT 1
      FROM request_status_history history
      WHERE history.service_request_id = request.service_request_id
        AND history.previous_status = 'PENDING'
        AND history.new_status = 'ASSIGNED'
  );

INSERT INTO request_status_history (service_request_id, previous_status, new_status, changed_at)
SELECT request.service_request_id, 'ASSIGNED', 'IN_PROGRESS', request.updated_at
FROM service_requests request
WHERE request.status = 'IN_PROGRESS'
  AND request.description IN (
      'Ejemplo: reposición de toallas en camarote 104',
      'Ejemplo: cambio de sábanas en camarote 202',
      'Ejemplo: manta solicitada en camarote 305',
      'Ejemplo: cambio de sábanas en camarote 409'
  )
  AND NOT EXISTS (
      SELECT 1
      FROM request_status_history history
      WHERE history.service_request_id = request.service_request_id
        AND history.previous_status = 'ASSIGNED'
        AND history.new_status = 'IN_PROGRESS'
  );
