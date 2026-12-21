-- Elimina la solicitud de ejemplo del camarote 108 y su historial.
DELETE FROM request_status_history
WHERE service_request_id IN (
    SELECT request.service_request_id
    FROM service_requests request
    JOIN cabins cabin ON cabin.cabin_id = request.cabin_id
    WHERE cabin.cabin_number = 108
      AND request.description LIKE 'Ejemplo: gel solicitado en camarote 108%'
);

DELETE FROM service_requests
WHERE service_request_id IN (
    SELECT request.service_request_id
    FROM service_requests request
    JOIN cabins cabin ON cabin.cabin_id = request.cabin_id
    WHERE cabin.cabin_number = 108
      AND request.description LIKE 'Ejemplo: gel solicitado en camarote 108%'
);
