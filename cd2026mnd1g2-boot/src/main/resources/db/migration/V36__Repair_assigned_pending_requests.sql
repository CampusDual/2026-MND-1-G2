-- Mantiene el estado de las solicitudes asignadas coherente con la bandeja del trabajador.
INSERT INTO request_status_history (
    service_request_id, previous_status, new_status, changed_at
)
SELECT service_request_id, 'PENDING', 'ASSIGNED', CURRENT_TIMESTAMP
FROM service_requests
WHERE worker_id IS NOT NULL
  AND status = 'PENDING';

UPDATE service_requests
SET status = 'ASSIGNED',
    updated_at = CURRENT_TIMESTAMP
WHERE worker_id IS NOT NULL
  AND status = 'PENDING';
