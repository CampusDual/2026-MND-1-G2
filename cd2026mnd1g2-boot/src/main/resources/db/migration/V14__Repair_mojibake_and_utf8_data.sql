UPDATE request_categories
SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ'),
    description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')
WHERE name LIKE '%Ã%' OR description LIKE '%Ã%';

UPDATE request_subcategories
SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ'),
    description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')
WHERE name LIKE '%Ã%' OR description LIKE '%Ã%';

UPDATE stock
SET name = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ'),
    description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')
WHERE name LIKE '%Ã%' OR description LIKE '%Ã%';

UPDATE stock
SET normalized_name = LOWER(TRIM(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(name,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')))
WHERE normalized_name LIKE '%Ã%';

UPDATE service_requests
SET description = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(description,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ'),
    cannot_complete_reason = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(cannot_complete_reason,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ'),
    cannot_complete_comment = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(cannot_complete_comment,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')
WHERE description LIKE '%Ã%'
   OR cannot_complete_reason LIKE '%Ã%'
   OR cannot_complete_comment LIKE '%Ã%';
