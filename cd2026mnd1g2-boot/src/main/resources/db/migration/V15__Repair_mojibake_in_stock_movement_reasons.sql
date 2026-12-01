UPDATE stock_movements
SET reason = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(reason,
        'Ã¡', 'á'), 'Ã©', 'é'), 'Ã­', 'í'), 'Ã³', 'ó'), 'Ãº', 'ú'), 'Ã±', 'ñ')
WHERE reason LIKE '%Ã%';
