-- Plan aplicado: vaciar solicitudes e incidencias, incluidas las abiertas y en curso.
-- Se conserva el historial de inventario, desvinculando los movimientos de las solicitudes eliminadas.
DELETE FROM request_status_history;

UPDATE stock_movements
SET service_request_id = NULL
WHERE service_request_id IS NOT NULL;

DELETE FROM service_requests;
